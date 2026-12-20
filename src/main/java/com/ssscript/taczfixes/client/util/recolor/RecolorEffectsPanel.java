package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class RecolorEffectsPanel {
    private static final int ROWS = 16;
    private static final String[] PARTICLES = {"galactic", "star", "triangle"};

    private final Consumer<GunCosmetics> preview;
    private final Runnable commit;
    private boolean outline;
    private final List<Integer> colors;
    private final List<RecolorActionButton> swatches = new ArrayList<>();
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
    private RecolorSlider hue;
    private RecolorSlider saturation;
    private RecolorSlider value;
    private int row;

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

    public void build(int x, int y, int w, Consumer<AbstractWidget> add, Runnable back, Runnable done) {
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        row = Mth.clamp((screenHeight - 12) / ROWS, 14, 20);
        int height = 10 + ROWS * row;
        y = Math.min(y, screenHeight - height - 2);
        add.accept(new RecolorPanelBackground(x, y, w, height));
        int left = x + 4;
        int top = y + 5;
        int inner = w - 8;
        int half = (inner - 4) / 2;
        add.accept(new RecolorActionButton(left, top, inner, row - 2, toggle("outline", outline), b -> {
            outline = !outline;
            b.setMessage(toggle("outline", outline));
            updateAndCommit();
        }));
        int colorY = top + row;
        for (int i = 0; i < GunCosmetics.MAX_COLORS; i++) {
            RecolorActionButton swatch = swatch(left, colorY, i);
            swatches.add(swatch);
            add.accept(swatch);
        }
        addColor = new RecolorActionButton(left + inner - 38, colorY, 18, row - 2, Component.literal("+"), b -> {
            int next = GunRecolorManager.hsvToRgb((float) hue.value() + 1f / 6f, 0.8f, 1f);
            colors.add(selected + 1, next);
            selectColor(selected + 1);
            updateAndCommit();
        });
        removeColor = new RecolorActionButton(left + inner - 18, colorY, 18, row - 2, Component.literal("-"), b -> {
            colors.remove(selected);
            selectColor(Math.min(selected, colors.size() - 1));
            updateAndCommit();
        });
        addColor.setTooltip(Tooltip.create(label("add_color")));
        removeColor.setTooltip(Tooltip.create(label("remove_color")));
        add.accept(addColor);
        add.accept(removeColor);
        hue = colorSlider(left, top + 2 * row, inner, "hue", 360);
        saturation = colorSlider(left, top + 3 * row, inner, "saturation", 100);
        value = colorSlider(left, top + 4 * row, inner, "value", 100);
        add.accept(hue);
        add.accept(saturation);
        add.accept(value);
        angleSlider = slider(left, top + 5 * row, inner, "angle", angle, 90, 0, v -> angle = v, add);
        scrollButton = new RecolorActionButton(left, top + 6 * row, inner, row - 2, toggle("scroll", scrolling), b -> {
            scrolling = !scrolling;
            b.setMessage(toggle("scroll", scrolling));
            scrollSlider.active = scrolling;
            updateAndCommit();
        });
        add.accept(scrollButton);
        scrollSlider = slider(left, top + 7 * row, inner, "scroll_speed", scrollSpeed - 1,
                GunCosmetics.MAX_SCROLL_SPEED - 1, 1, v -> scrollSpeed = v, add);
        selectColor(0);
        slider(left, top + 8 * row, inner, "width", width - 1, GunCosmetics.MAX_WIDTH - 1, 1, v -> width = v, add);
        slider(left, top + 9 * row, inner, "brightness", brightness / 2.0, 100, 0, v -> brightness = v * 2, add);
        add.accept(new RecolorActionButton(left, top + 10 * row, inner, row - 2, toggle("particles", particles), b -> {
            particles = !particles;
            b.setMessage(toggle("particles", particles));
            updateAndCommit();
        }));
        add.accept(new RecolorActionButton(left, top + 11 * row, inner, row - 2, mode("shape", PARTICLES[particleType]), b -> {
            // Keep saved shape ids while cycling star -> letters -> triangle.
            particleType = (particleType + 2) % PARTICLES.length;
            b.setMessage(mode("shape", PARTICLES[particleType]));
            updateAndCommit();
        }));
        add.accept(new RecolorActionButton(left, top + 12 * row, inner, row - 2, toggle("random_orientation", randomOrientation), b -> {
            randomOrientation = !randomOrientation;
            b.setMessage(toggle("random_orientation", randomOrientation));
            updateAndCommit();
        }));
        slider(left, top + 13 * row, inner, "probability", probability, 100, 0, v -> probability = v, add);
        slider(left, top + 14 * row, inner, "speed", particleSpeed, GunCosmetics.MAX_PARTICLE_SPEED, 0,
                v -> particleSpeed = v, add);
        add.accept(new RecolorActionButton(left, top + 15 * row, half, row - 2, label("back"), b -> back.run()));
        add.accept(new RecolorActionButton(left + half + 4, top + 15 * row, half, row - 2,
                Component.translatable("gui.taczfixes.recolor.done"), b -> done.run()));
    }

    private RecolorActionButton swatch(int x, int y, int index) {
        return new RecolorActionButton(x, y, 18, row - 2, label("color", index + 1), b -> selectColor(index)) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                graphics.fill(getX() + 2, getY() + 2, getX() + getWidth() - 2, getY() + getHeight() - 2,
                        0xFF000000 | colors.get(index));
                graphics.renderOutline(getX(), getY(), getWidth(), getHeight(),
                        selected == index ? 0xFFFFFFFF : isHovered ? 0xFF89B6FF : 0xFF343D4C);
            }
        };
    }

    private RecolorSlider colorSlider(int x, int y, int w, String key, int scale) {
        return new RecolorSlider(x, y, w, row - 2, 0, this::applyColor)
                .label(v -> label(key, Math.round(v * scale)).getString()).onCommit(commit);
    }

    private void selectColor(int index) {
        selected = index;
        int count = colors.size();
        int left = swatches.get(0).getX();
        int space = addColor.getX() - left;
        for (int i = 0; i < swatches.size(); i++) {
            RecolorActionButton button = swatches.get(i);
            button.visible = button.active = i < count;
            button.setX(left + i * space / count);
            button.setWidth((i + 1) * space / count - i * space / count - 2);
        }
        addColor.active = count < GunCosmetics.MAX_COLORS;
        removeColor.active = count > 1;
        angleSlider.active = scrollButton.active = count > 1;
        scrollSlider.active = count > 1 && scrolling;
        int rgb = colors.get(index);
        float[] hsv = GunRecolorManager.rgbToHsv((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        hue.setSilently(hsv[0]);
        saturation.setSilently(hsv[1]);
        value.setSilently(hsv[2]);
    }

    private void applyColor() {
        int rgb = GunRecolorManager.hsvToRgb((float) hue.value(), (float) saturation.value(), (float) value.value());
        colors.set(selected, rgb);
        update();
    }

    private RecolorSlider slider(int x, int y, int w, String key, double value, int max, int offset,
                        java.util.function.IntConsumer set, Consumer<AbstractWidget> add) {
        RecolorSlider[] widget = new RecolorSlider[1];
        widget[0] = new RecolorSlider(x, y, w, row - 2, value / max, () -> {
            set.accept(offset + (int) Math.round(widget[0].value() * max));
            update();
        }).label(v -> label(key, offset + Math.round(v * max)).getString()).onCommit(commit);
        add.accept(widget[0]);
        return widget[0];
    }

    private void update() {
        preview.accept(new GunCosmetics(outline, colors, angle, scrolling, scrollSpeed, width,
                particles, particleType, probability, brightness, particleSpeed, randomOrientation));
    }

    private void updateAndCommit() {
        update();
        commit.run();
    }

    private static Component toggle(String key, boolean value) {
        return label(key, Component.translatable(value ? "options.on" : "options.off"));
    }

    private static Component mode(String key, String value) {
        return label(key, label(value));
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.taczfixes.recolor.effects." + key, args);
    }
}
