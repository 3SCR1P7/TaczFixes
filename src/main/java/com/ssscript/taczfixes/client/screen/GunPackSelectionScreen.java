package com.ssscript.taczfixes.client.screen;

import com.ssscript.taczfixes.client.util.curseforge.CurseForgeApi;
import com.ssscript.taczfixes.client.util.curseforge.CurseForgeInstalledPacks;
import com.ssscript.taczfixes.client.util.curseforge.GunPackInstaller;
import com.ssscript.taczfixes.client.util.curseforge.GunPackUpdateChecker;
import com.ssscript.taczfixes.client.mixin.MixinAbstractSelectionListAccessor;
import com.ssscript.taczfixes.client.mixin.MixinPackSelectionScreenAccessor;
import com.ssscript.taczfixes.client.util.PendingResourceReload;
import com.ssscript.taczfixes.common.data.GunPackIds;
import com.ssscript.taczfixes.common.data.GunPackInfoScanner;
import com.ssscript.taczfixes.common.data.GunPackSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 枪包管理界面(复用原版 PackSelectionScreen)。选中的枪包有更新时，右下按钮显示“更新”，其余时候显示“枪包体检”。
 * 有可用更新的枪包由 {@link com.ssscript.taczfixes.client.mixin.MixinPackEntryUpdateBadge} 在图标右上角画红点。
 */
public class GunPackSelectionScreen extends PackSelectionScreen implements GunPackUpdateBadgeSource {
    private static final long FAILED_MESSAGE_MS = 2500L;
    private static final int BUTTON_GAP = 4;

    private final Screen returnParent;
    private final GunPackScreen.NavigationGate navigationGate;
    private final Path taczDir;
    private final GunPackSource packSource;
    private final Map<String, CurseForgeInstalledPacks.Installed> installedByPackId;
    private Button curseForgeButton;
    private Button packActionButton;
    private String selectedPackId;
    private boolean updating;
    private volatile double progress;
    private long failedAt;
    /** 上一次刷新按钮文案时的状态, 避免每帧 setMessage。 */
    private String lastActionLabel;

    public GunPackSelectionScreen(PackRepository repository, Consumer<PackRepository> output,
                                  Path packDir, Component title, Screen returnParent,
                                  GunPackScreen.NavigationGate navigationGate,
                                  Map<String, CurseForgeInstalledPacks.Installed> installedByPackId,
                                  GunPackSource packSource) {
        super(repository, output, packDir, title);
        this.returnParent = returnParent;
        this.navigationGate = navigationGate;
        this.taczDir = packDir;
        this.packSource = packSource;
        this.installedByPackId = installedByPackId == null ? Map.of() : Map.copyOf(installedByPackId);
    }

    public GunPackScreen.NavigationGate getNavigationGate() {
        return this.navigationGate;
    }

    public Screen getReturnParent() {
        return this.returnParent;
    }

    @Override
    protected void init() {
        // super.init() 会重建原版 footer 按钮, 并调用一次 repositionElements(); 先清掉旧引用避免误移动。
        this.curseForgeButton = null;
        this.packActionButton = null;
        super.init();
        this.curseForgeButton = this.addRenderableWidget(Button
                .builder(Component.translatable("gui.taczfixes.curseforge.open"), pressed ->
                        Minecraft.getInstance().setScreen(new CurseForgeScreen(this, this.returnParent, this.navigationGate)))
                .bounds(0, 0, Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT)
                .build());
        this.packActionButton = this.addRenderableWidget(Button
                .builder(Component.translatable("gui.taczfixes.gun_packs.audit"), pressed -> this.runPackAction())
                .bounds(0, 0, Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT)
                .build());
        this.expandFooterForSecondRow();
        this.repositionElements();
        // 打开界面时补查一次(启动检查尚未完成或距上次检查超过 30 分钟时才会真正发请求)
        CurseForgeApi.warmUpCache();
        GunPackUpdateChecker.checkAsync();
        this.lastActionLabel = null;
        this.refreshPackActionButton();
    }

    // --------------------------------------------------------------- update button

