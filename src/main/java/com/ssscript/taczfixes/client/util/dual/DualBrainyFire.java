package com.ssscript.taczfixes.client.util.dual;

import com.ssscript.taczfixes.common.data.CustomFireModeManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.util.BrainyShotContext;
import com.ssscript.taczfixes.common.util.DualWieldStackId;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import java.util.UUID;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 双持下的 brainy 自定义开火模式。
 *
 * <p>brainy 的定义是"按下和松开开火键时各开火一次": 按下那一发由常规每 tick 开火流程打出
 * (与半自动一致), 松开那一发单持时由 {@link com.ssscript.taczfixes.client.util.HighRateAutoFire}
 * 的补射会话实现。该会话在双持下会直接停摆(开火输入改由 {@link DualWieldClient} 的 tick 处理),
 * 于是双持时 brainy 只剩普通半自动, 松手不再补枪。</p>
 *
 * <p>这里随 {@link DualWieldClient} 每 tick 汇报的双手开火键状态捕捉"按下 -&gt; 松开"边沿,
 * 用与单持相同的 {@link BrainyShotContext} 放行这次补射的冷却: 主手走 operator.shoot(),
 * 副手走副手开火通道。两只手各自独立判定, 单臂瞄准/聚焦瞄准切换时由
 * {@link DualWieldClient} 调 {@link #reset()} 清空边沿, 避免换输入时误打一枪。</p>
 */
public final class DualBrainyFire {
    /** 两次 tick 汇报间隔超过它说明中间有断档(界面/换枪/卡顿), 不再补松手那一枪。 */
    private static final long TICK_STALE_MS = 200L;
    /** 松手补射允许的重试窗口: 覆盖主手 isShootRecorded 的瞬时未就绪与副手在途开火。 */
    private static final long RETRY_WINDOW_MS = 150L;

    private static boolean mainDown;
    private static boolean offhandDown;
    private static ItemStack mainStack = ItemStack.EMPTY;
    private static ItemStack offhandStack = ItemStack.EMPTY;
    private static long lastTickAtMillis = -1L;
    private static ReleaseShot mainRelease;
    private static ReleaseShot offhandRelease;

    private DualBrainyFire() {
    }

    /** 由 {@link DualWieldClient} 每个客户端 tick 汇报双手开火键状态(该手本 tick 实际生效的开火输入)。 */
    public static void onDualTick(LocalPlayer player, ItemStack mainGun, ItemStack offhandGun,
                                  boolean mainShootDown, boolean offhandShootDown) {
        if (player == null || !DualWieldClient.isDualMode(player)) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        boolean stale = lastTickAtMillis < 0L || now - lastTickAtMillis > TICK_STALE_MS;
        lastTickAtMillis = now;

        ItemStack liveMain = player.getMainHandItem();
        ItemStack liveOffhand = player.getOffhandItem();
        if (trackHand(true, liveMain, mainShootDown, stale) && isBrainy(liveMain)) {
            mainRelease = new ReleaseShot(liveMain, now + RETRY_WINDOW_MS);
        }
        if (trackHand(false, liveOffhand, offhandShootDown, stale) && isBrainy(liveOffhand)) {
            offhandRelease = new ReleaseShot(liveOffhand, now + RETRY_WINDOW_MS);
        }

        mainRelease = updateRelease(mainRelease, true, player, now);
        offhandRelease = updateRelease(offhandRelease, false, player, now);
    }

    /** 双持被打断(界面/换枪/退出双持/切换聚焦瞄准)时清空边沿与待补射状态。 */
    public static void reset() {
        mainDown = false;
        offhandDown = false;
        mainStack = ItemStack.EMPTY;
        offhandStack = ItemStack.EMPTY;
        mainRelease = null;
        offhandRelease = null;
        lastTickAtMillis = -1L;
    }

    /** 记录本 tick 开火键状态; 返回本 tick 是否发生了真实的"按下 -&gt; 松开"。 */
    private static boolean trackHand(boolean main, ItemStack live, boolean downNow, boolean stale) {
        boolean wasDown = main ? mainDown : offhandDown;
        ItemStack previous = main ? mainStack : offhandStack;
        boolean released = wasDown && !downNow && !stale && sameStack(previous, live);
        if (main) {
            mainDown = downNow;
            mainStack = live;
        } else {
            offhandDown = downNow;
            offhandStack = live;
        }
        return released;
    }

    private static ReleaseShot updateRelease(ReleaseShot release, boolean main, LocalPlayer player, long now) {
        if (release == null) {
            return null;
        }
        ItemStack live = main ? player.getMainHandItem() : player.getOffhandItem();
        if (now > release.deadline || !sameStack(release.stack, live)) {
            return null;
        }
        return fire(release, main, player) ? null : release;
    }

    private static boolean fire(ReleaseShot release, boolean main, LocalPlayer player) {
        return main ? fireMain(player, release.stack) : fireOffhand(player, release.stack);
    }

    /** 主手松手补射: 与单持一致的 operator.shoot(), 由 BrainyShotContext 放行本次冷却。返回是否结束等待。 */
    private static boolean fireMain(LocalPlayer player, ItemStack stack) {
        ItemStack live = player.getMainHandItem();
        if (!sameStack(stack, live) || !isBrainy(live)) {
            return true;
        }
        CustomFireModeManager.activateFor(live);
        BrainyShotContext.beginReleaseShot();
        try {
            ShootResult result = IClientPlayerGunOperator.fromLocalPlayer(player).shoot();
            if (result == ShootResult.SUCCESS) {
                DualWieldClient.applyMainHandShotEffects();
                return true;
            }
            // COOL_DOWN 只可能来自 TaCZ 的 isShootRecorded 瞬时状态, 下一 tick 再补。
            return result != ShootResult.COOL_DOWN;
        } finally {
            CustomFireModeManager.resetActive();
            BrainyShotContext.clear();
        }
    }

    /** 副手松手补射: 走副手开火通道(服务端按 BrainyShotContext 放行冷却)。返回是否结束等待。 */
    private static boolean fireOffhand(LocalPlayer player, ItemStack stack) {
        ItemStack live = player.getOffhandItem();
        if (!sameStack(stack, live) || !isBrainy(live)) {
            return true;
        }
        // 副手开火是"调度 -> 发包"两段式, 上一次还在途时等下一 tick, 避免丢掉松手这一枪。
        if (DualWieldClient.isOffhandShotPending()) {
            return false;
        }
        DualWieldClient.releaseShootOffhand(player, live);
        return true;
    }

    private static boolean isBrainy(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        GunTaczFixesData.CustomFireModeConfig mode = CustomFireModeManager.modeFor(stack);
        return mode != null && "brainy".equalsIgnoreCase(mode.type);
    }

    private static boolean sameStack(ItemStack previous, ItemStack live) {
        if (previous == live) {
            return true;
        }
        if (previous == null || live == null || previous.isEmpty() || live.isEmpty()) {
            return false;
        }
        UUID previousId = DualWieldStackId.get(previous);
        UUID liveId = DualWieldStackId.get(live);
        return previousId != null && previousId.equals(liveId);
    }

    private static final class ReleaseShot {
        private final ItemStack stack;
        private final long deadline;

        private ReleaseShot(ItemStack stack, long deadline) {
            this.stack = stack;
            this.deadline = deadline;
        }
    }
}
