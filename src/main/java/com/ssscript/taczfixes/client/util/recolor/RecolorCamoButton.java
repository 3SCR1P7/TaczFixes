package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public final class RecolorCamoButton extends RecolorActionButton {
    private final boolean opensList;
    private boolean selected;
    private int color;

    public RecolorCamoButton(int x, int y, int width, int height, boolean opensList, OnPress onPress) {
        super(x, y, width, height, Component.empty(), onPress);
        this.opensList = opensList;
    }

    public void display(DynamicCamo.Entry entry, boolean equipped, Component requirement) {
        selected = equipped;
        active = requirement == null;
        color = entry == null ? DynamicCamo.Rarity.NORMAL.color : entry.rarity().color;
        Component name = entry == null ? Component.translatable("gui.taczfixes.recolor.camo_none") : entry.displayName();
        setMessage(opensList ? Component.translatable("gui.taczfixes.recolor.camo", name) : name);
        var tooltip = name.copy().withStyle(style -> style.withColor(color & 0xFFFFFF));
        if (requirement != null) tooltip.append("\n").append(requirement.copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        boolean clipped = Minecraft.getInstance().font.width(getMessage()) > getWidth() - 26;
        setTooltip(requirement != null || clipped ? Tooltip.create(tooltip) : null);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        var font = Minecraft.getInstance().font;
        int left = getX(), right = left + getWidth(), top = getY(), center = top + getHeight() / 2;
        int background = active && isHoveredOrFocused() ? HOVER : selected || opensList ? BASE : 0xFF212426;
        graphics.fill(left, top, right, top + getHeight(), background);
        if (selected) graphics.fill(left, top, left + 2, top + getHeight(), ACCENT);
        graphics.drawString(font, fit(getMessage(), getWidth() - 26), left + 6, center - 4, color, false);
        if (opensList) {
            graphics.drawString(font, ">", right - 12, center - 4, MUTED, false);
        } else if (!active) {
            graphics.fill(right - 13, center - 5, right - 8, center, MUTED);
            graphics.fill(right - 12, center - 4, right - 9, center, background);
            graphics.fill(right - 14, center - 1, right - 7, center + 4, MUTED);
            graphics.fill(right - 11, center, right - 10, center + 3, background);
        } else if (selected) {
            graphics.fill(right - 13, center - 2, right - 8, center + 3, ACCENT);
        }
    }
}
