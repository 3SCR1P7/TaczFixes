package com.ssscript.taczfixes.client.screen;

import com.ssscript.taczfixes.client.util.GunPackAudit;
import com.ssscript.taczfixes.common.data.GunPackInfoScanner;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

final class GunPackAuditScreen extends Screen {
    private static final String KEY = "gui.taczfixes.gun_packs.audit";
    private static final int TOP = 58;
    private static final int LINE_HEIGHT = 12;
    private final Screen parent;
    private final GunPackInfoScanner.PackInfoData selected;
    private final CompletableFuture<GunPackAudit.Report> task;
    private final List<Row> rows = new ArrayList<>();
    private GunPackAudit.Report report;
    private Component failure;
    private Button copy;
    private int scroll;

    GunPackAuditScreen(Screen parent, GunPackInfoScanner.PackInfoData selected,
                       List<GunPackInfoScanner.PackInfoData> active, ResourceProvider resources) {
        super(Component.translatable(KEY));
        this.parent = parent;
        this.selected = selected;
        this.task = CompletableFuture.supplyAsync(() -> {
            try {
                return GunPackAudit.scan(selected, active, resources);
            } catch (IOException error) {
                throw new CompletionException(error);
            }
        }, Util.backgroundExecutor());
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(150, (width - 36) / 2);
        copy = addRenderableWidget(Button.builder(Component.translatable(KEY + ".copy"), button -> copyReport())
                .bounds(width / 2 - buttonWidth - 4, height - 28, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
                .bounds(width / 2 + 4, height - 28, buttonWidth, 20).build());
        updateRows();
    }

    @Override
    public void tick() {
        if (report != null || failure != null || !task.isDone()) return;
        try {
            report = task.join();
        } catch (CompletionException error) {
            Throwable cause = error.getCause();
            failure = Component.translatable(KEY + ".failed",
                    cause == null || cause.getMessage() == null ? selected.path().getFileName() : cause.getMessage());
        }
        updateRows();
    }

    private void updateRows() {
        rows.clear();
        if (report != null) {
            String lastFile = null;
            for (GunPackAudit.Issue issue : report.issues()) {
                if (!issue.file().equals(lastFile)) {
                    if (lastFile != null) rows.add(new Row(FormattedCharSequence.EMPTY, 0xFFFFFF));
                    addRows(Component.literal(issue.file()), 0xFFE5AE);
                    lastFile = issue.file();
                }
                addRows(text(issue), 0xE3E3E3);
            }
        } else if (failure != null) {
            addRows(failure, 0xFF7070);
        }
        scroll = Mth.clamp(scroll, 0, maxScroll());
        copy.active = report != null && !report.issues().isEmpty();
    }

    private void addRows(Component text, int color) {
        for (FormattedCharSequence line : font.split(text, Math.max(1, width - 48))) {
            rows.add(new Row(line, color));
        }
    }

    private static Component text(GunPackAudit.Issue issue) {
        Component message = Component.translatable(KEY + "." + issue.message(), issue.details().toArray());
        return issue.field().isEmpty() ? message : Component.literal(issue.field()).append("  ").append(message);
    }

    private void copyReport() {
        StringBuilder output = new StringBuilder(selected.displayName().getString()).append('\n');
        for (GunPackAudit.Issue issue : report.issues()) {
            output.append(issue.file()).append("  ").append(text(issue).getString()).append('\n');
        }
        minecraft.keyboardHandler.setClipboard(output.toString());
    }

    private int visibleRows() {
        return Math.max(1, (height - 42 - TOP) / LINE_HEIGHT);
    }

    private int maxScroll() {
        return Math.max(0, rows.size() - visibleRows());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (delta == 0.0 || maxScroll() == 0) return false;
        scroll = Mth.clamp(scroll + (delta > 0 ? -3 : 3), 0, maxScroll());
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        graphics.drawCenteredString(font, font.plainSubstrByWidth(selected.displayName().getString(), Math.max(1, width - 18)),
                width / 2, 24, 0xE5E5E5);
        Component summary = report == null
                ? (failure == null ? Component.translatable(KEY + ".running") : Component.empty())
                : Component.translatable(KEY + ".summary", report.checkedFiles(), report.issues().size());
        graphics.drawCenteredString(font, summary, width / 2, 40, 0xBFCBD7);

        int bottom = height - 38;
        if (bottom <= TOP) return;
        graphics.fill(12, TOP - 4, width - 12, bottom, 0xC012161C);
        graphics.enableScissor(16, TOP, width - 16, bottom);
        int end = Math.min(rows.size(), scroll + visibleRows());
        for (int i = scroll; i < end; i++) {
            Row row = rows.get(i);
            graphics.drawString(font, row.text(), 22, TOP + (i - scroll) * LINE_HEIGHT, row.color(), false);
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom - TOP - 2;
            int thumb = Math.max(8, track * visibleRows() / rows.size());
            int y = TOP + (track - thumb) * scroll / maxScroll();
            graphics.fill(width - 19, y, width - 16, y + thumb, 0xFF8195AB);
        }
    }

    private record Row(FormattedCharSequence text, int color) {
    }
}
