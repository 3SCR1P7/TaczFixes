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
    private final Set<EntityType<?>> selected;
    private final List<Entry> entries;
    private RecolorActionButton[] rows;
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

    void build(int left, int top, int width, int height, int footer, Consumer<AbstractWidget> add, Runnable back) {
        var minecraft = Minecraft.getInstance();
        int half = (width - 4) / 2;
        int pagination = top + height - 20;
        rows = new RecolorActionButton[Math.max(1, (height - 66) / 20)];
        int rowHeight = (height - 66) / rows.length;
        page = Math.min(page, Math.max(0, pages() - 1));
        add.accept(new RecolorPanelBackground(left, pagination, width, 18) {
            @Override
            protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                String label = matches.isEmpty() ? "0 / 0" : (page + 1) + " / " + pages();
                graphics.drawCenteredString(minecraft.font, label, left + getWidth() / 2, pagination + 5, RecolorActionButton.TEXT);
                if (matches.isEmpty()) {
                    graphics.drawCenteredString(minecraft.font, Component.translatable(KEY + "empty"),
                            left + getWidth() / 2, (top + 44 + pagination) / 2 - 4, RecolorActionButton.MUTED);
                }
            }
        });
        var hint = Component.translatable(KEY + "search");
        var search = new EditBox(minecraft.font, left + 1, top + 2, width - 2, 16, hint);
        search.setMaxLength(128);
        search.setHint(hint);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            refresh();
        });
        add.accept(search);
        filter = new RecolorActionButton(left, top + 22, half, 18, Component.empty(), button -> {
            onlySelected = !onlySelected;
            page = 0;
            refresh();
        });
        reset = new RecolorActionButton(left + half + 4, top + 22, half, 18,
                Component.translatable(KEY + "reset"), button -> {
                    selected.clear();
                    selected.addAll(GunArchive.DEFAULT_EFFECT_TARGETS);
                    page = 0;
                    refresh();
                });
        add.accept(filter);
        add.accept(reset);
        for (int i = 0; i < rows.length; i++) {
            int row = i;
            rows[i] = new RecolorActionButton(left, top + 43 + rowHeight * i, width, rowHeight - 2, Component.empty(), button -> {
                EntityType<?> type = matches.get(page * rows.length + row).type();
                if (!selected.add(type)) selected.remove(type);
                refresh();
            }).toggle(() -> selected.contains(matches.get(page * rows.length + row).type()));
            add.accept(rows[i]);
        }
        previous = new RecolorActionButton(left, pagination, 34, 18, Component.literal("<"), button -> {
            page--;
            refresh();
        });
        next = new RecolorActionButton(left + width - 34, pagination, 34, 18, Component.literal(">"), button -> {
            page++;
            refresh();
        });
        add.accept(previous);
        add.accept(next);
        add.accept(new RecolorActionButton(left, footer, 75, 19,
                Component.translatable("gui.taczfixes.kill_effect.back"), b -> back.run()));
        refresh();
    }

    private int pages() {
        return (matches.size() + rows.length - 1) / rows.length;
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
            int index = page * rows.length + i;
            row.visible = row.active = index < matches.size();
            if (!row.visible) continue;
            Entry entry = matches.get(index);
            row.setMessage(Component.literal(entry.name()));
            row.setTooltip(Tooltip.create(Component.literal(entry.name() + "\n")
                    .append(Component.literal(entry.id()).withStyle(ChatFormatting.GRAY))));
        }
    }
}