    private void runPackAction() {
        if (this.updating || this.selectedPackId == null) return;
        GunPackUpdateChecker.Update update = this.selectedUpdate();
        if (update == null) {
            this.openAudit();
            return;
        }
        // 先把当前界面的选择保存下来(更新后文件名可能变化, 迁移设置要基于已保存状态)
        this.commitSelection();
        this.updating = true;
        this.progress = 0.0D;
        this.failedAt = 0L;
        this.refreshPackActionButton();
        try {
            CurseForgeApi.downloadAndInstall(update.latest(), this.taczDir, value -> this.progress = value)
                    .whenComplete((result, error) -> Minecraft.getInstance()
                            .execute(() -> this.finishUpdate(update, result, error)));
        } catch (Throwable ignored) {
            this.updating = false;
            this.failedAt = System.currentTimeMillis();
            this.refreshPackActionButton();
        }
    }

    private void finishUpdate(GunPackUpdateChecker.Update update, GunPackInstaller.InstallResult result,
                              Throwable error) {
        this.updating = false;
        this.progress = 0.0D;
        if (error != null || result == null || result.file() == null) {
            this.failedAt = System.currentTimeMillis();
            this.refreshPackActionButton();
            return;
        }
        boolean wasEnabled = this.isPackEnabled(update.installed());
        try {
            this.applyUpdate(update, result.file());
        } catch (Exception failure) {
            com.ssscript.taczfixes.TaczFixesMod.LOGGER.error("Could not replace gun pack {}", result.file(), failure);
            this.failedAt = System.currentTimeMillis();
            this.refreshPackActionButton();
            return;
        }
        this.lastActionLabel = null;
        this.refreshPackActionButton();
        // 只有已启用的枪包内容变化才需要重载; 未启用的包更新后不影响已加载的资源集合。
        if (wasEnabled) {
            PendingResourceReload.request();
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen == this) {
            try {
                minecraft.setScreen(GunPackScreen.create(this.returnParent));
            } catch (Throwable ignored) {
                // 更新已成功; 重建界面失败时下次打开管理页会重新扫描
            }
        }
    }

    private void applyUpdate(GunPackUpdateChecker.Update update, Path installedFile) throws java.io.IOException {
        CurseForgeInstalledPacks.Installed installed = update.installed();
        Path oldFile = installed.fileName() == null || installed.fileName().isBlank()
                ? null : this.taczDir.resolve(installed.fileName());
        Path finalFile = GunPackInstaller.replaceInstalled(this.taczDir, oldFile, installedFile,
                update.latest().fileName());
        String namespace = GunPackInstaller.readGunPackNamespace(finalFile);
        if (namespace == null || namespace.isBlank()) {
            namespace = installed.namespace();
        }
        if (namespace != null && !namespace.isBlank()) {
            String oldNamespace = installed.namespace() == null || installed.namespace().isBlank()
                    ? namespace : installed.namespace();
            if (oldFile != null) {
                GunPackSettings.migrate(GunPackIds.of(oldNamespace, oldFile), GunPackIds.of(namespace, finalFile));
            }
        }
        CurseForgeInstalledPacks.updateFile(installed.modId(), update.latest(), finalFile, namespace);
        GunPackUpdateChecker.forget(installed.modId());
    }

    /** 该枪包更新前是否已启用: 只有已启用的枪包内容变化才需要重载资源。 */
    private boolean isPackEnabled(CurseForgeInstalledPacks.Installed installed) {
        if (installed == null) return true;
        for (Map.Entry<String, CurseForgeInstalledPacks.Installed> entry : this.installedByPackId.entrySet()) {
            if (installed.equals(entry.getValue())) {
                return !GunPackSettings.isDisabled(entry.getKey());
            }
        }
        String namespace = installed.namespace();
        String fileName = installed.fileName();
        if (namespace == null || namespace.isBlank() || fileName == null || fileName.isBlank()) {
            return true;
        }
        return !GunPackSettings.isDisabled(GunPackIds.of(namespace, this.taczDir.resolve(fileName)));
    }

