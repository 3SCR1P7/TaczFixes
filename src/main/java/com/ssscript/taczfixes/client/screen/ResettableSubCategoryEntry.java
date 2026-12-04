package com.ssscript.taczfixes.client.screen;

import me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

final class ResettableSubCategoryEntry extends SubCategoryListEntry {
    private static final Component RESET_LABEL = Component.translatable("text.cloth-config.reset_value");

    private final Button resetButton;
    private final int resetButtonWidth;
    private final BooleanSupplier canReset;

    ResettableSubCategoryEntry(Component title, List<? extends me.shedaniel.clothconfig2.api.AbstractConfigListEntry> entries,
                               boolean expanded, BooleanSupplier canReset, Runnable reset) {
        super(title, new ArrayList<>(entries), expanded);
        this.canReset = canReset;
        this.resetButtonWidth = Minecraft.getInstance().font.width(RESET_LABEL) + 6;
        this.resetButton = Button.builder(RESET_LABEL, button -> reset.run())
                .size(resetButtonWidth, 20)
                .build();
    }

    @Override
    public void render(GuiGraphics graphics, int index, int y, int x, int width, int height,
                       int mouseX, int mouseY, boolean hovered, float partialTick) {
        resetButton.active = canReset.getAsBoolean();
        super.render(graphics, index, y, x, width - resetButtonWidth - 4, height,
                mouseX, mouseY, hovered, partialTick);
        resetButton.setPosition(x + width - resetButtonWidth, y + 2);
        resetButton.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (resetButton.isMouseOver(mouseX, mouseY)) {
            return resetButton.mouseClicked(mouseX, mouseY, button);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return resetButton.mouseReleased(mouseX, mouseY, button) || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public List<? extends GuiEventListener> children() {
        List<GuiEventListener> children = new ArrayList<>(super.children());
        children.add(resetButton);
        return children;
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
        List<NarratableEntry> children = new ArrayList<>(super.narratables());
        children.add(resetButton);
        return children;
    }
}
