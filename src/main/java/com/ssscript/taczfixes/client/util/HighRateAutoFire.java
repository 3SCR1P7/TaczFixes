package com.ssscript.taczfixes.client.util;

import com.ssscript.taczfixes.client.util.dual.DualWieldClient;
import com.ssscript.taczfixes.common.data.CustomFireModeManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.util.BrainyShotContext;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gameplay.LocalPlayerDataHolder;
import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.compat.controllable.ControllableCompat;
import com.tacz.guns.resource.pojo.data.gun.BurstData;
import com.tacz.guns.resource.pojo.data.gun.ChargeData;
import com.tacz.guns.resource.pojo.data.gun.ChargeType;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.InputExtraCheck;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/** Millisecond input cadence for gun modes whose firing interval is shorter than one game tick. */
public final class HighRateAutoFire {
    private static volatile boolean controllerShootDown;
    private static volatile boolean triggerModeLastSuccess;
    private static boolean brainyShootWasDown;
    private static LocalPlayer brainyPlayer;
    private static ItemStack brainyStack;
    private static final AtomicInteger controllerPressCount = new AtomicInteger();
    private static volatile Session session;

    private HighRateAutoFire() {
    }

    public static void setControllerShootDown(boolean isDown) {
        if (isDown && !controllerShootDown) {
            controllerPressCount.incrementAndGet();
        }
        controllerShootDown = isDown;
    }

