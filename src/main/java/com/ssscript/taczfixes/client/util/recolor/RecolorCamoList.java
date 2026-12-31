package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.client.util.GunRecolorGuiState;
import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunColorStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Keep the shader registry order intact and reuse one button per visible row. */
public final class RecolorCamoList {
    private final List<DynamicCamo.Entry> entries = DynamicCamo.entries().stream()
            .sorted(Comparator.comparing(DynamicCamo.Entry::rarity)).toList();
    private final RecolorCamoButton[] rows;
    private final Runnable send;
    private final int left, top, width, height, maxScroll;
    private int first;

    public RecolorCamoList(int left, int top, int width, int height, Consumer<AbstractWidget> add, Runnable send) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        this.send = send;
        int count = entries.size() + 1;
        int visible = Math.max(1, height / 20);
        rows = new RecolorCamoButton[Math.min(visible, count)];
        maxScroll = count - rows.length;
        var current = DynamicCamo.byId(GunColorStorage.getCamo(GunRecolorGuiState.target()));
        first = current == null ? 0 : Mth.clamp(entries.indexOf(current) + 1 - rows.length / 2, 0, maxScroll);
        for (int i = 0; i < rows.length; i++) {
            int row = i;
            int y = top + height * i / visible;
            int bottom = top + height * (i + 1) / visible;
            rows[i] = new RecolorCamoButton(left, y, width - (maxScroll > 0 ? 10 : 0), bottom - y - 2,
                    false, button -> choose(first + row));
            add.accept(rows[i]);
        }
        if (maxScroll > 0) add.accept(new Scrollbar());
        refresh();
    }

    public boolean scroll(double x, double y, double delta) {
        if (x < left || x >= left + width || y < top || y >= top + height || delta == 0) return false;
        moveTo(first - (int) Math.copySign(Math.max(1, Math.round(Math.abs(delta))), delta));
        return true;
    }

    private void moveTo(int row) {
        int next = Mth.clamp(row, 0, maxScroll);
        if (next == first) return;
        first = next;
        refresh();
    }

    private String id(int index) {
        return index == 0 ? "" : entries.get(index - 1).id().toString();
    }

    private void refresh() {
        var stack = GunRecolorGuiState.target();
        var player = Minecraft.getInstance().player;
        String selected = GunColorStorage.getCamo(stack);
        for (int i = 0; i < rows.length; i++) {
            int index = first + i;
            String id = id(index);
            Component requirement = GunArchive.canSelectCamo(stack, id, player) ? null : lockedReason(id);
            rows[i].display(index == 0 ? null : entries.get(index - 1), selected.equals(id), requirement);
        }
    }

    private static Component lockedReason(String id) {
        if (GunArchive.isCreativeFinish(id)) return Component.translatable("gui.taczfixes.recolor.blueprint_required");
        var challenge = GunArchive.camoRequirement(id);
        return challenge == null ? Component.literal(id)
                : Component.translatable("gui.taczfixes.kill_effect.requires", challenge.title())
                        .append("\n").append(challenge.description());
    }

    private void choose(int index) {
        var stack = GunRecolorGuiState.target();
        var player = Minecraft.getInstance().player;
        String id = id(index);
        if (player == null || id.equals(GunColorStorage.getCamo(stack)) || !GunArchive.canSelectCamo(stack, id, player)) return;
        GunColorStorage.setCamo(stack, id, player);
        refresh();
        send.run();
    }

    private final class Scrollbar extends RecolorActionButton {
        private final int thumb;
        private double grab;

        Scrollbar() {
            super(left + RecolorCamoList.this.width - 8, top, 8, RecolorCamoList.this.height,
                    Component.translatable("gui.taczfixes.recolor.camo_list"), button -> {});
            thumb = Math.max(12, getHeight() * rows.length / (entries.size() + 1));
        }

        private int thumbTop() {
            return getY() + (getHeight() - thumb) * first / maxScroll;
        }

        @Override
        public void onClick(double x, double y) {
            double offset = y - thumbTop();
            grab = offset >= 0 && offset < thumb ? offset : thumb / 2.0;
            onDrag(x, y, 0, 0);
        }

        @Override
        protected void onDrag(double x, double y, double dx, double dy) {
            double fraction = (y - getY() - grab) / Math.max(1, getHeight() - thumb);
            moveTo((int) Math.round(fraction * maxScroll));
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
            graphics.fill(getX() + 2, getY(), getX() + 6, getY() + getHeight(), BASE);
            graphics.fill(getX() + 1, thumbTop(), getX() + 7, thumbTop() + thumb, isHoveredOrFocused() ? ACCENT : MUTED);
        }
    }
}
