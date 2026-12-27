package com.ssscript.taczfixes.client.util.recolor;

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public final class RecolorCamoButton extends RecolorActionButton {
    public RecolorCamoButton(int x, int y, int width, int height, OnPress onPress) {
        super(x, y, width, height, Component.empty(), onPress);
    }

    @Override
    public void setMessage(Component message) {
        super.setMessage(message);
        setTooltip(fit(message, getWidth() - 4).equals(message.getString()) ? null : Tooltip.create(message));
    }
}
