package com.ssscript.taczfixes.client.util.recolor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

public class RecolorActionButton extends Button implements RecolorPanelWidget {
    public static final int TEXT = 0xFFF3EFE0;
    public static final int MUTED = 0xFFB4B5AE;
    public static final int DISABLED = 0xFF858884;
    public static final int ACCENT = 0xFFFFC568;
    public static final int BASE = 0xFF303335;
    public static final int HOVER = 0xFF424649;
    private boolean primary;
    private BooleanSupplier toggle;

    public RecolorActionButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    public RecolorActionButton primary() {
        primary = true;
        return this;
    }

    public RecolorActionButton toggle(BooleanSupplier state) {
        toggle = state;
        return this;
    }

    public static String fit(Component message, int width) {
        var font = Minecraft.getInstance().font;
        String text = message.getString();
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var font = Minecraft.getInstance().font;
        int x = getX(), y = getY(), right = x + getWidth();
        boolean hover = active && isHoveredOrFocused();
        int textY = y + (getHeight() - 8) / 2;
        if (toggle != null) {
            boolean on = toggle.getAsBoolean();
            if (hover) graphics.fill(x, y, right, y + getHeight(), BASE);
            graphics.drawString(font, fit(getMessage(), getWidth() - 28), x + 1, textY, active ? TEXT : DISABLED, false);
            int rail = active && on ? ACCENT : active ? 0xFF686C6E : BASE;
            int knob = on ? right - 9 : right - 19;
            graphics.fill(right - 21, textY - 1, right - 1, textY + 9, rail);
            graphics.fill(knob, textY + 1, knob + 6, textY + 7, active ? on ? 0xFF242526 : TEXT : DISABLED);
            return;
        }
        int background = hover ? HOVER : BASE;
        int color = active ? TEXT : DISABLED;
        if (primary && active) {
            background = hover ? 0xFFFFD89A : ACCENT;
            color = 0xFF211C14;
        }
        graphics.fill(x, y, right, y + getHeight(), background);
        String text = fit(getMessage(), getWidth() - 4);
        graphics.drawString(font, text, x + (getWidth() - font.width(text)) / 2, textY, color, false);
    }
}
