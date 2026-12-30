package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.client.util.recolor.RecolorActionButton;
import com.ssscript.taczfixes.client.util.recolor.RecolorCamoButton;
import com.ssscript.taczfixes.client.util.recolor.RecolorCamoList;
import com.ssscript.taczfixes.client.util.recolor.RecolorClusterButton;
import com.ssscript.taczfixes.client.util.recolor.RecolorEffectsPanel;
import com.ssscript.taczfixes.client.util.recolor.KillEffectPanel;
import com.ssscript.taczfixes.client.util.recolor.StickerPanel;
import com.ssscript.taczfixes.client.render.StickerPicker;
import com.ssscript.taczfixes.common.util.GunStickers;
import com.ssscript.taczfixes.client.util.recolor.RecolorPanelBackground;
import com.ssscript.taczfixes.client.util.recolor.RecolorHsv;
import com.ssscript.taczfixes.client.util.recolor.RecolorSlider;
import com.ssscript.taczfixes.client.util.refit.CustomSlotGuiState;
import com.ssscript.taczfixes.client.util.refit.RefitViewMode;
import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import com.ssscript.taczfixes.common.network.ClientMessageGunColor;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.GunColorStorage;
import com.ssscript.taczfixes.common.util.GunCosmetics;
import com.ssscript.taczfixes.common.compat.LrWeapons;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.animation.screen.RefitTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * 改装界面"调色"面板状态: 打开后隐藏其它控件, 左侧显示颜色分组与 HSV 滑块。
 * 若打开时选中了装有物理配件的槽位, 则调色对象为该配件, 否则为枪械本体。
 */
public final class GunRecolorGuiState {
    private static final int X = 6;
    private static final int W = 164;
    private enum Page { COLOR, OUTLINE, PARTICLES, KILL, STICKER, CAMO }

    private static boolean open;
    private static Page page = Page.COLOR;
    private static KillEffectPanel killEffectPage;
    private static StickerPanel stickerPage;
    private static GunCosmetics changedCosmetics;
    private static int selected = -1;
    private static String targetSlot;
    private static ItemStack targetItem = ItemStack.EMPTY;
    private static final List<AbstractWidget> PANEL = new ArrayList<>();
    private static final List<RecolorClusterButton> CLUSTER_ROWS = new ArrayList<>();
    private static RecolorHsv editor;
    private static RecolorActionButton resetGroup;
    private static List<GunRecolorManager.Cluster> clusters = List.of();
    private static int[] targets = new int[0];
    private static Component selectionLabel = Component.empty();
    private static String selectedHex;
    private static int swatchRowHeight;
    private static RecolorCamoList camoList;

    private GunRecolorGuiState() {
    }

    public static boolean isOpen() {
        return open;
    }

    public static StickerPanel stickerPanel() {
        return open && page == Page.STICKER ? stickerPage : null;
    }

    public static GunStickers stickerPreview(ItemStack stack) {
        return stickerPage == null ? null : stickerPage.preview(stack);
    }

    public static int selected() {
        return selected;
    }

