package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.data.CustomFireModeManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.util.ShootIntervalClampScope;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gameplay.LocalPlayerDataHolder;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.resource.pojo.data.gun.BurstData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.InputExtraCheck;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * 双持模式的毫秒级开火。
 *
 * <p>TaCZ 放行射击的条件是"剩余冷却 &lt; 50ms", 但原版每个客户端 tick(50ms) 只轮询一次开火输入,
 * 于是射速高于 1200 RPM 的枪也只能每 tick 打一发。非双持由
 * {@link com.ssscript.taczfixes.client.util.HighRateAutoFire} 用调度器补射, 双持的开火输入在
 * {@link DualWieldClient} 的 tick 里单独处理, 之前完全没走毫秒补射, 所以双持下高射速失效。</p>
 *
 * <p>这里给两只手各维护一个补射会话: {@link DualWieldClient} 每 tick 汇报输入与状态, 会话在射速
 * 间隔小于 50ms 时按真实毫秒间隔调用原有的开火路径(主手 operator.shoot(), 副手 shootOffhand),
 * 于是 1 tick 内可以打出多发。只接管 AUTO / 连续 BURST 且无蓄力数据的枪: 单发/点射的节奏由点击
 * 决定, 蓄力进度必须留在 tick 内推进。</p>
 */
public final class DualHighRateAutoFire {
    /** 一个游戏 tick 的毫秒数; 射速间隔小于它时才会用毫秒调度补射。 */
    private static final long TICK_INTERVAL_MS = 50L;
    /** 超过这个时间没有 tick 汇报, 认为双持流程已被中断(界面/切枪), 停止补射。 */
    private static final long TICK_STALE_MS = 200L;
    private static final Object SESSION_LOCK = new Object();

    private static volatile Session mainSession;
    private static volatile Session offhandSession;
    private static volatile long lastTickAtMillis = -1L;

    private DualHighRateAutoFire() {
    }

    /** 由 {@link DualWieldClient} 每个客户端 tick 汇报双手输入与状态。 */
    public static void onDualTick(LocalPlayer player, ItemStack mainGun, ItemStack offhandGun,
                                  boolean mainDown, boolean offhandDown) {
        if (player == null || !DualWieldClient.isDualMode(player)) {
            reset();
            return;
        }
        lastTickAtMillis = System.currentTimeMillis();
        updateHand(InteractionHand.MAIN_HAND, player, mainGun, mainDown);
        updateHand(InteractionHand.OFF_HAND, player, offhandGun, offhandDown);
    }

    /** 双持流程被打断(界面/换枪/退出双持)时停止所有补射。 */
    public static void reset() {
        synchronized (SESSION_LOCK) {
            stopLocked(InteractionHand.MAIN_HAND);
            stopLocked(InteractionHand.OFF_HAND);
        }
        lastTickAtMillis = -1L;
    }

    /** 该手当前是否由毫秒补射接管; DualWieldClient 据此跳过自己的每 tick 开火, 避免重复射击。 */
    public static boolean isActive(InteractionHand hand) {
        return session(hand) != null;
    }

