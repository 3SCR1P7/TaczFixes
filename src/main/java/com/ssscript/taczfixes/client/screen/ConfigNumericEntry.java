package com.ssscript.taczfixes.client.screen;

import me.shedaniel.clothconfig2.gui.entries.DoubleListEntry;
import me.shedaniel.clothconfig2.gui.entries.IntegerListEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ConfigNumericEntry {
    private static final int MESSAGE_HEIGHT = 11;

    private ConfigNumericEntry() {
    }

    static DoubleListEntry decimal(Component label, double initial, double defaults, Consumer<Double> save) {
        return new DoubleListEntry(label, initial, Component.translatable("text.cloth-config.reset_value"),
                () -> defaults, save) {
            @Override
            public int getItemHeight() {
                return super.getItemHeight() + (getConfigError().isPresent() ? MESSAGE_HEIGHT : 0);
            }

            @Override
            public void render(GuiGraphics graphics, int index, int y, int x, int width, int height,
                               int mouseX, int mouseY, boolean hovered, float partialTick) {
                int rowHeight = super.getItemHeight();
                super.render(graphics, index, y, x, width, rowHeight, mouseX, mouseY, hovered, partialTick);
                getConfigError().ifPresent(message -> drawMessage(graphics, x, y + rowHeight, width, message, 0xFF5555));
            }
        };
    }

    static IntegerListEntry integer(Component label, int initial, int defaults, Consumer<Integer> save,
                                    Supplier<Optional<Component>> warning) {
        return new IntegerListEntry(label, initial, Component.translatable("text.cloth-config.reset_value"),
                () -> defaults, save) {
            @Override
            public int getItemHeight() {
                return super.getItemHeight() + (getConfigError().isPresent() || warning.get().isPresent() ? MESSAGE_HEIGHT : 0);
            }

            @Override
            public void render(GuiGraphics graphics, int index, int y, int x, int width, int height,
                               int mouseX, int mouseY, boolean hovered, float partialTick) {
                int rowHeight = super.getItemHeight();
                super.render(graphics, index, y, x, width, rowHeight, mouseX, mouseY, hovered, partialTick);
                Optional<Component> error = getConfigError();
                error.or(warning).ifPresent(message ->
                        drawMessage(graphics, x, y + rowHeight, width, message, error.isPresent() ? 0xFF5555 : 0xFFAA00));
            }
        };
    }

    private static void drawMessage(GuiGraphics graphics, int x, int y, int width, Component message, int color) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, font.plainSubstrByWidth(message.getString(), width), x, y, color);
    }
}
