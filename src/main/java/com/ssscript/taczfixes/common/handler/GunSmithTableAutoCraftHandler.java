package com.ssscript.taczfixes.common.handler;

import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.data.AutoCraftSavedData;
import com.ssscript.taczfixes.common.data.AutoCraftSavedData.TableKey;
import com.ssscript.taczfixes.common.data.AutoCraftSavedData.Task;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.network.ServerMessageAutoCraftState;
import com.ssscript.taczfixes.common.util.GunSmithTableEnergy;
import com.ssscript.taczfixes.common.util.GunSmithTablePosAccess;
import com.tacz.guns.block.AbstractGunSmithTableBlock;
import com.tacz.guns.block.entity.GunSmithTableBlockEntity;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.items.IItemHandler;
import com.ssscript.taczfixes.common.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@net.neoforged.fml.common.EventBusSubscriber(modid = TaczFixesMod.MOD_ID)
public final class GunSmithTableAutoCraftHandler {

    private static final long CRAFT_TICK_MILLIS = 50L;
    private static Map<TableKey, Task> TASKS = new ConcurrentHashMap<>();
    private static AutoCraftSavedData savedData;
    private static MinecraftServer savedServer;

    private GunSmithTableAutoCraftHandler() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        loadData(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (savedData != null) {
            savedData.markDirty();
        }
        TASKS = new ConcurrentHashMap<>();
        savedData = null;
        savedServer = null;
    }

    private static AutoCraftSavedData loadData(MinecraftServer server) {
        if (savedData == null || savedServer != server) {
            savedData = AutoCraftSavedData.get(server);
            savedServer = server;
            TASKS = savedData.tasks();
        }
        return savedData;
    }

