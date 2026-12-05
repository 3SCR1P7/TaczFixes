package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.TaczFixesMod;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.PackRepository;

import java.util.concurrent.CompletableFuture;

/** 枪包设置保存后延迟到界面关闭再重载资源(客户端资源包 + 单人集成的数据包)。 */
public final class PendingResourceReload {
    private static boolean pending = false;
    private static CompletableFuture<Void> integratedReload = CompletableFuture.completedFuture(null);

    private PendingResourceReload() {
    }

    public static void request() {
        pending = true;
    }

    public static boolean isPending() {
        return pending;
    }

    /**
     * 主菜单下没有“世界内界面关闭”这个时机: 立即重载并清掉待处理标记。
     * 标记必须在这里清掉, 否则进入世界(界面变 null)时会再重载一次。
     */
    public static void reloadNow() {
        pending = false;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        try {
            mc.reloadResourcePacks()
                    .thenComposeAsync(ignored -> queueIntegratedReload(mc, server), mc)
                    .exceptionally(error -> {
                        TaczFixesMod.LOGGER.warn("Could not reload gun pack resources", error);
                        return null;
                    });
        } catch (RuntimeException error) {
            TaczFixesMod.LOGGER.warn("Could not start the gun pack resource reload", error);
        }
    }

    /** 由客户端 tick 调用; 界面已关闭时执行重载。 */
    public static void tick() {
        if (!pending) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        reloadNow();
    }

    private static CompletableFuture<Void> queueIntegratedReload(Minecraft mc, MinecraftServer server) {
        if (server == null) return CompletableFuture.completedFuture(null);
        // 服务端重载会立即同步 TaCZ 索引，必须等客户端模型和贴图加载完成。
        integratedReload = integratedReload.handleAsync((ignored, error) -> null, mc).thenCompose(ignored -> {
            if (mc.getSingleplayerServer() != server || !server.isRunning()) {
                return CompletableFuture.completedFuture(null);
            }
            return server.submit(() -> {
                PackRepository repository = server.getPackRepository();
                repository.reload();
                return server.reloadResources(repository.getSelectedIds());
            }).thenCompose(reload -> reload);
        });
        return integratedReload;
    }
}