    public static ItemStack gun() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.getMainHandItem();
    }

    /** 当前调色对象: 选中槽位的物理配件, 否则枪械本体。 */
    public static ItemStack target() {
        return targetItem.isEmpty() ? gun() : targetItem;
    }

    /** 若此刻打开调色面板, 调色对象会是谁: 自定义槽物理配件 > 标准槽配件 > 枪械本体。 */
    public static ItemStack resolveTarget(ItemStack gun) {
        if (gun == null || gun.isEmpty()) {
            return ItemStack.EMPTY;
        }
        String slotId = CustomSlotGuiState.get();
        if (slotId != null) {
            ItemStack physical = CustomSlotStorage.getPhysical(gun, slotId);
            return physical.isEmpty() ? gun : physical;
        }
        AttachmentType type = RefitTransform.getCurrentTransformType();
        if (type != null && type != AttachmentType.NONE) {
            IGun igun = IGun.getIGunOrNull(gun);
            if (igun != null) {
                ItemStack attachment = igun.getAttachment(gun, type);
                if (!attachment.isEmpty()) {
                    return attachment;
                }
            }
        }
        return gun;
    }

    public static void open() {
        stickerPage = null;
        open = true;
        camoList = null;
        killEffectPage = null;
        page = Page.COLOR;
        changedCosmetics = null;
        selected = -1;
        PANEL.clear();
        targetSlot = null;
        targetItem = ItemStack.EMPTY;
        ItemStack gun = gun();
        if (LrWeapons.supports(gun)) {
            GunRecolorManager.applyClusterCountFor(gun);
            return;
        }
        if (gun.isEmpty()) {
            return;
        }
        String slotId = CustomSlotGuiState.get();
        if (slotId != null) {
            // 自定义槽位: 只对物理安装的配件生效(虚拟原厂件无独立物品可持久化)
            ItemStack physical = CustomSlotStorage.getPhysical(gun, slotId);
            if (!physical.isEmpty()) {
                targetSlot = slotId;
                targetItem = physical;
            }
            GunRecolorManager.applyClusterCountFor(target());
            return;
        }
        // 标准配件槽: 当前 refit 视图类型上装有配件时, 调色对象为该配件
        AttachmentType type = RefitTransform.getCurrentTransformType();
        if (type != null && type != AttachmentType.NONE) {
            IGun igun = IGun.getIGunOrNull(gun);
            if (igun != null) {
                ItemStack attachment = igun.getAttachment(gun, type);
                if (!attachment.isEmpty()) {
                    targetSlot = "t:" + type.name().toLowerCase(Locale.US);
                    targetItem = attachment;
                }
            }
        }
        GunRecolorManager.applyClusterCountFor(target());
    }

    /** 退出改装界面时调用: 关闭状态并同步到服务端。 */
    public static void closeAndSend() {
        if (!open) {
            return;
        }
        if (killEffectPage != null) killEffectPage.commit();
        if (stickerPage != null) stickerPage.commit();
        send();
        close();
    }

    /** 直接关闭并重置状态(不发送)。用于安装涂装模块后强制让位。 */
    public static void close() {
        stickerPage = null;
        StickerPicker.finish();
        open = false;
        killEffectPage = null;
        page = Page.COLOR;
        changedCosmetics = null;
        selected = -1;
        targetSlot = null;
        targetItem = ItemStack.EMPTY;
        PANEL.clear();
        CLUSTER_ROWS.clear();
        editor = null;
        clusters = List.of();
        targets = new int[0];
        resetGroup = null;
        camoList = null;
    }

    public static boolean scrollCamos(double x, double y, double delta) {
        return camoList != null && camoList.scroll(x, y, delta);
    }

    private static void done(Runnable rebuild) {
        closeAndSend();
        rebuild.run();
    }

    private static void send() {
        ItemStack target = target();
        if (target.isEmpty()) {
            return;
        }
        // 空数组也要发送: 否则"全部重置"不会被服务端记录, 之后服务端同步物品时会把旧调色板覆盖回来。
        NetworkHandler.CHANNEL.sendToServer(new ClientMessageGunColor(
                targetSlot == null ? "" : targetSlot, GunRecolorManager.rawTargets(target),
                GunColorStorage.getCamo(target), changedCosmetics));
        changedCosmetics = null;
    }

    /** 把配件调色板写回枪械的自定义槽 NBT(客户端预览用), 服务端由消息写回。 */
    private static void writeBack() {
        if (targetSlot == null || targetItem.isEmpty()) {
            return;
        }
        ItemStack gun = gun();
        if (gun.isEmpty()) {
            return;
        }
        if (targetSlot.startsWith("t:")) {
            // 标准配件槽: 直接写枪械的配件 NBT(绕过 allowAttachment 校验, 保证实时预览)
            String typeName = targetSlot.substring(2).toUpperCase(Locale.US);
            CompoundTag tag = gun.getOrCreateTag();
            CompoundTag attachmentTag = new CompoundTag();
            targetItem.save(attachmentTag);
            tag.put(com.tacz.guns.api.item.nbt.GunItemDataAccessor.GUN_ATTACHMENT_BASE + typeName, attachmentTag);
            return;
        }
        CompoundTag tag = gun.getOrCreateTag();
        CompoundTag slots = tag.contains(CustomSlotStorage.TAG_KEY, 10)
                ? tag.getCompound(CustomSlotStorage.TAG_KEY) : new CompoundTag();
        slots.put(targetSlot, targetItem.save(new CompoundTag()));
        tag.put(CustomSlotStorage.TAG_KEY, slots);
    }

    // ---------------- 面板构建 ----------------

    public static void buildPanel(Screen screen, Consumer<AbstractWidget> adder, Runnable rebuild) {
        PANEL.clear();
        CLUSTER_ROWS.clear();
        camoList = null;
        Consumer<AbstractWidget> add = widget -> {
            PANEL.add(widget);
            adder.accept(widget);
        };
        boolean weapon = targetSlot == null && IGun.getIGunOrNull(target()) != null;
        boolean effects = weapon || (targetSlot == null && LrWeapons.supports(target()));
        if (!effects || (!weapon && (page == Page.KILL || page == Page.STICKER))) page = Page.COLOR;
        int height = Math.min(300, screen.height - 8);
        int y = Math.min(11, (screen.height - height) / 2);
        int left = X + 8, width = W - 16;
        int top = y + 27, contentHeight = height - 60;
        int footer = y + height - 25;
        add.accept(new RecolorPanelBackground(X, y, W, height));
        int count = weapon ? 5 : effects ? 3 : 1;
        for (int i = 0; i < count; i++) {
            Page tab = Page.values()[i];
            int start = i * W / count;
            add.accept(tabButton(X + start, y, (i + 1) * W / count - start, tab, rebuild));
        }
        if (page == Page.CAMO) {
            camoList = new RecolorCamoList(left, top, width, contentHeight, add, GunRecolorGuiState::send);
            add.accept(new RecolorActionButton(left, footer, width - 48, 19,
                    Component.translatable("gui.taczfixes.recolor.effects.back"), button -> {
                        page = Page.COLOR;
                        rebuild.run();
                    }));
        } else if (page == Page.COLOR) {
            buildColors(left, top, width, contentHeight, footer, add, rebuild);
        } else if (page == Page.STICKER) {
            if (stickerPage == null) stickerPage = new StickerPanel(gun());
            stickerPage.build(left, top, width, contentHeight, footer, add, rebuild);
        } else if (page == Page.KILL) {
            if (killEffectPage == null) killEffectPage = new KillEffectPanel(gun());
            killEffectPage.build(left, top, width, contentHeight, footer, add, rebuild);
        } else {
            add.accept(new RecolorPanelBackground(left, footer, width - 48, 19) {
                private final Component shared = Component.translatable("gui.taczfixes.recolor.shared");

                @Override
                protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                    graphics.drawString(Minecraft.getInstance().font, RecolorActionButton.fit(shared, getWidth()),
                            left, footer + 5, RecolorActionButton.MUTED, false);
                }
            });
            new RecolorEffectsPanel(GunCosmetics.get(target()), settings -> {
                ItemStack gun = gun();
                if (IGun.getIGunOrNull(gun) == null && !LrWeapons.supports(gun)) return;
                settings.save(gun);
                changedCosmetics = settings;
            }, GunRecolorGuiState::send).build(left, top, width, contentHeight, page == Page.PARTICLES, add);
        }
        add.accept(new RecolorActionButton(left + width - 44, footer, 44, 19,
                Component.translatable("gui.taczfixes.recolor.done"), button -> done(rebuild)).primary());
    }

    private static RecolorActionButton tabButton(int x, int y, int width, Page tab, Runnable rebuild) {
        Component name = Component.translatable("gui.taczfixes.recolor.tab." + tab.name().toLowerCase(Locale.ROOT));
        return new RecolorActionButton(x, y, width, 22, name, button -> {
            if (page == tab) return;
            if (stickerPage != null) stickerPage.commit();
            StickerPicker.finish();
            if (killEffectPage != null) killEffectPage.commit();
            killEffectPage = null;
            send();
            page = tab;
            rebuild.run();
        }) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                boolean current = page == tab || (page == Page.CAMO && tab == Page.COLOR);
                var font = Minecraft.getInstance().font;
                int background = current ? BASE : isHoveredOrFocused() ? HOVER : 0xFF101214;
                graphics.fill(x, y, x + getWidth(), y + 22, background);
                if (current) graphics.fill(x, y + 20, x + getWidth(), y + 22, ACCENT);
                String text = fit(getMessage(), getWidth() - 2);
                graphics.drawString(font, text, x + (getWidth() - font.width(text)) / 2, y + 6,
                        current ? ACCENT : MUTED, false);
            }
        };
    }

    private static void buildColors(int x, int y, int w, int height, int footer, Consumer<AbstractWidget> add,
                                    Runnable rebuild) {
        boolean camo = !DynamicCamo.entries().isEmpty() && targetSlot == null;
        int row = height / 8;
        int range = GunRecolorManager.MAX_CLUSTERS - GunRecolorManager.MIN_CLUSTERS;
        RecolorSlider count = new RecolorSlider(x, y, w, row,
                (GunRecolorManager.clusterCount() - GunRecolorManager.MIN_CLUSTERS) / (double) range,
                Component.translatable("gui.taczfixes.recolor.cluster_count"), v -> Integer.toString(clusterCountOf(v)), v -> {
                    int requested = clusterCountOf(v);
                    if (requested == GunRecolorManager.clusterCount()) return;
                    GunRecolorManager.setClusterCount(target(), requested);
                    writeBack();
                    refreshColors();
                }, GunRecolorGuiState::send);
        add.accept(count);
        int gridY = y + row + 3;
        swatchRowHeight = row;
        for (int i = 0; i < GunRecolorManager.MAX_CLUSTERS; i++) {
            int index = i;
            var button = new RecolorClusterButton(x, gridY, 18, row - 2,
                    Component.translatable("gui.taczfixes.recolor.swatch", i + 1), b -> select(index));
            CLUSTER_ROWS.add(button);
            add.accept(button);
        }
        int labelY = y + 3 * row + (row - 8) / 2;
        add.accept(new RecolorPanelBackground(x, labelY, w, 9) {
            @Override
            protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                var font = Minecraft.getInstance().font;
                graphics.drawString(font, selectionLabel, x, labelY, RecolorActionButton.MUTED, false);
                if (selected < 0) return;
                graphics.drawString(font, selectedHex, x + w - font.width(selectedHex), labelY, RecolorActionButton.TEXT, false);
            }
        });
        int hsvY = y + 4 * row;
        int hsvHeight = height - 4 * row - (camo ? 24 : 2);
        editor = new RecolorHsv(x, hsvY, w, hsvHeight, add, rgb -> {
            if (selected < 0) return;
            GunRecolorManager.setTarget(target(), selected, rgb);
            targets[selected] = rgb;
            selectedHex = String.format(Locale.ROOT, "#%06X", rgb);
            CLUSTER_ROWS.get(selected).display(rgb, clusters.get(selected).rgb(), true);
            writeBack();
        }, GunRecolorGuiState::send);
        if (camo) {
            var button = new RecolorCamoButton(x, y + height - 20, w, 18, true, b -> {
                page = Page.CAMO;
                rebuild.run();
            });
            button.display(DynamicCamo.byId(GunColorStorage.getCamo(target())), false, null);
            add.accept(button);
        }
        resetGroup = new RecolorActionButton(x, footer, 40, 19,
                Component.translatable("gui.taczfixes.recolor.reset_group"), button -> resetSelected());
        add.accept(resetGroup);
        add.accept(new RecolorActionButton(x + 43, footer, w - 90, 19,
                Component.translatable("gui.taczfixes.recolor.reset_all"), button -> resetAll()));
        refreshColors();
    }

    private static void refreshColors() {
        clusters = GunRecolorManager.clustersOf(target());
        targets = GunRecolorManager.targetsOf(target());
        int count = Math.min(clusters.size(), CLUSTER_ROWS.size());
        int columns = count <= 6 ? count : (count + 1) / 2;
        int width = W - 16;
        for (int i = 0; i < CLUSTER_ROWS.size(); i++) {
            var button = CLUSTER_ROWS.get(i);
            button.visible = button.active = i < count;
            if (!button.visible) continue;
            int col = i % columns;
            int row = i / columns;
            int cells = row == 0 ? columns : count - columns;
            int left = col * (width + 2) / cells;
            button.setX(X + 8 + left);
            button.setY(CLUSTER_ROWS.get(0).getY() + row * swatchRowHeight);
            button.setHeight((count <= 6 ? 2 : 1) * swatchRowHeight - 2);
            button.setWidth((col + 1) * (width + 2) / cells - left - 2);
        }
        if (selected >= count || selected < 0) selected = count == 0 ? -1 : 0;
        select(selected);
    }

    private static int clusterCountOf(double value) {
        double clamped = Math.max(0.0D, Math.min(1.0D, value));
        int range = GunRecolorManager.MAX_CLUSTERS - GunRecolorManager.MIN_CLUSTERS;
        return GunRecolorManager.MIN_CLUSTERS + (int) Math.round(clamped * range);
    }

    /** 打开调色面板时移除其它所有界面控件, 只保留面板控件。 */
    public static void sweep(Screen screen) {
        if (stickerPanel() != null) {
            stickerPage.finishPick();
            if (!RefitViewMode.isDragging() && !RefitViewMode.isPanning()) {
                Minecraft mc = Minecraft.getInstance();
                var window = mc.getWindow();
                double x = mc.mouseHandler.xpos() * screen.width / window.getScreenWidth();
                double y = mc.mouseHandler.ypos() * screen.height / window.getScreenHeight();
                boolean overPanel = PANEL.stream().anyMatch(widget -> widget.isMouseOver(x, y));
                if (overPanel || x < 0 || y < 0 || x >= screen.width || y >= screen.height) stickerPage.cancelHover();
                else stickerPage.hover(x, y);
            }
        }
        List<? extends GuiEventListener> children = screen.children();
        for (Renderable renderable : new ArrayList<>(screen.renderables)) {
            if (renderable instanceof AbstractWidget widget && !PANEL.contains(widget)) {
                widget.visible = false;
                widget.active = false;
                screen.renderables.remove(renderable);
                children.remove(widget);
            }
        }
    }

    // ---------------- 分组选择与滑块 ----------------

    private static void select(int index) {
        selected = index;
        resetGroup.active = index >= 0;
        int rgb = index < 0 ? -1 : colorOf(index);
        editor.setColor(rgb);
        selectedHex = index < 0 ? "" : String.format(Locale.ROOT, "#%06X", rgb);
        selectionLabel = index < 0 ? Component.translatable("gui.taczfixes.recolor.empty") : labelOf(index);
        for (int i = 0; i < clusters.size(); i++) {
            CLUSTER_ROWS.get(i).display(colorOf(i), clusters.get(i).rgb(), selected == i);
        }
    }

    private static int colorOf(int index) {
        return targets[index] >= 0 ? targets[index] : clusters.get(index).rgb();
    }

    private static Component labelOf(int index) {
        int count = clusters.get(index).count();
        int total = 0;
        for (var cluster : clusters) total += cluster.count();
        double percent = total == 0 ? 0.0D : count * 100.0D / total;
        return Component.translatable("gui.taczfixes.recolor.group", String.valueOf(index + 1),
                String.format(java.util.Locale.US, "%.1f%%", percent));
    }

    private static void resetSelected() {
        if (selected < 0) {
            return;
        }
        GunRecolorManager.resetTarget(target(), selected);
        writeBack();
        refreshColors();
        send();
    }

    private static void resetAll() {
        ItemStack target = target();
        if (target.isEmpty()) {
            return;
        }
        GunRecolorManager.resetAll(target);
        writeBack();
        refreshColors();
        send();
    }

}