    /** Returns true when this controller owns the current high-rate firing input. */
    public static boolean onClientTick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !InputExtraCheck.isInGame() || DualWieldClient.isDualMode(player)) {
            stop();
            discardTriggerInput();
            triggerModeLastSuccess = false;
            resetBrainyInput();
            return false;
        }

        ItemStack stack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            stop();
            discardTriggerInput();
            triggerModeLastSuccess = false;
            resetBrainyInput();
            return false;
        }

        FireMode fireMode = gun.getFireMode(stack);
        GunTaczFixesData.CustomFireModeConfig customMode = CustomFireModeManager.modeFor(stack);
        if (customMode != null && "brainy".equalsIgnoreCase(customMode.type)) {
            stopNonBrainySession();
            discardTriggerInput();
            triggerModeLastSuccess = false;
            return updateBrainyFire(player, stack);
        }

        GunData gunData = TimelessAPI.getClientGunIndex(gun.getGunId(stack))
                .map(index -> index.getGunData())
                .orElse(null);
        if (gunData == null) {
            stop();
            discardTriggerInput();
            triggerModeLastSuccess = false;
            resetBrainyInput();
            return false;
        }
        resetBrainyInput();

        if (fireMode == FireMode.AUTO) {
            discardTriggerInput();
            long interval = gunData.getShootInterval(player, fireMode, stack);
            if (interval >= 50L) {
                stop();
                triggerModeLastSuccess = false;
                return false;
            }
            return updateContinuousFire(player, stack, gunData, fireMode, interval);
        }

        if (fireMode == FireMode.SEMI) {
            long interval = gunData.getShootInterval(player, fireMode, stack);
            if (interval >= 50L) {
                stop();
                discardTriggerInput();
                triggerModeLastSuccess = false;
                return false;
            }

            return updateTriggerFire(player, stack, gunData, fireMode, interval);
        }

        if (fireMode == FireMode.BURST) {
            BurstData burstData = gunData.getBurstData();
            if (burstData == null) {
                stop();
                discardTriggerInput();
                triggerModeLastSuccess = false;
                return false;
            }

            long interval = burstTriggerInterval(burstData);
            if (burstData.isContinuousShoot()) {
                discardTriggerInput();
                return updateContinuousFire(player, stack, gunData, fireMode, interval);
            }

            return updateTriggerFire(player, stack, gunData, fireMode, interval);
        }

        stop();
        discardTriggerInput();
        triggerModeLastSuccess = false;
        return false;
    }

    private static boolean updateTriggerFire(
            LocalPlayer player, ItemStack stack, GunData gunData, FireMode fireMode, long interval) {
        int clicks = collectTriggerInput();
        boolean shootDown = ShootKey.SHOOT_KEY.isDown() || controllerShootDown;
        if (!shootDown) triggerModeLastSuccess = false;
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean ready = operator.chargeShoot(clicks > 0 || shootDown && !triggerModeLastSuccess);
        LocalPlayerSprint.stopSprint = shootDown || ready;
        ChargeData charge = gunData.getChargeData(fireMode);
        boolean pending = hasPendingShots(player, stack, fireMode);
        if (clicks == 0 && !pending) {
            stop();
            return true;
        }
        // 普通快速点击允许排队。蓄力请求只在 TaCZ 仍在蓄力或已允许释放时有效。
        if (charge != null && !ready && !operator.getDataHolder().isCharging) {
            stop();
            return true;
        }
        startOrUpdate(player, stack, charge, fireMode, interval, false, ready || charge == null, clicks);
        return true;
    }

    private static boolean updateContinuousFire(
            LocalPlayer player, ItemStack stack, GunData gunData, FireMode fireMode, long interval) {
        boolean shootDown = ShootKey.SHOOT_KEY.isDown() || controllerShootDown;
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean chargeReady = operator.chargeShoot(shootDown);
        ChargeData chargeData = gunData.getChargeData(fireMode);
        LocalPlayerSprint.stopSprint = shootDown || chargeReady;
        if (!chargeReady) {
            stop();
            if (!shootDown) {
                SoundPlayManager.resetDryFireSound();
            }
            return true;
        }

        startOrUpdate(player, stack, chargeData, fireMode, interval, true, true, 0);
        return true;
    }

    private static boolean updateBrainyFire(LocalPlayer player, ItemStack stack) {
        if (brainyPlayer != player || brainyStack != stack) {
            brainyPlayer = player;
            brainyStack = stack;
            brainyShootWasDown = false;
        }

        boolean shootDown = ShootKey.SHOOT_KEY.isDown() || controllerShootDown;
        boolean released = !shootDown && brainyShootWasDown;
        brainyShootWasDown = shootDown;
        LocalPlayerSprint.stopSprint = shootDown;

        if (released) {
            startOrUpdate(player, stack, null, FireMode.SEMI, 1L, false, true, 1, true);
        }
        return false;
    }

    private static void resetBrainyInput() {
        brainyPlayer = null;
        brainyStack = null;
        brainyShootWasDown = false;
    }

    private static long burstTriggerInterval(BurstData burstData) {
        double intervalMillis = burstData.getMinInterval() * 1000.0D;
        if (!Double.isFinite(intervalMillis)) {
            return 1000L;
        }
        return Math.max(1L, Math.round(intervalMillis));
    }

    private static int collectTriggerInput() {
        int count = 0;
        while (ShootKey.SHOOT_KEY.consumeClick()) {
            count++;
        }
        return count + controllerPressCount.getAndSet(0);
    }

    private static void discardTriggerInput() {
        while (ShootKey.SHOOT_KEY.consumeClick()) {
            // Discard stale click edges so changing fire modes cannot replay old input.
        }
        controllerPressCount.set(0);
    }

    private static synchronized boolean hasPendingShots(LocalPlayer player, ItemStack stack, FireMode fireMode) {
        return session != null
                && session.player == player
                && session.stack == stack
                && session.fireMode == fireMode
                && !session.continuous
                && session.pendingShots.get() > 0;
    }

    private static synchronized void startOrUpdate(
            LocalPlayer player,
            ItemStack stack,
            ChargeData chargeData,
            FireMode fireMode,
            long interval,
            boolean continuous,
            boolean chargeReady,
            int pendingShots) {
        startOrUpdate(player, stack, chargeData, fireMode, interval, continuous, chargeReady, pendingShots, false);
    }

    private static synchronized void startOrUpdate(
            LocalPlayer player,
            ItemStack stack,
            ChargeData chargeData,
            FireMode fireMode,
            long interval,
            boolean continuous,
            boolean chargeReady,
            int pendingShots,
            boolean brainyRelease) {
        interval = Math.max(interval, 1L);
        if (session != null
                && session.player == player
                && session.stack == stack
                && session.chargeData == chargeData
                && session.fireMode == fireMode
                && session.interval == interval
                && session.continuous == continuous
                && session.brainyRelease == brainyRelease) {
            session.chargeReady = chargeReady;
            if (pendingShots > 0) {
                session.pendingShots.addAndGet(pendingShots);
            }
            return;
        }

        stop();
        Session next = new Session(player, stack, chargeData, fireMode, interval, continuous, chargeReady,
                pendingShots, brainyRelease);
        session = next;
        next.future = LocalPlayerDataHolder.SCHEDULED_EXECUTOR_SERVICE.scheduleAtFixedRate(
                () -> fire(next), 0L, interval, TimeUnit.MILLISECONDS);
    }

    private static void fire(Session current) {
        if (session != current) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean shootDown = ShootKey.SHOOT_KEY.isDown() || controllerShootDown;
        if (player != current.player
                || player == null
                || player.getMainHandItem() != current.stack
                || !InputExtraCheck.isInGame()
                || DualWieldClient.isDualMode(player)
                || current.continuous
                        && (current.chargeData == null
                                || current.chargeData.getChargeType() == ChargeType.AUTO)
                        && !shootDown) {
            stopIfCurrent(current);
            return;
        }
        if (!current.continuous && current.pendingShots.get() <= 0) {
            stopIfCurrent(current);
            return;
        }
        if (!current.chargeReady) {
            if (current.continuous) {
                stopIfCurrent(current);
            }
            return;
        }

        if (current.cooldownDeadlineNanos != 0L && System.nanoTime() > current.cooldownDeadlineNanos) {
            stopIfCurrent(current);
            return;
        }
        if (System.nanoTime() < current.retryAfterNanos) {
            return;
        }

        CustomFireModeManager.activateFor(current.stack);
        GunTaczFixesData.CustomFireModeConfig customMode = CustomFireModeManager.active();
        if (current.brainyRelease
                && (customMode == null || !"brainy".equalsIgnoreCase(customMode.type))) {
            CustomFireModeManager.resetActive();
            stopIfCurrent(current);
            return;
        }
        if (current.brainyRelease) {
            BrainyShotContext.beginReleaseShot();
        }
        try {
            IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
            if (current.brainyRelease && !operator.getDataHolder().isShootRecorded) {
                return;
            }
            ShootResult result = operator.shoot();
            if (result == ShootResult.SUCCESS) {
                ControllableCompat.onGunShoot(current.stack, current.fireMode);
                if (current.continuous) {
                    current.chargeReady = isChargeReadyAfterShot(current, operator, shootDown);
                    if (!current.chargeReady) {
                        stopIfCurrent(current);
                    }
                } else {
                    current.cooldownDeadlineNanos = 0L;
                    triggerModeLastSuccess = true;
                    if (current.pendingShots.decrementAndGet() <= 0) {
                        stopIfCurrent(current);
                    }
                }
            } else if (!current.continuous) {
                if (current.brainyRelease || result != ShootResult.COOL_DOWN) {
                    stopIfCurrent(current);
                } else if (current.cooldownDeadlineNanos == 0L) {
                    // 仅等待一个射击间隔和一刻同步余量，防止长期受阻的点击在解除后补射。
                    current.cooldownDeadlineNanos = System.nanoTime()
                            + TimeUnit.MILLISECONDS.toNanos(current.interval + 50L);
                }
            } else if (result != ShootResult.COOL_DOWN) {
                current.retryAfterNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(50L);
            }
        } finally {
            CustomFireModeManager.resetActive();
            BrainyShotContext.clear();
        }
    }

    private static boolean isChargeReadyAfterShot(
            Session current, IClientPlayerGunOperator operator, boolean shootDown) {
        if (current.chargeData == null) {
            return shootDown;
        }
        float chargeProgress = operator.getChargeProgress();
        return switch (current.chargeData.getChargeType()) {
            case AUTO -> shootDown && chargeProgress >= current.chargeData.getMaxCharge();
            case HOLD -> !shootDown && chargeProgress >= current.chargeData.getFireThreshold();
            case DELAY -> (shootDown || chargeProgress > 0.0F)
                    && chargeProgress >= current.chargeData.getMaxCharge();
        };
    }

    private static synchronized void stopIfCurrent(Session current) {
        if (session == current) {
            stop();
        }
    }

    private static synchronized void stopNonBrainySession() {
        if (session != null && !session.brainyRelease) {
            stop();
        }
    }

    private static synchronized void stop() {
        Session previous = session;
        session = null;
        if (previous != null && previous.future != null) {
            previous.future.cancel(false);
        }
    }

    private static final class Session {
        private final LocalPlayer player;
        private final ItemStack stack;
        private final ChargeData chargeData;
        private final FireMode fireMode;
        private final long interval;
        private final boolean continuous;
        private final boolean brainyRelease;
        private final AtomicInteger pendingShots;
        private volatile boolean chargeReady;
        private volatile long retryAfterNanos;
        private long cooldownDeadlineNanos;
        private ScheduledFuture<?> future;

        private Session(
                LocalPlayer player,
                ItemStack stack,
                ChargeData chargeData,
                FireMode fireMode,
                long interval,
                boolean continuous,
                boolean chargeReady,
                int pendingShots,
                boolean brainyRelease) {
            this.player = player;
            this.stack = stack;
            this.chargeData = chargeData;
            this.fireMode = fireMode;
            this.interval = interval;
            this.continuous = continuous;
            this.brainyRelease = brainyRelease;
            this.chargeReady = chargeReady;
            this.pendingShots = new AtomicInteger(pendingShots);
        }
    }
}

