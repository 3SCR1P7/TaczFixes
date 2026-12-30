package com.ssscript.taczfixes.client.util.recolor;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ssscript.taczfixes.client.render.StickerPicker;
import com.ssscript.taczfixes.client.render.StickerRenderer;
import com.ssscript.taczfixes.client.util.GunRecolorGuiState;
import com.ssscript.taczfixes.client.util.refit.RefitViewMode;
import com.ssscript.taczfixes.common.network.ClientMessageGunStickers;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.util.GunStickers;
import com.ssscript.taczfixes.common.util.GunStickers.Art;
import com.ssscript.taczfixes.common.util.GunStickers.Layer;
import com.ssscript.taczfixes.common.util.GunStickers.Surface;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

public final class StickerPanel {
    private static final String[] DESIGNS = {"unit07", "ridgeline", "sharkmouth"};
    private final Art[] designs = new Art[DESIGNS.length];
    private final Slot[] slots = new Slot[GunStickers.SLOTS];
    private final ResourceLocation gunId;
    private final int hotbar;
    private GunStickers original;
    private GunStickers placed;
    private GunStickers preview;
    private Surface hovered;
    private double sampleX, sampleY;
    private long refreshAt;
    private boolean confirmPick;
    private int selected;
    private String feedback;
    private double pressX, pressY;
    private boolean clicking;

    private static final class Slot {
        Art art;
        Surface surface;
        float size = 2;
        int angle, glow;
        int opacity = 100;
    }

    public StickerPanel(ItemStack gun) {
        gunId = IGun.getIGunOrNull(gun).getGunId(gun);
        hotbar = Minecraft.getInstance().player.getInventory().selected;
        original = placed = preview = StickerRenderer.get(gun);
        for (int i = 0; i < slots.length; i++) slots[i] = new Slot();
        for (Layer layer : original.layers()) {
            Slot slot = slots[layer.slot()];
            slot.surface = layer.surface();
            slot.art = layer.art();
            slot.size = layer.size();
            slot.angle = layer.angle();
            slot.opacity = layer.opacity();
            slot.glow = layer.glow();
        }
        for (int i = 0; i < DESIGNS.length; i++) {
            try {
                designs[i] = StickerImages.bundled(DESIGNS[i]);
            } catch (IOException | RuntimeException invalid) {
                feedback = "invalid";
            }
        }
    }

    public GunStickers preview(ItemStack stack) {
        ItemStack gun = GunRecolorGuiState.gun();
        if (stack == gun) return preview;
        // TaCZ may hold a display copy during the refit transition.
        var player = Minecraft.getInstance().player;
        if (player == null || stack == player.getOffhandItem()) return null;
        return ItemStack.matches(stack, gun) ? preview : null;
    }

    private GunStickers layout(Surface hover) {
        List<Layer> layers = new ArrayList<>(slots.length);
        for (int i = 0; i < slots.length; i++) {
            Slot slot = slots[i];
            Surface surface = slot.surface;
            if (surface == null && i == selected) surface = hover;
            if (surface != null && slot.art != null) {
                layers.add(new Layer(i, slot.art, surface, slot.size, slot.angle, slot.opacity, slot.glow));
            }
        }
        return layers.isEmpty() ? GunStickers.EMPTY : new GunStickers(layers);
    }

    private void update() {
        placed = layout(null);
        preview = hovered == null ? placed : layout(hovered);
        feedback = null;
    }

    private void selectArt(Art art) {
        cancelHover();
        slots[selected].art = art;
        update();
    }

    public void cancelHover() {
        StickerPicker.finish();
        hovered = null;
        preview = placed;
        confirmPick = false;
        refreshAt = 0;
    }