    public static void setEnabled(ServerPlayer player, int containerId, ResourceLocation recipeId, boolean enabled) {
        GunSmithTableMenu menu = currentMenu(player, containerId);
        if (menu == null) return;
        BlockPos tablePos = tablePos(menu);
        if (tablePos == null) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel level = player.serverLevel();
        AutoCraftSavedData data = loadData(server);
        TableKey key = new TableKey(level.dimension(), tablePos);
        Task existing = TASKS.get(key);
        if (existing != null && !existing.owner.equals(player.getUUID())) {
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        if (!enabled) {
            if (TASKS.remove(key) != null) {
                data.markDirty();
            }
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        if (!Config.AUTO_CRAFT_ENABLED.get()) {
            if (TASKS.remove(key) != null) {
                data.markDirty();
            }
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        GunSmithTableBlockEntity table = level.getBlockEntity(tablePos) instanceof GunSmithTableBlockEntity be
                ? be : null;
        GunSmithTableRecipe recipe = resolveRecipe(level, recipeId);
        if (table == null || recipe == null || !menu.canSelectRecipe(recipeId, level.getRecipeManager())) {
            if (TASKS.remove(key) != null) {
                data.markDirty();
            }
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        Task task = new Task(player.getUUID(), table.getId(), recipeId);
        if (activePlan(task, level, tablePos, recipe, false) != null) {
            startCraft(task, recipe);
        }
        TASKS.put(key, task);
        data.markDirty();
        sendState(player, menu, true, recipeId, task.enough, progress(task), coolingDown(task), task.powerPaused);
    }

    public static void query(ServerPlayer player, int containerId) {
        GunSmithTableMenu menu = currentMenu(player, containerId);
        if (menu == null) return;
        BlockPos tablePos = tablePos(menu);
        if (tablePos == null) {
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel level = player.serverLevel();
        AutoCraftSavedData data = loadData(server);
        TableKey key = new TableKey(level.dimension(), tablePos);
        Task task = TASKS.get(key);
        if (task != null && !task.owner.equals(player.getUUID())) {
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        if (task == null || !Config.AUTO_CRAFT_ENABLED.get()) {
            if (TASKS.remove(key) != null) {
                data.markDirty();
            }
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        GunSmithTableBlockEntity table = level.getBlockEntity(tablePos) instanceof GunSmithTableBlockEntity be
                ? be : null;
        GunSmithTableRecipe recipe = resolveRecipe(level, task.recipeId);
        if (table == null || recipe == null || !Objects.equals(table.getId(), task.blockId)) {
            if (TASKS.remove(key) != null) {
                data.markDirty();
            }
            sendState(player, menu, false, null, false, 0.0F, false, false);
            return;
        }
        if (coolingDown(task)) {
            sendState(player, menu, true, task.recipeId, task.enough, 0.0F, true, false);
            return;
        }
        if (task.cooldownUntilMillis != 0L) {
            task.cooldownUntilMillis = 0L;
            data.markDirty();
        }
        boolean changed = false;
        if (task.craftElapsedMillis == 0L && task.craftDurationMillis == 0L) {
            if (activePlan(task, level, tablePos, recipe, false) != null) {
                startCraft(task, recipe);
                changed = true;
            } else if (task.enough) {
                task.enough = false;
                changed = true;
            }
        }
        if (changed) {
            data.markDirty();
        }
        sendState(player, menu, true, task.recipeId, task.enough, progress(task),
                coolingDown(task), task.powerPaused);
    }

    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (false || TASKS.isEmpty()) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        AutoCraftSavedData data = loadData(server);

        if (!Config.AUTO_CRAFT_ENABLED.get()) {
            for (Map.Entry<TableKey, Task> entry : TASKS.entrySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getValue().owner);
                if (player != null) {
                    sendState(player, viewingMenu(player, entry.getKey()), false, null, false, 0.0F, false, false);
                }
            }
            TASKS.clear();
            data.markDirty();
            return;
        }

        Set<String> craftedThisTick = new HashSet<>();
        Iterator<Map.Entry<TableKey, Task>> iterator = TASKS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<TableKey, Task> entry = iterator.next();
            TableKey key = entry.getKey();
            Task task = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(task.owner);
            if (player == null) {
                continue;
            }
            ServerLevel level = server.getLevel(key.dimension());
            if (level == null || !level.isLoaded(key.tablePos())) {
                continue;
            }
            GunSmithTableMenu viewingMenu = viewingMenu(player, key);
            GunSmithTableBlockEntity table = level.getBlockEntity(key.tablePos()) instanceof GunSmithTableBlockEntity be
                    ? be : null;
            if (table == null || !Objects.equals(table.getId(), task.blockId)) {
                iterator.remove();
                data.markDirty();
                sendState(player, viewingMenu, false, null, false, 0.0F, false, false);
                continue;
            }
            GunSmithTableRecipe recipe = resolveRecipe(level, task.recipeId);
            if (recipe == null || (viewingMenu != null
                    && !viewingMenu.canSelectRecipe(task.recipeId, level.getRecipeManager()))) {
                iterator.remove();
                data.markDirty();
                sendState(player, viewingMenu, false, null, false, 0.0F, false, false);
                continue;
            }

            long tick = level.getGameTime();
            long elapsedBefore = task.craftElapsedMillis;
            long durationBefore = task.craftDurationMillis;
            long cooldownBefore = task.cooldownUntilMillis;
            boolean enoughBefore = task.enough;
            boolean pausedBefore = task.powerPaused;
            long now = System.currentTimeMillis();
            String positionKey = key.dimension().location() + "@" + key.tablePos().asLong();
            if (coolingDown(task)) {
                task.powerPaused = false;
            } else if (task.cooldownUntilMillis != 0L) {
                task.cooldownUntilMillis = 0L;
                boolean enough = activePlan(task, level, key.tablePos(), recipe, false) != null;
                task.enough = enough;
                if (enough) {
                    startCraft(task, recipe);
                }
            } else if (task.craftDurationMillis > 0L) {
                // 进度期间只复核已选槽位。交付前重新解析容器及能力，防止从已移除的库存扣料。
                boolean finishing = task.craftElapsedMillis + CRAFT_TICK_MILLIS >= task.craftDurationMillis;
                Plan plan = activePlan(task, level, key.tablePos(), recipe, finishing);
                if (plan == null) {
                    task.craftElapsedMillis = 0L;
                    task.craftDurationMillis = 0L;
                    task.cooldownUntilMillis = 0L;
                    task.enough = false;
                    task.powerPaused = false;
                } else {
                    int powerRate = GunSmithTableEnergy.autoConsumption(task.blockId, recipe);
                    if (powerRate > 0 && !GunSmithTableEnergy.consume(table, powerRate)) {
                        task.enough = true;
                        task.powerPaused = true;
                    } else {
                        task.powerPaused = false;
                        task.enough = true;
                        task.craftElapsedMillis += CRAFT_TICK_MILLIS;
                        if (task.craftElapsedMillis >= task.craftDurationMillis) {
                            if (!craftedThisTick.contains(positionKey)) {
                                boolean crafted = craftOnce(level, key.tablePos(), recipe, plan, player);
                                if (crafted) {
                                    craftedThisTick.add(positionKey);
                                }
                                task.craftElapsedMillis = 0L;
                                task.craftDurationMillis = 0L;
                                boolean enough = activePlan(task, level, key.tablePos(), recipe, false) != null;
                                task.enough = enough;
                                if (crafted) {
                                    long cooldown = cooldownMillis(task.blockId);
                                    if (cooldown > 0L) {
                                        task.cooldownUntilMillis = now + cooldown;
                                    } else if (enough) {
                                        startCraft(task, recipe);
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (tick >= task.nextInventoryCheck) {
                boolean enough = activePlan(task, level, key.tablePos(), recipe, false) != null;
                task.enough = enough;
                task.powerPaused = false;
                if (enough) {
                    startCraft(task, recipe);
                }
            }

            if (!task.enough && tick >= task.nextInventoryCheck) task.nextInventoryCheck = tick + 5L;
            boolean changed = elapsedBefore != task.craftElapsedMillis || durationBefore != task.craftDurationMillis
                    || cooldownBefore != task.cooldownUntilMillis || enoughBefore != task.enough || pausedBefore != task.powerPaused;
            if (changed) data.markDirty();
            // 空闲时仍周期同步电量，菜单打开时 query 会主动获取完整状态。
            if (viewingMenu != null && (changed || tick % 10L == 0)) {
                sendState(player, viewingMenu, true, task.recipeId, task.enough, progress(task),
                        coolingDown(task), task.powerPaused);
            }
        }
    }

    private static void startCraft(Task task, GunSmithTableRecipe recipe) {
        task.craftElapsedMillis = 0L;
        task.craftDurationMillis = GunSmithTableEnergy.craftDurationMillis(task.blockId, recipe);
        task.cooldownUntilMillis = 0L;
        task.enough = true;
        task.powerPaused = false;
    }

    private static boolean coolingDown(Task task) {
        return task.cooldownUntilMillis > System.currentTimeMillis();
    }

    private static long cooldownMillis(ResourceLocation blockId) {
        return GunSmithTableEnergy.cooldownMillis(blockId);
    }

    private static float progress(Task task) {
        if (coolingDown(task) || task.craftDurationMillis <= 0L) {
            return 0.0F;
        }
        float value = (float) task.craftElapsedMillis / (float) task.craftDurationMillis;
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static GunSmithTableMenu currentMenu(ServerPlayer player, int containerId) {
        return player.containerMenu instanceof GunSmithTableMenu menu && menu.containerId == containerId
                ? menu : null;
    }

    private static BlockPos tablePos(GunSmithTableMenu menu) {
        return menu instanceof GunSmithTablePosAccess access ? access.taczfixes$getTablePos() : null;
    }

    private static GunSmithTableMenu viewingMenu(ServerPlayer player, TableKey key) {
        if (!player.level().dimension().equals(key.dimension())) {
            return null;
        }
        if (!(player.containerMenu instanceof GunSmithTableMenu menu)) {
            return null;
        }
        return key.tablePos().equals(tablePos(menu)) ? menu : null;
    }

    private static void sendState(ServerPlayer player, GunSmithTableMenu menu, boolean enabled,
                                  ResourceLocation recipeId, boolean enough, float progress,
                                  boolean coolingDown, boolean powerPaused) {
        if (menu == null || player == null) {
            return;
        }
        int energy = 0;
        int capacity = 0;
        BlockPos pos = tablePos(menu);
        if (pos != null && player.level() instanceof ServerLevel level) {
            GunSmithTableBlockEntity table = GunSmithTableEnergy.table(level, pos);
            if (table != null) {
                energy = GunSmithTableEnergy.get(table);
                capacity = GunSmithTableEnergy.capacity(table);
            }
        }
        NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ServerMessageAutoCraftState(menu.containerId, enabled, recipeId, enough, progress,
                        coolingDown, powerPaused, energy, capacity));
    }

    private static GunSmithTableRecipe resolveRecipe(ServerLevel level, ResourceLocation recipeId) {
        Recipe<?> recipe = level.getRecipeManager().byKey(recipeId).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null);
        return recipe instanceof GunSmithTableRecipe tableRecipe ? tableRecipe : null;
    }

    private static boolean craftOnce(ServerLevel level, BlockPos tablePos, GunSmithTableRecipe recipe, Plan plan, ServerPlayer player) {
        ItemStack result = recipe.getResultItem(level.registryAccess()).copy();
        com.ssscript.taczfixes.common.util.GunArchive.manufacture(result, player);
        if (result.isEmpty()) {
            return false;
        }

        // 模拟提取后库存仍可能变化，只有扣齐全部材料才能发放成品。
        Map<SlotRef, ItemStack> taken = new LinkedHashMap<>();
        boolean complete = false;
        try {
            for (Map.Entry<SlotRef, Integer> entry : plan.extraction.entrySet()) {
                SlotRef slot = entry.getKey();
                ItemStack actual = slot.container.handler().extractItem(slot.slot, entry.getValue(), false);
                if (!actual.isEmpty()) taken.put(slot, actual);
                if (actual.getCount() != entry.getValue() || !ItemStack.isSameItemSameComponents(actual, slot.stack)) {
                    return false;
                }
            }
            complete = true;
        } catch (RuntimeException ex) {
            TaczFixesMod.LOGGER.warn("Failed to extract ingredients at {}", tablePos, ex);
            return false;
        } finally {
            if (!complete) taken.forEach((slot, stack) -> refund(level, tablePos, slot, stack));
        }

        ContainerRef outputContainer = null;
        List<ContainerRef> touched = new ArrayList<>();
        for (SlotRef slot : taken.keySet()) {
            if (outputContainer == null) {
                outputContainer = slot.container;
            }
            if (!touched.contains(slot.container)) {
                touched.add(slot.container);
            }
        }

        if (outputContainer == null) {
            outputContainer = plan.containers.get(0);
        }
        ItemStack remaining = insert(outputContainer.handler(), result);
        if (!remaining.isEmpty()) {
            for (ContainerRef container : plan.containers) {
                if (container == outputContainer) {
                    continue;
                }
                if (!touched.contains(container)) {
                    touched.add(container);
                }
                remaining = insert(container.handler(), remaining);
                if (remaining.isEmpty()) {
                    break;
                }
            }
        }
        if (!remaining.isEmpty()) {
            ItemEntity entity = new ItemEntity(level,
                    tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D,
                    remaining);
            level.addFreshEntity(entity);
        }

        for (ContainerRef container : touched) {
            markChanged(level, container.entity());
        }
        return true;
    }

    private static void refund(ServerLevel level, BlockPos pos, SlotRef slot, ItemStack stack) {
        IItemHandler handler = slot.container.handler();
        ItemStack remaining = stack;
        try {
            remaining = handler.insertItem(slot.slot, remaining, false);
            for (int index = 0; index < handler.getSlots() && !remaining.isEmpty(); index++) {
                if (index != slot.slot) remaining = handler.insertItem(index, remaining, false);
            }
        } catch (RuntimeException ex) {
            TaczFixesMod.LOGGER.warn("Failed to return ingredients at {}", pos, ex);
        }
        if (!remaining.isEmpty()) {
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 1.0D,
                    pos.getZ() + 0.5D, remaining));
        }
        markChanged(level, slot.container.entity());
    }

    private static final Map<Task, java.lang.ref.WeakReference<Plan>> PLANS = new java.util.WeakHashMap<>();

    private static Plan activePlan(Task task, ServerLevel level, BlockPos pos, GunSmithTableRecipe recipe, boolean finishing) {
        var ref = PLANS.get(task);
        Plan plan = ref == null ? null : ref.get();
        if (!finishing && plan != null && plan.recipe == recipe && level.getGameTime() < plan.refreshAt
                && plan.stillAvailable()) return plan;
        plan = buildPlan(level, pos, recipe);
        if (finishing || plan == null) PLANS.remove(task);
        else PLANS.put(task, new java.lang.ref.WeakReference<>(plan));
        return plan;
    }

    private static Plan buildPlan(ServerLevel level, BlockPos tablePos, GunSmithTableRecipe recipe) {
        List<ContainerRef> containers = adjacentContainers(level, tablePos);
        if (containers.isEmpty()) {
            return null;
        }

        List<SlotRef> slots = new ArrayList<>();
        for (ContainerRef container : containers) {
            for (int slot = 0; slot < container.handler().getSlots(); slot++) {
                ItemStack stack = container.handler().getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    slots.add(new SlotRef(container, slot, stack, stack.getCount()));
                }
            }
        }
        if (slots.isEmpty()) {
            return null;
        }

        List<Requirement> requirements = new ArrayList<>();
        for (GunSmithTableIngredient ingredient : recipe.getInputs()) {
            if (ingredient.getCount() <= 0) continue;
            List<SlotRef> candidates = new ArrayList<>();
            for (SlotRef slot : slots) {
                if (!ingredient.getIngredient().test(slot.stack)) continue;
                if (!slot.checked) {
                    ItemStack sample = slot.container.handler().extractItem(slot.slot, slot.available, true);
                    slot.available = ItemStack.isSameItemSameComponents(sample, slot.stack) ? Math.min(sample.getCount(), slot.available) : 0;
                    slot.checked = true;
                }
                if (slot.available > 0) candidates.add(slot);
            }
            if (candidates.isEmpty()) return null;
            requirements.add(new Requirement(ingredient.getCount(), candidates));
        }
        requirements.sort(java.util.Comparator.comparingInt(req -> req.candidates.size()));
        for (Requirement req : requirements) {
            int remaining = req.count;
            while (remaining > 0) {
                int amount = allocate(req, remaining, new HashSet<>());
                if (amount == 0) return null;
                remaining -= amount;
            }
        }
        Map<SlotRef, Integer> extraction = new LinkedHashMap<>();
        for (SlotRef slot : slots) {
            if (slot.reserved == 0) continue;
            slot.stack = slot.stack.copy();
            extraction.put(slot, slot.reserved);
            slot.allocations = null;
        }
        return new Plan(containers, extraction, recipe, level.getGameTime() + 5L);
    }

    // 先用空余数量，冲突时沿交替路径为已占用原料寻找替代槽位。只在成功后改动分配。
    private static int allocate(Requirement req, int requested, Set<SlotRef> visited) {
        for (SlotRef slot : req.candidates) {
            int free = slot.available - slot.reserved;
            if (free <= 0 || visited.contains(slot)) continue;
            int amount = Math.min(requested, free);
            if (slot.allocations == null) slot.allocations = new IdentityHashMap<>(2);
            slot.allocations.merge(req, amount, Integer::sum);
            slot.reserved += amount;
            return amount;
        }
        for (SlotRef slot : req.candidates) {
            if (!visited.add(slot)) continue;
            for (var occupied : slot.allocations.entrySet()) {
                if (occupied.getKey() == req || occupied.getValue() == 0) continue;
                int moved = allocate(occupied.getKey(), Math.min(requested, occupied.getValue()), visited);
                if (moved == 0) continue;
                occupied.setValue(occupied.getValue() - moved);
                slot.allocations.merge(req, moved, Integer::sum);
                return moved;
            }
        }
        return 0;
    }

    private record Requirement(int count, List<SlotRef> candidates) {}

    private static List<ContainerRef> adjacentContainers(ServerLevel level, BlockPos tablePos) {
        Set<BlockPos> tableParts = new HashSet<>();
        tableParts.add(tablePos);
        for (BlockPos candidate : BlockPos.betweenClosed(
                tablePos.offset(-1, -1, -1), tablePos.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(candidate);
            if (state.getBlock() instanceof AbstractGunSmithTableBlock block
                    && block.getRootPos(candidate, state).equals(tablePos)) {
                tableParts.add(candidate.immutable());
            }
        }

        Set<BlockPos> neighborPositions = new HashSet<>();
        for (BlockPos part : tableParts) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = part.relative(direction);
                if (!tableParts.contains(neighbor)) {
                    neighborPositions.add(neighbor);
                }
            }
        }

        List<ContainerRef> result = new ArrayList<>();
        Set<BlockEntity> seenEntities = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<IItemHandler> seenHandlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos neighborPos : neighborPositions) {
            BlockEntity entity = level.getBlockEntity(neighborPos);
            if (entity == null || !seenEntities.add(entity)) {
                continue;
            }
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, null);
            if (handler == null) {
                for (Direction direction : Direction.values()) {
                    handler = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, direction);
                    if (handler != null) {
                        break;
                    }
                }
            }
            if (handler == null || !seenHandlers.add(handler)) {
                continue;
            }
            result.add(new ContainerRef(entity, handler));
        }
        return result;
    }

    private static ItemStack insert(IItemHandler handler, ItemStack stack) {
        ItemStack remaining = stack;
        for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = handler.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    private static void markChanged(ServerLevel level, BlockEntity entity) {
        entity.setChanged();
        BlockState state = level.getBlockState(entity.getBlockPos());
        level.sendBlockUpdated(entity.getBlockPos(), state, state, 3);
    }

    private record ContainerRef(BlockEntity entity, IItemHandler handler) {
    }

    private record Plan(List<ContainerRef> containers, Map<SlotRef, Integer> extraction,
                        GunSmithTableRecipe recipe, long refreshAt) {
        boolean stillAvailable() {
            for (var entry : extraction.entrySet()) {
                SlotRef slot = entry.getKey();
                if (slot.container.entity().isRemoved() || slot.slot >= slot.container.handler().getSlots()) return false;
                ItemStack sample = slot.container.handler().extractItem(slot.slot, entry.getValue(), true);
                if (sample.getCount() != entry.getValue() || !ItemStack.isSameItemSameComponents(sample, slot.stack)) return false;
            }
            return true;
        }
    }

    private static final class SlotRef {
        private final ContainerRef container;
        private final int slot;
        private ItemStack stack;
        private int available;
        private boolean checked;
        private int reserved;
        private Map<Requirement, Integer> allocations;

        private SlotRef(ContainerRef container, int slot, ItemStack stack, int available) {
            this.container = container;
            this.slot = slot;
            this.stack = stack;
            this.available = available;
        }
    }
}
