package com.ssscript.taczfixes.client.screen;

import me.shedaniel.clothconfig2.gui.entries.TooltipListEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

final class ConfigActionEntry extends TooltipListEntry<Void> {
    // Cloth Config reserves 148 pixels for a numeric field and its reset button.
    static final int NUMERIC_COLUMN_WIDTH = 148;

    private final Button button;

    ConfigActionEntry(Component label, Component buttonLabel, Consumer<Screen> action) {
        this(label, buttonLabel, 80, action);
    }

    ConfigActionEntry(Component label, Component buttonLabel, int buttonWidth, Consumer<Screen> action) {
        super(label, Optional::empty);
        button = Button.builder(buttonLabel, ignored -> action.accept(getConfigScreen())).size(buttonWidth, 20).build();
    }

    @Override
    public void render(GuiGraphics graphics, int index, int y, int x, int width, int height,
                       int mouseX, int mouseY, boolean hovered, float partialTick) {
        super.render(graphics, index, y, x, width, height, mouseX, mouseY, hovered, partialTick);
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, font.plainSubstrByWidth(getFieldName().getString(), Math.max(0, width - button.getWidth() - 10)),
                x, y + 6, getPreferredTextColor());
        button.setPosition(x + width - button.getWidth(), y);
        button.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public Void getValue() {
        return null;
    }

    @Override
    public Optional<Void> getDefaultValue() {
        return Optional.empty();
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return List.of(button);
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
        return List.of(button);
    }
}
