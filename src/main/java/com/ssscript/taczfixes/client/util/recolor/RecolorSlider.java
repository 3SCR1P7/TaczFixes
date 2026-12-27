package com.ssscript.taczfixes.client.util.recolor;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.DoubleFunction;
import java.util.function.DoubleConsumer;
import java.util.function.IntUnaryOperator;

import static com.ssscript.taczfixes.client.util.recolor.RecolorActionButton.*;

public final class RecolorSlider extends AbstractSliderButton implements RecolorPanelWidget {
    private final Component caption;
    private final DoubleFunction<String> format;
    private final DoubleConsumer onChange;
    private final Runnable onCommit;
    private String readout;
    private IntUnaryOperator colors;
    private int segments;

    public RecolorSlider(int x, int y, int width, int height, double value, Component caption,
                         DoubleFunction<String> format, DoubleConsumer onChange, Runnable onCommit) {
        super(x, y, width, height, Component.empty(), value);
        this.caption = caption;
        this.format = format;
        this.onChange = onChange;
        this.onCommit = onCommit;
        updateMessage();
    }

    void gradient(int segments, IntUnaryOperator colors) {
        this.segments = segments;
        this.colors = colors;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        var font = Minecraft.getInstance().font;
        int x = getX(), y = getY(), w = getWidth();
        int numberWidth = font.width(readout);
        int textY = y + (getHeight() - 15) / 2;
        graphics.drawString(font, fit(caption, w - numberWidth - 4), x, textY, active ? TEXT : DISABLED, false);
        graphics.drawString(font, readout, x + w - numberWidth, textY, active ? MUTED : DISABLED, false);
        int trackY = textY + 11;
        int thumb = x + 4 + (int) Math.round(value * (w - 8));
        if (colors != null && active) {
            // Rotate the vertical GUI gradient so the entire hue spectrum needs just six quads.
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(x + 4, trackY + 4, 0);
            pose.mulPose(Axis.ZN.rotationDegrees(90));
            int start = colors.applyAsInt(0);
            for (int i = 0; i < segments; i++) {
                int end = colors.applyAsInt(i + 1);
                graphics.fillGradient(0, i * (w - 8) / segments, 5, (i + 1) * (w - 8) / segments,
                        0xFF000000 | start, 0xFF000000 | end);
                start = end;
            }
            pose.popPose();
        } else {
            graphics.fill(x + 4, trackY, x + w - 4, trackY + 3, 0xFF505356);
            graphics.fill(x + 4, trackY, thumb, trackY + 3, active ? ACCENT : DISABLED);
        }
        int radius = active && isHoveredOrFocused() ? 2 : 1;
        graphics.fill(thumb - radius - 1, trackY - 2, thumb + radius + 2, trackY + 5, 0xFF121415);
        graphics.fill(thumb - radius, trackY - 1, thumb + radius + 1, trackY + 4, active ? TEXT : DISABLED);
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        super.onRelease(mouseX, mouseY);
        onCommit.run();
    }

    public double value() {
        return value;
    }

    public void setSilently(double value) {
        this.value = Mth.clamp(value, 0.0D, 1.0D);
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        readout = format.apply(value);
        setMessage(caption.copy().append(" " + readout));
    }

    @Override
    protected void applyValue() {
        onChange.accept(value);
    }
}
