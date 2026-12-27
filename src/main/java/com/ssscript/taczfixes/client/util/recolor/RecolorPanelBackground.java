package com.ssscript.taczfixes.client.util.recolor;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** 左侧调色面板背景(同时拦截模型拖动点击)。 */
public class RecolorPanelBackground extends AbstractWidget implements RecolorPanelWidget {

    public RecolorPanelBackground(int x, int y, int width, int height) {
        super(x, y, width, height, Component.empty());
    }

    /** 仅作背景与拖动拦截判定, 不消费点击, 否则会挡住面板内的按钮/滑条。 */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), right = x + getWidth(), bottom = y + getHeight();
        graphics.fill(x + 2, y + 2, right + 2, bottom + 2, 0x45000000);
        graphics.fill(x, y, right, bottom, 0xF016191B);
        graphics.fill(x, bottom - 31, right, bottom, 0xB00F1113);
        graphics.fill(x + 8, bottom - 31, right - 8, bottom - 30, 0xFF393B3C);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
