package com.ssscript.taczfixes.client.util.dual;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.time.GunTime;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 第三人称枪口火光按手过滤(远端玩家):
 * TaCZ 的第三人称火光按"实体"记录, 双持时两只手的模型谁先渲染就会把火光生到谁身上。
 * 本地玩家由 {@link DualWieldClient} 记录精确的持手; 远端玩家收不到本地预测,
 * 这里用客户端 {@code GunFireEvent} 带来的开火枪械与实体双手比对来区分。
 */
@OnlyIn(Dist.CLIENT)
public final class ThirdPersonFlashHandTracker {
    private static final long FLASH_WINDOW_MS = 1000L;
    private static final Map<LivingEntity, Shot> SHOTS = new WeakHashMap<>();

    private record Shot(ItemStack stack, long time) {
    }

    private ThirdPersonFlashHandTracker() {
    }

    /** 记录某实体最近一次开火所用的枪械(客户端 GunFireEvent 携带的 stack)。 */
    public static void record(LivingEntity shooter, ItemStack firedStack) {
        if (shooter == null || firedStack == null || firedStack.isEmpty()
                || IGun.getIGunOrNull(firedStack) == null) {
            return;
        }
        synchronized (SHOTS) {
            SHOTS.put(shooter, new Shot(firedStack.copy(), GunTime.nowMillis()));
        }
    }

    /**
     * 正在渲染的手与该实体最近开火的枪械不是同一把时返回 true(应跳过本帧的第三人称火光)。
     * 两把枪完全相同(NBT 一致)时无法区分, 返回 false 保持原生行为。
     */
    public static boolean shouldSkipFlash(LivingEntity entity, DualRenderContext.HandPhase phase) {
        if (entity == null || phase == null) {
            return false;
        }
        Shot shot;
        synchronized (SHOTS) {
            shot = SHOTS.get(entity);
        }
        if (shot == null || GunTime.nowMillis() - shot.time() > FLASH_WINDOW_MS) {
            return false;
        }
        ItemStack rendered = phase == DualRenderContext.HandPhase.OFFHAND
                ? entity.getOffhandItem() : entity.getMainHandItem();
        IGun firedGun = IGun.getIGunOrNull(shot.stack());
        IGun renderedGun = IGun.getIGunOrNull(rendered);
        if (firedGun == null || renderedGun == null) {
            return false;
        }
        ResourceLocation firedId = firedGun.getGunId(shot.stack());
        ResourceLocation renderedId = renderedGun.getGunId(rendered);
        if (firedId == null || renderedId == null) {
            return false;
        }
        // 只比枪械 id: NBT(弹药数等)可能因网络同步与开火瞬间不同, 用它比较会误杀火光。
        return !firedId.equals(renderedId);
    }

    public static void clear() {
        synchronized (SHOTS) {
            SHOTS.clear();
        }
    }
}
