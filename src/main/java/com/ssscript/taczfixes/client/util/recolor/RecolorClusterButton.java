package com.ssscript.taczfixes.client.util.recolor;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Shared swatch for texture clusters and outline/particle colors. */
public final class RecolorClusterButton extends RecolorActionButton {
    private int rgb;
    private int original;
    private boolean selected;

    public RecolorClusterButton(int x, int y, int width, int height, Component label, OnPress press) {
        super(x, y, width, height, label, press);
        setTooltip(Tooltip.create(label));
    }

    public void display(int rgb, int original, boolean selected) {
        this.rgb = rgb;
        this.original = original;
        this.selected = selected;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000 | rgb);
        if (original != rgb) graphics.fill(x + 1, y + h - 4, x + w - 1, y + h - 1, 0xFF000000 | original);
        if (selected || isHoveredOrFocused()) {
            graphics.renderOutline(x, y, w, h, selected ? TEXT : MUTED);
            graphics.renderOutline(x + 1, y + 1, w - 2, h - 2, 0xBB101010);
        }
        if (selected) {
            graphics.fill(x + 2, y + 2, x + 8, y + 8, 0xCC131313);
            graphics.fill(x + 3, y + 3, x + 7, y + 7, TEXT);
        }
    }
}
