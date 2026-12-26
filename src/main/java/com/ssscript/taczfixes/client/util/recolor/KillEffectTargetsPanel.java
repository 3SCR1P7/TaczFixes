package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.common.util.GunArchive;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/** Registry-backed picker inside the refit screen. Never instantiate entities for the list. */
final class KillEffectTargetsPanel {
    private static final String KEY = "gui.taczfixes.kill_effect.targets.";
    private static final int ROWS = 7;
    private static final int HEIGHT = 92 + ROWS * 20;
    private final Set<EntityType<?>> selected;
    private final List<Entry> entries;
    private final RecolorActionButton[] rows = new RecolorActionButton[ROWS];
    private List<Entry> matches = List.of();
    private String query = "";
    private boolean onlySelected;
    private int page;
    private RecolorActionButton filter;
    private RecolorActionButton reset;
    private RecolorActionButton previous;
    private RecolorActionButton next;

    private record Entry(EntityType<?> type, String id, String name) {
        Entry(EntityType<?> type) {
            this(type, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(), type.getDescription().getString());
        }
    }

    KillEffectTargetsPanel(Set<EntityType<?>> targets) {
        selected = new HashSet<>(targets);
        entries = BuiltInRegistries.ENTITY_TYPE.stream().filter(DefaultAttributes::hasSupplier)
                .map(Entry::new)
                .sorted(Comparator.comparing((Entry entry) -> !targets.contains(entry.type()))
                        .thenComparing(Entry::name).thenComparing(Entry::id))
                .toList();
    }

    Set<EntityType<?>> targets() {
        return Set.copyOf(selected);
    }

    void build(int x, int y, int width, Consumer<AbstractWidget> add, Runnable back, Runnable done) {
        var minecraft = Minecraft.getInstance();
        int top = Math.min(y, minecraft.getWindow().getGuiScaledHeight() - HEIGHT - 2);
        int left = x + 4;
        int half = (width - 12) / 2;
        int footer = top + HEIGHT - 43;
        add.accept(new RecolorPanelBackground(x, top, width, HEIGHT) {
            @Override
            protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                super.renderWidget(graphics, mouseX, mouseY, tick);
                String label = matches.isEmpty() ? "0 / 0" : (page + 1) + " / " + pages();
                graphics.drawCenteredString(minecraft.font, label, x + width / 2, footer + 5, 0xFFCAD5DD);
                if (matches.isEmpty()) {
                    graphics.drawCenteredString(minecraft.font, Component.translatable(KEY + "empty"),
                            x + width / 2, top + HEIGHT / 2 - 4, 0xFF969EAA);
                }
            }
        });
        var hint = Component.translatable(KEY + "search");
        var search = new EditBox(minecraft.font, left + 1, top + 5, width - 10, 16, hint);
        search.setMaxLength(128);
        search.setHint(hint);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            refresh();
        });
        add.accept(search);
        filter = new RecolorActionButton(left, top + 25, half, 18, Component.empty(), button -> {
            onlySelected = !onlySelected;
            page = 0;
            refresh();
        });
        reset = new RecolorActionButton(left + half + 4, top + 25, half, 18,
                Component.translatable(KEY + "reset"), button -> {
                    selected.clear();
                    selected.addAll(GunArchive.DEFAULT_EFFECT_TARGETS);
                    page = 0;
                    refresh();
                });
        add.accept(filter);
        add.accept(reset);
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            rows[i] = new RecolorActionButton(left, top + 46 + 20 * i, width - 8, 18, Component.empty(), button -> {
                EntityType<?> type = matches.get(page * ROWS + row).type();
                if (!selected.add(type)) selected.remove(type);
                refresh();
            });
            add.accept(rows[i]);
        }
        previous = new RecolorActionButton(left, footer, 44, 18, Component.literal("<"), button -> {
            page--;
            refresh();
        });
        next = new RecolorActionButton(x + width - 48, footer, 44, 18, Component.literal(">"), button -> {
            page++;
            refresh();
        });
        add.accept(previous);
        add.accept(next);
        add.accept(new RecolorActionButton(left, footer + 21, half, 18,
                Component.translatable("gui.taczfixes.recolor.effects.back"), button -> back.run()));
        add.accept(new RecolorActionButton(left + half + 4, footer + 21, half, 18,
                Component.translatable("gui.taczfixes.recolor.done"), button -> done.run()));
        refresh();
    }

    private int pages() {
        return (matches.size() + ROWS - 1) / ROWS;
    }

    private void refresh() {
        String term = query.strip().toLowerCase(Locale.ROOT);
        matches = entries.stream().filter(entry -> !onlySelected || selected.contains(entry.type()))
                .filter(entry -> entry.id().contains(term) || entry.name().toLowerCase(Locale.ROOT).contains(term))
                .toList();
        page = Math.max(0, Math.min(page, pages() - 1));
        previous.active = page > 0;
        next.active = page + 1 < pages();
        reset.active = !selected.equals(GunArchive.DEFAULT_EFFECT_TARGETS);
        filter.setMessage(Component.translatable(KEY + (onlySelected ? "all" : "selected"), selected.size()));
        for (int i = 0; i < rows.length; i++) {
            var row = rows[i];
            int index = page * ROWS + i;
            row.visible = row.active = index < matches.size();
            if (!row.visible) continue;
            Entry entry = matches.get(index);
            boolean checked = selected.contains(entry.type());
            String label = Minecraft.getInstance().font.plainSubstrByWidth(entry.name(), row.getWidth() - 28);
            row.setMessage(Component.literal((checked ? "[+] " : "[ ] ") + label)
                    .withStyle(checked ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            row.setTooltip(Tooltip.create(Component.literal(entry.name() + "\n")
                    .append(Component.literal(entry.id()).withStyle(ChatFormatting.GRAY))));
        }
    }
}
