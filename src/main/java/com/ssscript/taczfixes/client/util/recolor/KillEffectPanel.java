package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.client.util.GunRecolorGuiState;
import com.ssscript.taczfixes.common.network.ClientMessageKillEffect;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunArchive.KillEffect;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Consumer;

public final class KillEffectPanel {
    private static final int SIZE_STEP = 5;
    private static final int SIZE_RANGE = GunArchive.MAX_EFFECT_SIZE - GunArchive.MIN_EFFECT_SIZE;
    private final ResourceLocation gunId;
    private final int slot;
    private KillEffect selected;
    private int size;
    private int savedSize;
    private KillEffectTargetsPanel targetPage;
    private Set<EntityType<?>> savedTargets;

    public KillEffectPanel(ItemStack gun) {
        gunId = IGun.getIGunOrNull(gun).getGunId(gun);
        slot = Minecraft.getInstance().player.getInventory().selected;
        selected = GunArchive.selectedEffect(gun, Minecraft.getInstance().player);
        size = GunArchive.effectSize(gun);
        savedSize = size;
        savedTargets = GunArchive.effectTargets(gun);
    }

    public void build(int x, int y, int width, int height, int footer, Consumer<AbstractWidget> add, Runnable rebuild) {
        if (targetPage != null) {
            targetPage.build(x, y, width, height, footer, add, () -> {
                commit();
                targetPage = null;
                rebuild.run();
            });
            return;
        }
        ItemStack gun = GunRecolorGuiState.gun();
        var player = Minecraft.getInstance().player;
        var choices = Arrays.stream(KillEffect.values())
                .filter(effect -> !effect.followsFinish() || effect.canSelect(gun, player)).toList();
        int row = (height - 48) / choices.size();
        int top = y;
        for (KillEffect effect : choices) {
            var button = choice(x, top, width, row - 2, effect);
            button.active = effect.canSelect(gun, player);
            if (!button.active) {
                button.setTooltip(Tooltip.create(Component.translatable("gui.taczfixes.kill_effect.requires",
                        effect.requirement.title()).append("\n").append(effect.requirement.description())));
            }
            add.accept(button);
            top += row;
        }
        double initial = (size - GunArchive.MIN_EFFECT_SIZE) / (double) SIZE_RANGE;
        add.accept(new RecolorSlider(x, y + height - 47, width, 23, initial,
                Component.translatable("gui.taczfixes.kill_effect.size"), v -> percent(v) + "%",
                v -> size = percent(v), this::commit));
        add.accept(new RecolorActionButton(x, y + height - 20, width, 18,
                Component.translatable("gui.taczfixes.kill_effect.targets", savedTargets.size()), button -> {
                    commit();
                    targetPage = new KillEffectTargetsPanel(savedTargets);
                    rebuild.run();
                }));
    }

    private static int percent(double value) {
        return GunArchive.MIN_EFFECT_SIZE + SIZE_STEP * (int) Math.round(value * SIZE_RANGE / SIZE_STEP);
    }

    public void commit() {
        select(selected);
    }

    private void select(KillEffect effect) {
        Set<EntityType<?>> targets = targetPage == null ? savedTargets : targetPage.targets();
        boolean targetsChanged = !targets.equals(savedTargets);
        if (selected == effect && savedSize == size && !targetsChanged) return;
        var player = Minecraft.getInstance().player;
        ItemStack stack = GunRecolorGuiState.gun();
        IGun gun = IGun.getIGunOrNull(stack);
        if (player == null || player.getInventory().selected != slot || gun == null
                || !gunId.equals(gun.getGunId(stack)) || !effect.canSelect(stack, player)) return;
        selected = effect;
        savedSize = size;
        savedTargets = targets;
        Set<EntityType<?>> changed = targetsChanged ? targets : null;
        GunArchive.selectEffect(player, stack, effect, size, changed);
        NetworkHandler.CHANNEL.sendToServer(new ClientMessageKillEffect(gunId, slot, effect, size, changed));
    }

    private RecolorActionButton choice(int x, int y, int width, int height, KillEffect effect) {
        int accent = switch (effect) {
            case NONE -> 0xFFCAD5DD;
            case BLACK_HOLE -> 0xFFC395FF;
            case INFERNO -> 0xFFFF6959;
            case SCULK -> 0xFF53EAC3;
            case OCEAN -> 0xFF78CBFF;
            case CHAMPION -> 0xFFFFCF59;
            case ORBITAL_VERDICT -> 0xFFFFAA00;
            case CHERRY_SODA -> 0xFFFF81C9;
            case STARRY_NIGHT -> 0xFFFFDC83;
            case ICE_AGE -> 0xFF91F4FF;
            case BLACK_OBSIDIAN_STARS -> 0xFFFF913D;
            case DAWN_FLEET -> 0xFF49DBFF;
        };
        return new RecolorActionButton(x, y, width, height, effect.title(), b -> select(effect)) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                var font = Minecraft.getInstance().font;
                int left = getX();
                int top = getY();
                boolean equipped = selected == effect;
                int center = top + getHeight() / 2;
                int background = active && isHoveredOrFocused() ? HOVER : equipped ? BASE : 0xFF212426;
                graphics.fill(left, top, left + getWidth(), top + getHeight(), background);
                graphics.fill(left + 5, center - 3, left + 11, center + 3, active ? accent : DISABLED);
                Component status = Component.empty();
                if (!active) status = effect.requirement.title();
                else if (equipped) status = Component.translatable("gui.taczfixes.kill_effect.selected");
                int nameWidth = font.width(getMessage());
                String detail = fit(status, getWidth() - nameWidth - 26);
                graphics.drawString(font, getMessage(), left + 16, center - 4, active ? TEXT : DISABLED, false);
                graphics.drawString(font, detail, left + getWidth() - font.width(detail) - 5, center - 4,
                        equipped ? ACCENT : MUTED, false);
            }
        };
    }
}