    private GunPackUpdateChecker.Update selectedUpdate() {
        if (this.selectedPackId == null) return null;
        return GunPackUpdateChecker.updateFor(this.installedByPackId.get(this.selectedPackId));
    }

    private void refreshPackActionButton() {
        if (this.packActionButton == null) return;
        GunPackUpdateChecker.Update available = this.selectedUpdate();
        Component label;
        if (this.updating) {
            double clamped = Math.max(0.0D, Math.min(1.0D, this.progress));
            label = Component.translatable("gui.taczfixes.gun_packs.update.progress",
                    (int) Math.round(clamped * 100.0D));
        } else if (available != null && this.failedAt > 0L
                && System.currentTimeMillis() - this.failedAt < FAILED_MESSAGE_MS) {
            label = Component.translatable("gui.taczfixes.gun_packs.update.failed");
        } else {
            label = Component.translatable(available != null
                    ? "gui.taczfixes.gun_packs.update" : "gui.taczfixes.gun_packs.audit");
        }
        String text = label.getString();
        if (!text.equals(this.lastActionLabel)) {
            this.lastActionLabel = text;
            this.packActionButton.setMessage(label);
        }
        this.packActionButton.active = !this.updating && this.selectedPackId != null;
    }

    private void openAudit() {
        List<GunPackInfoScanner.PackInfoData> packs = this.packSource.currentPacks();
        GunPackInfoScanner.PackInfoData selected = packs.stream()
                .filter(pack -> pack.id().equals(this.selectedPackId)).findFirst().orElse(null);
        if (selected == null) return;
        Set<String> activeIds = new HashSet<>();
        TransferableSelectionList list = ((MixinPackSelectionScreenAccessor) this).taczfixes$getSelectedPackList();
        if (list != null) {
            for (TransferableSelectionList.PackEntry entry : list.children()) activeIds.add(entry.getPackId());
        }
        List<GunPackInfoScanner.PackInfoData> active = packs.stream()
                .filter(pack -> activeIds.contains(pack.id())).toList();
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new GunPackAuditScreen(this, selected, active, mc.getResourceManager()));
    }

    /** 保存当前选择并停止目录监听, 但不触发原版界面的关闭跳转。 */
    private void commitSelection() {
        if (this.navigationGate != null) {
            this.navigationGate.suppress();
        }
        try {
            this.onClose();
        } catch (Exception ignored) {
        } finally {
            if (this.navigationGate != null) {
                this.navigationGate.resume();
            }
        }
    }

    // ------------------------------------------------------------------ selection

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean selected = false;
        if (button == 0 && !this.updating) {
            TransferableSelectionList list = this.listAt(mouseX, mouseY);
            if (list != null && mouseX - list.getRowLeft() > 32.0D && mouseX < list.getRight() - 6.0D) {
                TransferableSelectionList.PackEntry packEntry = this.entryAt(list, mouseY);
                if (packEntry != null) {
                    if (!packEntry.getPackId().equals(this.selectedPackId)) this.failedAt = 0L;
                    this.selectedPackId = packEntry.getPackId();
                    this.refreshPackActionButton();
                    selected = true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button) || selected;
    }

    private TransferableSelectionList.PackEntry entryAt(TransferableSelectionList list, double mouseY) {
        MixinAbstractSelectionListAccessor accessor = (MixinAbstractSelectionListAccessor) list;
        int rowHeight = accessor.taczfixes$getItemHeight();
        java.util.List<TransferableSelectionList.PackEntry> entries = list.children();
        for (int i = 0; i < entries.size(); i++) {
            int top = accessor.taczfixes$getRowTop(i);
            if (mouseY >= top && mouseY < top + rowHeight) {
                return entries.get(i);
            }
        }
        return null;
    }

    private TransferableSelectionList listAt(double mouseX, double mouseY) {
        MixinPackSelectionScreenAccessor accessor = (MixinPackSelectionScreenAccessor) this;
        TransferableSelectionList available = accessor.taczfixes$getAvailablePackList();
        if (available != null && available.isMouseOver(mouseX, mouseY)) return available;
        TransferableSelectionList selected = accessor.taczfixes$getSelectedPackList();
        return selected != null && selected.isMouseOver(mouseX, mouseY) ? selected : null;
    }

    @Override
    public boolean taczfixes$hasUpdate(String packId) {
        return GunPackUpdateChecker.updateFor(this.installedByPackId.get(packId)) != null;
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.refreshPackActionButton();
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    // ------------------------------------------------------------------ layout

    /** 1.21.1 窗口尺寸变化时只走 repositionElements, 这里同步更新 footer 高度和按钮位置。 */
    @Override
    protected void repositionElements() {
        super.repositionElements();
        this.placeBottomButtons();
    }

    /**
     * 原版 footer 只有 33px, 只放得下一行按钮。把它加高到能完整放下“原版一行 + 本模组一行”:
     * 下排按钮紧贴原版按钮下方 4px, 底部再留 4px。原版按钮在 footer 内垂直居中,
     * 所以 footer 每加高 2px 原版按钮上移 1px; 这里按原版按钮的实际高度/当前位置反推所需高度,
     * 不写死原版坐标, 也不手动移动原版按钮。
     */
    private void expandFooterForSecondRow() {
        HeaderAndFooterLayout layout = ((MixinPackSelectionScreenAccessor) this).taczfixes$getLayout();
        if (layout == null) return;
        Button anchor = this.findVanillaButton(Component.translatable("pack.openFolder").getString());
        if (anchor == null) anchor = this.findVanillaButton(Component.translatable("gui.done").getString());
        if (anchor == null) return;
        int rowHeight = anchor.getHeight();
        int desiredTop = this.height - (2 * rowHeight + 2 * BUTTON_GAP);
        int delta = anchor.getY() - desiredTop;
        if (delta <= 0) return;
        layout.setFooterHeight(layout.getFooterHeight() + 2 * delta);
    }

    /**
     * 底部两个按钮与上方原版“打开包文件夹”“完成”组成 2×2 网格:
     * 下排分别与上排按钮的 x/宽度完全一致, y 为上排按钮底部再加 4px。
     * 原版按钮的坐标不写死, 每次布局(含窗口尺寸变化)都从当前界面里按按钮文案重新查找。
     */
    private void placeBottomButtons() {
        if (this.curseForgeButton == null || this.packActionButton == null) return;
        Button openFolder = this.findVanillaButton(Component.translatable("pack.openFolder").getString());
        Button done = this.findVanillaButton(Component.translatable("gui.done").getString());
        if (openFolder != null && done != null) {
            placeUnder(this.curseForgeButton, openFolder);
            placeUnder(this.packActionButton, done);
            return;
        }
        // 找不到原版按钮时退化为居中布局, 避免两个按钮叠在一起。
        int buttonWidth = Math.min(150, Math.max(60, (this.width - 16 - BUTTON_GAP) / 2));
        int total = buttonWidth * 2 + BUTTON_GAP;
        int x = Math.max(2, this.width / 2 - total / 2);
        int y = this.height - 28;
        placeButton(this.curseForgeButton, x, y, buttonWidth, 20);
        placeButton(this.packActionButton, x + buttonWidth + BUTTON_GAP, y, buttonWidth, 20);
    }

    private static void placeUnder(Button button, Button anchor) {
        placeButton(button, anchor.getX(), anchor.getY() + anchor.getHeight() + BUTTON_GAP,
                anchor.getWidth(), anchor.getHeight());
    }

    private static void placeButton(Button button, int x, int y, int width, int height) {
        button.setX(x);
        button.setY(y);
        button.setWidth(width);
        button.setHeight(height);
    }

    private Button findVanillaButton(String message) {
        for (GuiEventListener listener : this.children()) {
            if (listener instanceof Button button
                    && button != this.curseForgeButton
                    && button != this.packActionButton
                    && button.visible
                    && message.equals(button.getMessage().getString())) {
                return button;
            }
        }
        return null;
    }
}
