package com.ssscript.taczfixes.client.handler;

import com.mojang.blaze3d.platform.InputConstants;
import com.ssscript.taczfixes.client.util.ClientZeroingData;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.ssscript.taczfixes.common.data.ZeroingSettings;
import com.ssscript.taczfixes.common.network.ClientMessageSetZeroing;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class ZeroingHandler {
    public static final KeyMapping CYCLE_ZEROING_KEY = new KeyMapping(
            "key.taczfixes.cycle_zeroing", GLFW.GLFW_KEY_A, "key.categories.taczfixes");
    public static final KeyMapping AUTO_ZEROING_KEY = new KeyMapping(
            "key.taczfixes.auto_zeroing", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, "key.categories.taczfixes");

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        boolean measure = AUTO_ZEROING_KEY.consumeClick();
        while (CYCLE_ZEROING_KEY.consumeClick()) {
            // 按下事件中处理切换，这里清空键盘重复产生的点击计数。
        }
        if (!measure) return;

        ItemStack gun = aimedGun();
        if (gun.isEmpty()) return;
        String slot = ScopeSwitchState.getActiveSlot(gun);
        ResourceLocation optic = ZeroingHelper.opticId(gun, slot);
        ZeroingSettings settings = ClientZeroingData.settings(optic);
        if (settings.automatic()) {
            sendSelection(gun, slot, optic, ClientMessageSetZeroing.AUTO_DISTANCE);
        }

        while (AUTO_ZEROING_KEY.consumeClick()) {
            // One range sample per client tick.
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS
                || !CYCLE_ZEROING_KEY.matches(event.getKey(), event.getScanCode())) {
            return;
        }
        cycleZeroingDistance();
    }

    @SubscribeEvent
    public void onCycleMouseButton(InputEvent.MouseButton.Post event) {
        if (event.getAction() != GLFW.GLFW_PRESS || !CYCLE_ZEROING_KEY.matchesMouse(event.getButton())) return;
        cycleZeroingDistance();
    }

    private static void cycleZeroingDistance() {
        ItemStack gun = aimedGun();
        if (gun.isEmpty()) return;
        String slot = ScopeSwitchState.getActiveSlot(gun);
        ResourceLocation optic = ZeroingHelper.opticId(gun, slot);
        ZeroingSettings settings = ClientZeroingData.settings(optic);
        List<Double> distances = settings.distances();
        boolean automatic = ZeroingHelper.isAutomatic(gun, settings, optic);
        if (!distances.isEmpty() && (distances.size() > 1 || automatic)) {
            double current = ZeroingHelper.distance(gun, settings, optic);
            int next = automatic ? 0 : (distances.indexOf(current) + 1) % distances.size();
            sendSelection(gun, slot, optic, distances.get(next));
        }
    }

    @SubscribeEvent
    public void onPickBlock(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isPickBlock() || !AUTO_ZEROING_KEY.same(event.getKeyMapping())) return;
        ItemStack gun = aimedGun();
        ResourceLocation optic = ZeroingHelper.opticId(gun, ScopeSwitchState.getActiveSlot(gun));
        if (ClientZeroingData.settings(optic).automatic()) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientZeroingData.clear();
        com.ssscript.taczfixes.common.util.DimensionWind.clearClient();
    }

    public static void syncOptic(ItemStack gun, String previous, String next) {
        ResourceLocation nextOptic = ZeroingHelper.opticId(gun, next);
        if (ZeroingHelper.hasSavedSlot(gun) || ClientZeroingData.settings(nextOptic).enabled()
                || ClientZeroingData.settings(ZeroingHelper.opticId(gun, previous)).enabled()) {
            sendSelection(gun, next, nextOptic, 0.0);
        }
    }

    private static ItemStack aimedGun() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.screen != null || player == null || !player.isAlive() || player.isSpectator()) return ItemStack.EMPTY;
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        return operator != null && operator.isAim() ? player.getMainHandItem() : ItemStack.EMPTY;
    }

    private static void sendSelection(ItemStack stack, String slot, ResourceLocation optic, double distance) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null || Minecraft.getInstance().getConnection() == null) return;
        if (distance != ClientMessageSetZeroing.AUTO_DISTANCE) {
            ZeroingHelper.select(stack, slot, optic, distance, false);
        }
        NetworkHandler.CHANNEL.sendToServer(new ClientMessageSetZeroing(gun.getGunId(stack), slot, optic, distance));
    }
}
