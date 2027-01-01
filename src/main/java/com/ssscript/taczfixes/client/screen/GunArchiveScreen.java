package com.ssscript.taczfixes.client.screen;

import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunLevelFormula;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class GunArchiveScreen extends Screen {
    private static final String KEY = "gui.taczfixes.archive.";
    private static final int GOLD = 0xFFFFCD76;
    private static final int MUTED = 0xFFBCCAD4;
    private final Screen parent;
    private final ItemStack gun;
    private final int level;
    private final CompoundTag data;
    private final String[] values;
    private static final String[] STATS = {
            "shots", "hits", "accuracy", "kills", "headshots", "wall_kills", "ricochets", "longest_kill",
            "maker", "made_day", "transfers", "player_kills", "dragons", "withers", "wardens", "elder_guardians"
    };
    private int left;
    private int top;
    private int panelWidth;
    private static final GunArchive.Challenge[] ALL = GunArchive.Challenge.values();
    private static final int ROW_HEIGHT = 33;
    private static final int LIST_HEIGHT = 4 * ROW_HEIGHT;
    private static final int CONTENT_HEIGHT = ALL.length * ROW_HEIGHT;
    private static final int SCROLL_LIMIT = CONTENT_HEIGHT - LIST_HEIGHT;
    private static final int THUMB_HEIGHT = Math.max(14, LIST_HEIGHT * LIST_HEIGHT / CONTENT_HEIGHT);
    private double scroll;
    private double grabOffset;
    private boolean dragging;
    private boolean challenges;
    private Button historyTab;
    private Button challengeTab;

    public GunArchiveScreen(Screen parent, ItemStack gun, IGun item) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
        this.gun = gun.copy();
        level = GunLevelFormula.levelForXp(item.getExp(gun));
        data = GunArchive.get(this.gun);
        long shots = data.getLong(GunArchive.SHOTS);
        long hits = data.getLong(GunArchive.HITS);
        String unknown = Component.translatable(KEY + "unknown").getString();
        values = new String[]{
                Long.toString(shots), Long.toString(hits),
                shots == 0 ? "—" : String.format(Locale.ROOT, "%.1f%%", 100.0 * hits / shots),
                count(GunArchive.KILLS), count(GunArchive.HEADSHOTS), count(GunArchive.PENETRATIONS),
                count(GunArchive.RICOCHETS), String.format(Locale.ROOT, "%.1f m", data.getDouble(GunArchive.DISTANCE)),
                data.contains(GunArchive.MAKER) ? data.getString(GunArchive.MAKER) : unknown,
                data.contains(GunArchive.MADE_DAY)
                        ? Component.translatable(KEY + "day_number", count(GunArchive.MADE_DAY)).getString() : unknown,
                count(GunArchive.TRANSFERS),
                count(GunArchive.PLAYER_KILLS), count(GunArchive.DRAGONS), count(GunArchive.WITHERS), count(GunArchive.WARDENS),
                count(GunArchive.ELDER_GUARDIANS)
        };
    }

    private String count(String stat) {
        return Long.toString(data.getLong(stat));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(404, width - 12);
        left = (width - panelWidth) / 2;
        top = (height - 218) / 2;
        int tabWidth = (panelWidth - 28) / 2;
        historyTab = addRenderableWidget(Button.builder(Component.translatable(KEY + "history"), b -> select(false))
                .bounds(left + 12, top + 32, tabWidth, 18).build());
        challengeTab = Config.GUN_CHALLENGES_ENABLED.get()
                ? addRenderableWidget(Button.builder(Component.translatable(KEY + "challenges"), b -> select(true))
                        .bounds(left + 16 + tabWidth, top + 32, tabWidth, 18).build())
                : null;
        select(challenges);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                .bounds(width / 2 - 50, top + 191, 100, 20).build());
    }

    private void select(boolean showChallenges) {
        challenges = showChallenges && challengeTab != null;
        historyTab.active = challenges;
        if (challengeTab != null) challengeTab.active = !challenges;
        dragging = false;
    }

    private int thumbTop() {
        return top + 55 + (int) Math.round(scroll * (LIST_HEIGHT - THUMB_HEIGHT) / SCROLL_LIMIT);
    }

    private void dragThumb(double mouseY) {
        double fraction = (mouseY - top - 55 - grabOffset) / (LIST_HEIGHT - THUMB_HEIGHT);
        scroll = Mth.clamp(fraction, 0.0, 1.0) * SCROLL_LIMIT;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double delta) {
        if (!challenges || mouseX < left || mouseX >= left + panelWidth || mouseY < top || mouseY >= top + 218) {
            return super.mouseScrolled(mouseX, mouseY, horizontal, delta);
        }
        scroll = Mth.clamp(scroll - delta * ROW_HEIGHT, 0.0, SCROLL_LIMIT);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int right = left + panelWidth;
        if (challenges && button == 0 && mouseX >= right - 19 && mouseX < right - 7
                && mouseY >= top + 55 && mouseY < top + 55 + LIST_HEIGHT) {
            double offset = mouseY - thumbTop();
            grabOffset = offset >= 0 && offset < THUMB_HEIGHT ? offset : THUMB_HEIGHT / 2.0;
            dragging = true;
            dragThumb(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!dragging || button != 0) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        dragThumb(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!dragging || button != 0) return super.mouseReleased(mouseX, mouseY, button);
        dragging = false;
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        graphics.fill(left, top, left + panelWidth, top + 218, 0xEA111820);
        graphics.fill(left, top, left + panelWidth, top + 2, GOLD);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.renderItem(gun, left + 11, top + 9);
        String name = font.plainSubstrByWidth(gun.getHoverName().getString(), panelWidth - 108);
        graphics.drawString(font, name, left + 34, top + 13, 0xFFFFFFFF);
        right(graphics, "Lv. " + level, left + panelWidth - 12, top + 13, GOLD);
        if (challenges) drawChallenges(graphics, mouseX, mouseY);
        else drawHistory(graphics, mouseX, mouseY);
    }

    private void drawHistory(GuiGraphics graphics, int mouseX, int mouseY) {
        int column = panelWidth / 2;
        graphics.fill(left + column, top + 58, left + column + 1, top + 181, 0x40546879);
        for (int i = 0; i < STATS.length; i++) {
            int x = left + (i / 8) * column;
            int y = top + 59 + (i % 8) * 16;
            Component label = Component.translatable(KEY + STATS[i]);
            int available = column - 29 - font.width(label);
            String value = font.plainSubstrByWidth(values[i], Math.max(1, available));
            graphics.drawString(font, label, x + 12, y, MUTED);
            right(graphics, value, x + column - 12, y, 0xFFFFFFFF);
            if (!value.equals(values[i]) && mouseX >= x && mouseX < x + column && mouseY >= y && mouseY < y + 12) {
                graphics.renderTooltip(font, Component.literal(values[i]), mouseX, mouseY);
            }
        }
    }

    private void drawChallenges(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + 13;
        int listTop = top + 55;
        int trackX = left + panelWidth - 16;
        int barWidth = trackX - 7 - x;
        int offset = (int) Math.round(scroll);
        Component tooltip = null;
        graphics.enableScissor(x, listTop, trackX - 4, listTop + LIST_HEIGHT);
        for (int i = offset / ROW_HEIGHT; i < ALL.length; i++) {
            int y = listTop + i * ROW_HEIGHT - offset;
            if (y >= listTop + LIST_HEIGHT) break;
            GunArchive.Challenge challenge = ALL[i];
            int progress = challenge.progress(data, level);
            boolean done = progress == challenge.goal;
            int color = done ? 0xFF8CE0A4 : GOLD;
            String status = done ? Component.translatable(KEY + "done").getString() : progress + " / " + challenge.goal;
            Component title = challenge.title();
            graphics.drawString(font, title, x, y + 3, color);
            right(graphics, status, x + barWidth, y + 3, color);
            int rewardX = x + font.width(title) + 10;
            Component reward = Component.translatable(KEY + "reward", challenge.reward());
            int available = Math.max(0, x + barWidth - font.width(status) - rewardX - 6);
            graphics.drawString(font, font.plainSubstrByWidth(reward.getString(), available), rewardX, y + 3, MUTED);
            Component objective = challenge.objective(data);
            graphics.drawString(font, font.plainSubstrByWidth(objective.getString(), barWidth), x, y + 14, MUTED);
            if (mouseX >= x && mouseX < x + barWidth && mouseY >= listTop && mouseY < listTop + LIST_HEIGHT
                    && mouseY >= y && mouseY < y + ROW_HEIGHT) {
                if (mouseY < y + 14 && font.width(reward) > available) tooltip = reward;
                if (mouseY >= y + 14 && font.width(objective) > barWidth) tooltip = objective;
            }
            graphics.fill(x, y + 26, x + barWidth, y + 28, 0xFF33414D);
            graphics.fill(x, y + 26, x + barWidth * progress / challenge.goal, y + 28, color);
        }
        graphics.disableScissor();
        int thumb = thumbTop();
        boolean hover = mouseX >= trackX - 3 && mouseX < trackX + 9 && mouseY >= thumb && mouseY < thumb + THUMB_HEIGHT;
        graphics.fill(trackX, listTop, trackX + 6, listTop + LIST_HEIGHT, 0xFF273441);
        graphics.fill(trackX, thumb, trackX + 6, thumb + THUMB_HEIGHT, dragging || hover ? GOLD : MUTED);
        if (tooltip != null) graphics.renderTooltip(font, tooltip, mouseX, mouseY);
    }

    private void right(GuiGraphics graphics, String value, int x, int y, int color) {
        graphics.drawString(font, value, x - font.width(value), y, color);
    }
}
