package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import java.util.function.IntConsumer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class RecolorEffectsPanel {
    private static final String[] PARTICLES = {"galactic", "star", "triangle"};

    private final Consumer<GunCosmetics> preview;
    private final Runnable commit;
    private boolean outline;
    private final List<Integer> colors;
    private final List<RecolorClusterButton> swatches = new ArrayList<>();
    private RecolorActionButton addColor;
    private RecolorActionButton removeColor;
    private RecolorSlider angleSlider;
    private RecolorActionButton scrollButton;
    private RecolorSlider scrollSlider;
    private int angle;
    private boolean scrolling;
    private int scrollSpeed;
    private int width;
    private int brightness;
    private boolean particles;
    private int particleType;
    private int probability;
    private int particleSpeed;
    private boolean randomOrientation;
    private int selected;
    private RecolorHsv editor;

    public RecolorEffectsPanel(GunCosmetics settings, Consumer<GunCosmetics> preview, Runnable commit) {
        this.preview = preview;
        this.commit = commit;
        outline = settings.outline();
        colors = new ArrayList<>(settings.colors());
        angle = settings.angle();
        scrolling = settings.scrolling();
        scrollSpeed = settings.scrollSpeed();
        width = settings.width();
        brightness = settings.brightness();
        particles = settings.particles();
        particleType = settings.particleType();
        probability = settings.probability();
        particleSpeed = settings.particleSpeed();
        randomOrientation = settings.randomOrientation();
    }

    public void build(int x, int y, int w, int height, boolean particlePage, Consumer<AbstractWidget> add) {
        int row = height / 10;
        y += (height - row * 10) / 2;
        if (particlePage) {
            add.accept(new RecolorActionButton(x, y, w, row - 2, label("particles"), b -> {
                particles = !particles;
                updateAndCommit();
            }).toggle(() -> particles));
        } else {
            add.accept(new RecolorActionButton(x, y, w, row - 2, label("outline"), b -> {
                outline = !outline;
                updateAndCommit();
            }).toggle(() -> outline));
        }
        int colorY = y + row;
        for (int i = 0; i < GunCosmetics.MAX_COLORS; i++) {
            int index = i;
            var swatch = new RecolorClusterButton(x, colorY, 18, row - 2, label("color", i + 1), b -> selectColor(index));
            swatches.add(swatch);
            add.accept(swatch);
        }
        addColor = new RecolorActionButton(x + w - 38, colorY, 18, row - 2, Component.literal("+"), b -> {
            int next = GunRecolorManager.hsvToRgb(editor.hue() + 1f / 6f, 0.8f, 1f);
            colors.add(selected + 1, next);
            selectColor(selected + 1);
            updateAndCommit();
        });
        removeColor = new RecolorActionButton(x + w - 18, colorY, 18, row - 2, Component.literal("-"), b -> {
            colors.remove(selected);
            selectColor(Math.min(selected, colors.size() - 1));
            updateAndCommit();
        });
        addColor.setTooltip(Tooltip.create(label("add_color")));
        removeColor.setTooltip(Tooltip.create(label("remove_color")));
        add.accept(addColor);
        add.accept(removeColor);
        editor = new RecolorHsv(x, y + 2 * row, w, 3 * row, add, rgb -> {
            colors.set(selected, rgb);
            swatches.get(selected).display(rgb, rgb, true);
            update();
        }, commit);
        int top = y + 5 * row;
        if (particlePage) {
            for (int i = 0; i < PARTICLES.length; i++) {
                int shape = (1 + i * 2) % PARTICLES.length;
                int left = i * (w + 3) / 3;
                int right = (i + 1) * (w + 3) / 3 - 3;
                add.accept(shapeButton(x + left, top + 3, right - left, 2 * row - 6, shape));
            }
            add.accept(new RecolorActionButton(x, top + 2 * row, w, row - 2, label("random_orientation"), b -> {
                randomOrientation = !randomOrientation;
                updateAndCommit();
            }).toggle(() -> randomOrientation));
            add.accept(slider(x, top + 3 * row, w, row, "probability", probability, 0, 100, "%", v -> probability = v));
            add.accept(slider(x, top + 4 * row, w, row, "speed", particleSpeed, 0, GunCosmetics.MAX_PARTICLE_SPEED, "%", v -> particleSpeed = v));
        } else {
            add.accept(slider(x, top, w, row, "width", width, 1, GunCosmetics.MAX_WIDTH, "", v -> width = v));
            add.accept(slider(x, top + row, w, row, "brightness", brightness / 2.0, 0, 100, "%", v -> brightness = v * 2));
            angleSlider = slider(x, top + 2 * row, w, row, "angle", angle, 0, 90, "°", v -> angle = v);
            add.accept(angleSlider);
            scrollButton = new RecolorActionButton(x, top + 3 * row, w, row, label("scroll"), b -> {
                scrolling = !scrolling;
                scrollSlider.active = scrolling;
                updateAndCommit();
            }).toggle(() -> scrolling);
            add.accept(scrollButton);
            scrollSlider = slider(x, top + 4 * row, w, row, "scroll_speed", scrollSpeed, 1,
                    GunCosmetics.MAX_SCROLL_SPEED, "%", v -> scrollSpeed = v);
            add.accept(scrollSlider);
        }
        selectColor(0);
    }

    private RecolorActionButton shapeButton(int x, int y, int w, int h, int shape) {
        var button = new RecolorActionButton(x, y, w, h, label(PARTICLES[shape]), b -> {
            particleType = shape;
            updateAndCommit();
        }) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                var font = Minecraft.getInstance().font;
                boolean chosen = particleType == shape;
                int ink = chosen ? ACCENT : TEXT;
                int cx = x + w / 2, cy = y + (h - 10) / 2;
                graphics.fill(x, y, x + w, y + h, isHoveredOrFocused() ? HOVER : BASE);
                if (chosen) graphics.fill(x, y + h - 1, x + w, y + h, ACCENT);
                if (shape == 0) {
                    graphics.fill(cx - 3, cy - 4, cx - 1, cy + 4, ink);
                    graphics.fill(cx - 1, cy + 2, cx + 2, cy + 4, ink);
                    graphics.fill(cx + 1, cy - 2, cx + 3, cy + 4, ink);
                    graphics.fill(cx + 3, cy - 2, cx + 5, cy, ink);
                } else if (shape == 1) {
                    graphics.fill(cx - 4, cy, cx + 5, cy + 1, ink);
                    graphics.fill(cx, cy - 4, cx + 1, cy + 5, ink);
                    graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, ink);
                } else {
                    for (int i = 0; i < 4; i++) {
                        graphics.fill(cx - i, cy - 4 + i * 2, cx - i + 1, cy - 2 + i * 2, ink);
                        graphics.fill(cx + i, cy - 4 + i * 2, cx + i + 1, cy - 2 + i * 2, ink);
                    }
                    graphics.fill(cx - 4, cy + 4, cx + 5, cy + 5, ink);
                }
                String name = fit(getMessage(), w - 2);
                graphics.drawString(font, name, cx - font.width(name) / 2, y + h - 11, ink, false);
            }
        };
        button.setTooltip(Tooltip.create(label(PARTICLES[shape])));
        return button;
    }

    private void selectColor(int index) {
        selected = index;
        int count = colors.size();
        int left = swatches.get(0).getX();
        int space = addColor.getX() - left;
        for (int i = 0; i < swatches.size(); i++) {
            var swatch = swatches.get(i);
            swatch.visible = swatch.active = i < count;
            if (!swatch.visible) continue;
            swatch.setX(left + i * space / count);
            swatch.setWidth((i + 1) * space / count - i * space / count - 2);
            swatch.display(colors.get(i), colors.get(i), selected == i);
        }
        addColor.active = count < GunCosmetics.MAX_COLORS;
        removeColor.active = count > 1;
        if (angleSlider != null) {
            angleSlider.active = scrollButton.active = count > 1;
            scrollSlider.active = count > 1 && scrolling;
        }
        editor.setColor(colors.get(index));
    }

    private RecolorSlider slider(int x, int y, int w, int height, String key, double initial, int min,
                                 int max, String suffix, IntConsumer set) {
        int range = max - min;
        return new RecolorSlider(x, y, w, height, (initial - min) / range, label(key),
                v -> (min + Math.round(v * range)) + suffix, v -> {
                    set.accept(min + (int) Math.round(v * range));
                    update();
                }, commit);
    }

    private void update() {
        preview.accept(new GunCosmetics(outline, colors, angle, scrolling, scrollSpeed, width,
                particles, particleType, probability, brightness, particleSpeed, randomOrientation));
    }

    private void updateAndCommit() {
        update();
        commit.run();
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.taczfixes.recolor.effects." + key, args);
    }
}
