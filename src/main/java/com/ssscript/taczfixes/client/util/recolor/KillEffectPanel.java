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
    private RecolorSlider slider;
    private KillEffectTargetsPanel targetPage;
    private Set<EntityType<?>> savedTargets;

    public KillEffectPanel(ItemStack gun) {
        gunId = IGun.getIGunOrNull(gun).getGunId(gun);
        slot = Minecraft.getInstance().player.getInventory().selected;
        selected = GunArchive.selectedEffect(gun);
        size = GunArchive.effectSize(gun);
        savedSize = size;
        savedTargets = GunArchive.effectTargets(gun);
    }

    public void build(int x, int y, int width, Consumer<AbstractWidget> add, Runnable rebuild, Runnable back, Runnable done) {
        if (targetPage != null) {
            targetPage.build(x, y, width, add, () -> {
                commit();
                targetPage = null;
                rebuild.run();
            }, done);
            return;
        }
        ItemStack gun = GunRecolorGuiState.gun();
        int row = 27;
        int height = 72 + KillEffect.values().length * row;
        y = Math.min(y, Minecraft.getInstance().getWindow().getGuiScaledHeight() - height - 2);
        add.accept(new RecolorPanelBackground(x, y, width, height));
        int top = y + 4;
        for (KillEffect effect : KillEffect.values()) {
            var button = choice(x + 4, top, width - 8, row - 2, effect);
            button.active = effect.unlocked(gun);
            if (!button.active) button.setTooltip(Tooltip.create(effect.requirement.description()));
            add.accept(button);
            top += row;
        }
        double initial = (size - GunArchive.MIN_EFFECT_SIZE) / (double) SIZE_RANGE;
        slider = new RecolorSlider(x + 4, top, width - 8, 18, initial, () -> size = percent(slider.value()))
                .label(value -> Component.translatable("gui.taczfixes.kill_effect.size", percent(value)).getString())
                .onCommit(this::commit);
        add.accept(slider);
        top += 21;
        add.accept(new RecolorActionButton(x + 4, top, width - 8, 18,
                Component.translatable("gui.taczfixes.kill_effect.targets", savedTargets.size()), button -> {
                    commit();
                    targetPage = new KillEffectTargetsPanel(savedTargets);
                    rebuild.run();
                }));
        top += 21;
        int half = (width - 12) / 2;
        add.accept(new RecolorActionButton(x + 4, top, half, 18,
                Component.translatable("gui.taczfixes.recolor.effects.back"), b -> back.run()));
        add.accept(new RecolorActionButton(x + 8 + half, top, half, 18,
                Component.translatable("gui.taczfixes.recolor.done"), b -> done.run()));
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
                || !gunId.equals(gun.getGunId(stack)) || !effect.unlocked(stack)) return;
        selected = effect;
        savedSize = size;
        savedTargets = targets;
        Set<EntityType<?>> changed = targetsChanged ? targets : null;
        GunArchive.selectEffect(stack, effect, size, changed);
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
        };
        return new RecolorActionButton(x, y, width, height, effect.title(), b -> select(effect)) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                var font = Minecraft.getInstance().font;
                int left = getX();
                int top = getY();
                boolean equipped = selected == effect;
                graphics.fill(left, top, left + width, top + height, active && isHovered ? 0xFF313948 : 0xFF1E232C);
                graphics.fill(left, top, left + 3, top + height, accent);
                if (equipped) graphics.renderOutline(left, top, width, height, accent);
                graphics.drawString(font, getMessage(), left + 8, top + (active ? 8 : 3), active ? accent : 0xFF969EAA);
                if (!active) {
                    Component lock = Component.translatable("gui.taczfixes.kill_effect.requires", effect.requirement.title());
                    graphics.drawString(font, lock, left + 8, top + 14, 0xFFAAB2BF);
                } else if (equipped) {
                    Component label = Component.translatable("gui.taczfixes.kill_effect.selected");
                    graphics.drawString(font, label, left + width - font.width(label) - 6, top + 8, 0xFFFFFFFF);
                }
            }
        };
    }
}