    public void commit() {
        cancelHover();
        if (placed.equals(original)) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.getInventory().selected != hotbar) return;
        ItemStack gun = player.getMainHandItem();
        IGun item = IGun.getIGunOrNull(gun);
        if (item == null || !gunId.equals(item.getGunId(gun))) return;
        placed.save(gun);
        NetworkHandler.CHANNEL.sendToServer(new ClientMessageGunStickers(gunId, hotbar, placed));
        original = placed;
    }

    public void press(double x, double y) {
        pressX = x;
        pressY = y;
        clicking = slots[selected].surface == null;
    }

    public void move(double x, double y) {
        if (clicking && (Math.abs(x - pressX) > 2 || Math.abs(y - pressY) > 2)) {
            clicking = false;
            cancelHover();
        }
    }

    public void hover(double x, double y) {
        Slot slot = slots[selected];
        if (slot.surface != null || slot.art == null || confirmPick || clicking) return;
        long now = System.nanoTime();
        // Mouse movement is sampled on the next gun draw. A stationary pointer also follows
        // zoom easing and the refit animation, without walking all cubes on every frame.
        if (x == sampleX && y == sampleY && now < refreshAt) return;
        sampleX = x;
        sampleY = y;
        refreshAt = now + 80_000_000L;
        StickerPicker.request(x, y);
    }

    public void release(double x, double y) {
        move(x, y);
        if (!clicking) return;
        clicking = false;
        if (slots[selected].art == null) {
            feedback = "select";
            return;
        }
        if (hovered != null && !StickerPicker.active() && Math.abs(pressX - sampleX) <= 1
                && Math.abs(pressY - sampleY) <= 1) {
            place(hovered);
            return;
        }
        confirmPick = true;
        StickerPicker.request(pressX, pressY);
    }

    private void place(Surface hit) {
        Slot slot = slots[selected];
        if (slot.surface != null || slot.art == null) return;
        slot.surface = hit;
        hovered = null;
        update();
    }

    public void finishPick() {
        if (RefitViewMode.isPanning() || (RefitViewMode.isDragging() && !clicking)) {
            cancelHover();
            return;
        }
        if (!StickerPicker.active()) return;
        Surface hit = StickerPicker.finish();
        if (confirmPick) {
            confirmPick = false;
            if (hit != null) {
                place(hit);
                return;
            }
            feedback = "miss";
        }
        if (hit != null) feedback = null;
        if (java.util.Objects.equals(hit, hovered)) return;
        hovered = hit;
        preview = hit == null ? placed : layout(hit);
    }

    public void importPng(Path path) {
        if (path == null) return;
        try {
            selectArt(StickerImages.load(path));
        } catch (IOException | RuntimeException invalid) {
            feedback = "invalid";
        }
    }

    private static Component label(String name) {
        return Component.translatable("gui.taczfixes.recolor.sticker." + name);
    }

    public void build(int x, int y, int w, int height, int footer, Consumer<AbstractWidget> add, Runnable rebuild) {
        int row = height / 7;
        int cell = (w + 2) / slots.length;
        for (int i = 0; i < slots.length; i++) {
            int index = i;
            Component title = Component.translatable("gui.taczfixes.recolor.sticker.slot", index + 1);
            add.accept(new ImageButton(x + index * cell, y, cell - 2, row - 2, title,
                    () -> slots[index].art, index == selected, b -> {
                cancelHover();
                selected = index;
                feedback = null;
                rebuild.run();
            }));
        }
        int artWidth = Math.min(27, row);
        for (int i = 0; i < DESIGNS.length; i++) {
            int index = i;
            var button = new ImageButton(x + i * artWidth, y + row + 2, artWidth - 2, row - 4,
                    label(DESIGNS[i]), () -> designs[index], false, b -> selectArt(designs[index]));
            button.active = designs[i] != null;
            add.accept(button);
        }
        int offset = DESIGNS.length * artWidth;
        add.accept(new RecolorActionButton(x + offset, y + row + 2, w - offset, row - 4, label("import"),
                button -> importPng(StickerImages.choose())).primary());
        add.accept(new RecolorPanelBackground(x, y + 2 * row, w, row) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                var font = Minecraft.getInstance().font;
                String hint = feedback;
                if (hint == null && slots[selected].surface != null) hint = "locked";
                if (hint == null) hint = slots[selected].art == null ? "select" : "place";
                graphics.drawString(font, RecolorActionButton.fit(label(hint), w), x, getY() + (row - 8) / 2,
                        feedback == null ? RecolorActionButton.MUTED : RecolorActionButton.ACCENT, false);
            }
        });
        Slot slot = slots[selected];
        slider(add, x, y + 3 * row, w, row, "size", Math.sqrt((slot.size - GunStickers.MIN_SIZE)
                        / (GunStickers.MAX_SIZE - GunStickers.MIN_SIZE)),
                value -> String.format(Locale.ROOT, "%.2f", size(value)), value -> slot.size = size(value));
        slider(add, x, y + 4 * row, w, row, "angle", slot.angle / 360.0,
                value -> Math.round(value * 360) + "°", value -> slot.angle = (int) Math.round(value * 360));
        slider(add, x, y + 5 * row, w, row, "opacity", slot.opacity / 100.0,
                value -> Math.round(value * 100) + "%", value -> slot.opacity = (int) Math.round(value * 100));
        slider(add, x, y + 6 * row, w, row, "glow", slot.glow / 100.0,
                value -> Math.round(value * 100) + "%", value -> slot.glow = (int) Math.round(value * 100));
        add.accept(new RecolorActionButton(x, footer, w - 48, 19, label("remove"), button -> {
            cancelHover();
            slots[selected] = new Slot();
            update();
            // The server must see the empty slot before a second placement in this session.
            if (slot.surface != null) commit();
            rebuild.run();
        }));
    }

    private static float size(double position) {
        return (float) (GunStickers.MIN_SIZE + position * position * (GunStickers.MAX_SIZE - GunStickers.MIN_SIZE));
    }

    private void slider(Consumer<AbstractWidget> add, int x, int y, int w, int h, String key,
                        double value, DoubleFunction<String> format, DoubleConsumer edit) {
        add.accept(new RecolorSlider(x, y, w, h, value, label(key), format, position -> {
            edit.accept(position);
            update();
        }, () -> {}));
    }

    private static final class ImageButton extends RecolorActionButton {
        private final Supplier<Art> image;
        private final boolean selected;

        ImageButton(int x, int y, int w, int h, Component name, Supplier<Art> image, boolean selected, OnPress action) {
            super(x, y, w, h, name, action);
            this.image = image;
            this.selected = selected;
            setTooltip(Tooltip.create(name));
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            graphics.fill(x, y, x + w, y + h, isHoveredOrFocused() ? HOVER : BASE);
            if (selected) graphics.fill(x, y + h - 2, x + w, y + h, ACCENT);
            Art art = image.get();
            if (art == null) {
                graphics.drawCenteredString(Minecraft.getInstance().font, "+", x + w / 2, y + (h - 8) / 2, MUTED);
                return;
            }
            float scale = Math.min((w - 4f) / art.width, (h - 5f) / art.height);
            int width = Math.max(1, Math.round(scale * art.width));
            int height = Math.max(1, Math.round(scale * art.height));
            RenderSystem.enableBlend();
            graphics.blit(StickerRenderer.texture(art), x + (w - width) / 2, y + (h - height) / 2,
                    width, height, 0f, 0f, art.width, art.height, art.width, art.height);
            RenderSystem.disableBlend();
        }
    }
}