    private static Session session(InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND) {
            return mainSession;
        }
        if (hand == InteractionHand.OFF_HAND) {
            return offhandSession;
        }
        return null;
    }

    private static void setSession(InteractionHand hand, Session session) {
        if (hand == InteractionHand.MAIN_HAND) {
            mainSession = session;
        } else if (hand == InteractionHand.OFF_HAND) {
            offhandSession = session;
        }
    }

    private static void updateHand(InteractionHand hand, LocalPlayer player, ItemStack stack, boolean down) {
        long interval = down ? highRateInterval(hand, player, stack) : -1L;
        if (interval <= 0L || interval >= TICK_INTERVAL_MS) {
            synchronized (SESSION_LOCK) {
                stopLocked(hand);
            }
            return;
        }
        synchronized (SESSION_LOCK) {
            Session current = session(hand);
            if (current != null && current.matches(player, stack, interval)) {
                current.down = true;
                return;
            }
            stopLocked(hand);
            Session next = new Session(hand, player, stack, interval);
            setSession(hand, next);
            next.future = LocalPlayerDataHolder.SCHEDULED_EXECUTOR_SERVICE.scheduleAtFixedRate(
                    () -> fire(next), 0L, interval, TimeUnit.MILLISECONDS);
        }
    }

    /** 只有间隔 < 50ms 的持续射击武器才需要毫秒补射; 返回 -1 表示不接管。 */
    private static long highRateInterval(InteractionHand hand, LocalPlayer player, ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return -1L;
        }
        // 自定义开火模式(松手射击等)有自己的节奏, 不接管。
        GunTaczFixesData.CustomFireModeConfig customMode = CustomFireModeManager.modeFor(stack);
        if (customMode != null && "brainy".equalsIgnoreCase(customMode.type)) {
            return -1L;
        }
        FireMode fireMode = gun.getFireMode(stack);
        GunData gunData = TimelessAPI.getClientGunIndex(gun.getGunId(stack))
                .map(index -> index.getGunData())
                .orElse(null);
        if (gunData == null || !isContinuousFireMode(fireMode, gunData)) {
            return -1L;
        }
        if (gunData.getChargeData(fireMode) != null) {
            return -1L;
        }
        if (hand == InteractionHand.OFF_HAND) {
            return OffhandDisplayManager.getClientState().getShootInterval(player, stack);
        }
        if (fireMode == FireMode.BURST) {
            BurstData burstData = gunData.getBurstData();
            if (burstData == null) {
                return -1L;
            }
            double intervalMillis = burstData.getMinInterval() * 1000.0D;
            return Double.isFinite(intervalMillis) ? Math.max(1L, Math.round(intervalMillis)) : -1L;
        }
        // 射速上限解除依赖 ShootIntervalClampScope: 双持主手在两把枪的毫秒补射线程/嵌套调用里,
        // 射速计算可能没有外层作用域, 其它模组(如 Arcana)在 getShootInterval 内对 RPM 的
        // 1200 上限钳制就会重新生效。这里显式包一层, 保证整段开火路径内钳制都处于解除状态。
        ShootIntervalClampScope.enter();
        try {
            return gunData.getShootInterval(player, fireMode, stack);
        } finally {
            ShootIntervalClampScope.exit();
        }
    }

    private static boolean isContinuousFireMode(FireMode fireMode, GunData gunData) {
        if (fireMode == FireMode.AUTO) {
            return true;
        }
        if (fireMode == FireMode.BURST) {
            BurstData burstData = gunData.getBurstData();
            return burstData != null && burstData.isContinuousShoot();
        }
        return false;
    }

    private static void fire(Session current) {
        try {
            doFire(current);
        } catch (Throwable throwable) {
            TaczFixesMod.LOGGER.warn("Dual high-rate fire failed", throwable);
            stopIfCurrent(current);
        }
    }

    private static void doFire(Session current) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player != current.player
                || !InputExtraCheck.isInGame()
                || !current.down
                || !DualWieldClient.isDualMode(player)
                || OffhandDisplayManager.isPuttingAway()
                || System.currentTimeMillis() - lastTickAtMillis > TICK_STALE_MS
                || (minecraft.screen != null && !minecraft.mouseHandler.isMouseGrabbed())
                || heldStack(player, current.hand) != current.stack
                || !triggerStillDown(current.hand)) {
            stopIfCurrent(current);
            return;
        }
        CustomFireModeManager.activateFor(current.stack);
        try {
            if (current.hand == InteractionHand.MAIN_HAND) {
                // 同上: 开火内部的冷却/射速计算也要覆盖在钳制解除作用域内。
                ShootIntervalClampScope.enter();
                ShootResult result;
                try {
                    result = IClientPlayerGunOperator.fromLocalPlayer(player).shoot();
                } finally {
                    ShootIntervalClampScope.exit();
                }
                if (result == ShootResult.SUCCESS) {
                    // 调度线程只做线程安全的状态记录; 动画由 TaCZ 的 doShoot 在主线程触发。
                    DualWieldClient.applyMainHandShotEffects();
                }
            } else {
                DualWieldClient.highRateShootOffhand(player, current.stack);
            }
        } finally {
            CustomFireModeManager.resetActive();
        }
    }

    private static ItemStack heldStack(LocalPlayer player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getMainHandItem() : player.getOffhandItem();
    }

    /** 用与 tick 相同的映射判断这只手的扳机是否还按着, 松开后立即停火而不是等下一个 tick。 */
    private static boolean triggerStillDown(InteractionHand hand) {
        boolean shootDown = ShootKey.SHOOT_KEY.isDown() || DualWieldClient.isControllerShootDown();
        boolean aimDown = AimKey.AIM_KEY.isDown() || DualWieldClient.isControllerAimDown();
        if (DualWieldClient.isHighRateFocusTarget()) {
            return shootDown;
        }
        return hand == InteractionHand.MAIN_HAND ? aimDown : shootDown;
    }

    private static void stopIfCurrent(Session current) {
        synchronized (SESSION_LOCK) {
            if (session(current.hand) == current) {
                stopLocked(current.hand);
            }
        }
    }

    private static void stopLocked(InteractionHand hand) {
        Session previous = session(hand);
        if (previous == null) {
            return;
        }
        setSession(hand, null);
        if (previous.future != null) {
            previous.future.cancel(false);
        }
    }

    private static final class Session {
        private final InteractionHand hand;
        private final LocalPlayer player;
        private final ItemStack stack;
        private final long interval;
        private volatile boolean down = true;
        private ScheduledFuture<?> future;

        private Session(InteractionHand hand, LocalPlayer player, ItemStack stack, long interval) {
            this.hand = hand;
            this.player = player;
            this.stack = stack;
            this.interval = interval;
        }

        private boolean matches(LocalPlayer player, ItemStack stack, long interval) {
            return this.player == player && this.stack == stack && this.interval == interval;
        }
    }
}
