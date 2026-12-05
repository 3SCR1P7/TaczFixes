package com.ssscript.taczfixes.client.util.refit;

import com.ssscript.taczfixes.common.data.CustomSlotDefinition;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.ItemNbt;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.util.math.MathUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 自定义槽瞄具的瞄准定位矩阵。
 *
 * <p>不再在渲染末尾压入自己的位移/角度, 而是把"标准挂载点视图帧 → 自定义槽视图帧"的刚体修正
 * 直接折叠进 TaCZ 的瞄准定位矩阵。这样开镜位移、开镜进度、组合瞄具切换视图的旋转+位移全部由
 * TaCZ 自己的 {@code FirstPersonRenderGunEvent} 逻辑(含 {@code SWITCH_VIEW_DYNAMICS})驱动。</p>
 *
 * <p>TaCZ 原生只给"同一个瞄具内切视图"做动画, 切换自定义槽(=换挂载点)没有原生动画, 所以
 * 槽位切换用 TaCZ 同一套做法补间: 锁存切换前的修正矩阵, 二阶弹簧推进进度, 再用
 * {@code MathUtil.applyMatrixLerp}(平移线性 + 相对四元数 slerp)混合。</p>
 *
 * <p>修正矩阵由两侧视图帧的完整矩阵得到 {@code C = Φ_std · Φ_act⁻¹}(旋转与平移一起),
 * 因此挂载节点的朝向决定瞄具朝向, 不再需要自定义槽的 {@code angle} 字段。</p>
 */
public final class CustomSlotAimMatrix {
    /** 与 TaCZ SwitchView 相同的二阶弹簧参数(f=0.35, z=1.2, r=0.3)。 */
    private static final float SPRING_K1 = (float) (1.2d / (Math.PI * 0.35d));
    private static final float SPRING_K2 = (float) (1.0d / ((Math.PI * 2d) * 0.35d * (Math.PI * 2d) * 0.35d));
    private static final float SPRING_K3 = (float) (0.3d * 1.2d / ((Math.PI * 2d) * 0.35d));
    /** TaCZ 的弹簧线程每 ~6ms 推进一个 0.05s 仿真步; 这里按渲染帧真实时间折算成相同推进速度。 */
    private static final float SPRING_SIM_STEP = 0.05f;
    private static final float SPRING_SIM_STEPS_PER_SECOND = SPRING_SIM_STEP / 0.006f;

    private static final SwitchSpring SWITCH_SPRING = new SwitchSpring();
    private static final Map<ResourceLocation, Optional<Vector3f>> ADAPTER_OFFSET_CACHE = new HashMap<>();
    private static long lastFrameNanos = 0L;
    private static String lastTargetKey;
    private static Matrix4f switchingFrom;
    private static Matrix4f lastBlended;
    private static ItemStack stdScopeCacheGun;
    private static int stdScopeCacheHash;
    private static ItemStack stdScopeCache;

    private CustomSlotAimMatrix() {
    }

    /** 世界/枪械状态整体变化时清空切换状态。 */
    public static void reset() {
        lastTargetKey = null;
        switchingFrom = null;
        lastBlended = null;
        SWITCH_SPRING.reset(0f);
        lastFrameNanos = 0L;
    }

    /**
     * 返回折叠了自定义槽修正的瞄准定位矩阵; 返回 null 表示当前不需要修正(无激活自定义瞄具槽且无切换残留)。
     * {@code taCzMatrix} 是 TaCZ 自己算出的标准挂载点定位矩阵。
     */
    public static Matrix4f applyToPositioningMatrix(BedrockGunModel model, ItemStack gun, Matrix4f taCzMatrix) {
        if (model == null || taCzMatrix == null || gun == null || gun.isEmpty()) {
            return null;
        }
        String active = ScopeSwitchState.getActiveSlot(gun);
        ItemStack actItem = ItemStack.EMPTY;
        float slotOffset = 0f;
        Matrix4f targetCorrection = null;
        if (active != null && !active.isEmpty()) {
            actItem = CustomSlotStorage.get(gun, active);
            if (actItem != null && !actItem.isEmpty()) {
                CustomSlotDefinition def = CustomSlotManager.getSlots(gun).get(active);
                if (def != null && def.type != null && "scope".equalsIgnoreCase(def.type)) {
                    slotOffset = def.offset;
                }
                targetCorrection = computeCorrection(model, gun, active, actItem, slotOffset);
            }
        }
        if (targetCorrection == null && lastBlended == null) {
            // 从未使用过自定义槽瞄具: 完全走 TaCZ 原生逻辑, 零开销。
            return null;
        }
        // 先折叠成"最终瞄准矩阵", 切换槽时对最终矩阵整体补间: 这样 camera 的 X/Y/Z
        // (包括沿视轴的 Z 距离、镜片眼距等) 一起平滑过渡, 而不只是挂载点的相对偏移。
        Matrix4f conjugated = new Matrix4f();
        if (targetCorrection != null) {
            conjugated.translate(0f, -1.5f, 0f);
            conjugated.mul(targetCorrection);
            conjugated.translate(0f, 1.5f, 0f);
        }
        Matrix4f targetFull = new Matrix4f(taCzMatrix).mul(conjugated);
        String targetKey = targetKey(gun, active, actItem, slotOffset);
        if (!targetKey.equals(lastTargetKey)) {
            boolean firstTarget = lastBlended == null;
            // TaCZ 的做法: 切换时锁存当前(混合中)的矩阵作为起点; 首次直接到位。
            switchingFrom = firstTarget ? null : new Matrix4f(lastBlended);
            lastTargetKey = targetKey;
            SWITCH_SPRING.reset(firstTarget ? 1f : 0f);
        }
        float switching = SWITCH_SPRING.update(1f, frameDeltaSeconds());
        switching = Math.max(0f, Math.min(switching, 1f));
        Matrix4f blended;
        if (switchingFrom != null && switching < 1f) {
            // 与 TaCZ 的调用形式一致: result 先为目标, 再按 (1 - 进度) 从目标插回旧矩阵。
            blended = new Matrix4f(targetFull);
            MathUtil.applyMatrixLerp(targetFull, switchingFrom, blended, 1f - switching);
        } else {
            blended = targetFull;
        }
        lastBlended = new Matrix4f(blended);
        if (targetCorrection == null && (switchingFrom == null || switching >= 1f)) {
            // 已切回原生瞄具/机瞄且补间结束: 交还给 TaCZ 原生矩阵。
            return null;
        }
        return blended;
    }

    /** 标准挂载点视图帧 → 自定义槽视图帧 的刚体修正(固定第 1 个视图节点, 与当前 ZoomNumber 无关)。 */
    private static Matrix4f computeCorrection(BedrockGunModel model, ItemStack gun, String active,
                                               ItemStack actItem, float slotOffset) {
        List<BedrockPart> scopePosPath = model.getScopePosPath();
        if (scopePosPath == null || scopePosPath.isEmpty()) {
            return null;
        }
        BedrockPart stdNode = scopePosPath.get(scopePosPath.size() - 1);
        CustomSlotManager.SlotEntry activeEntry = CustomSlotManager.getEntry(gun, active);
        BedrockPart actNode = activeEntry == null ? null : CustomSlotMount.nodeFor(model, activeEntry, active);
        if (stdNode == null || actNode == null) {
            return null;
        }
        ItemStack stdItem = readStandardScope(gun);
        ItemStack nativeScopeItem = stdItem.isEmpty() ? actItem : stdItem;
        Vector3f stdAdapterOffset = standardScopeAdapterOffset(gun, nativeScopeItem);
        Vector3f actAdapterOffset = activeSlotAdapterOffset(gun, actItem, active);
        // 固定取第 1 个视图节点: 瞄具自身的视图路径在两侧相消, 修正矩阵与当前 ZoomNumber 无关;
        // 组合瞄具切视图的旋转+位移由 TaCZ 的瞄准定位矩阵自己插值, 这里不能跟着变。
        Matrix4f stdFrame = slotFrame(stdNode, actItem, gun, stdAdapterOffset, null, false, 0);
        Matrix4f actFrame = slotFrame(actNode, actItem, gun, actAdapterOffset,
                CustomSlotMount.sourceChain(model, gun, activeEntry),
                activeEntry != null && !activeEntry.source().isEmpty(), 0);
        Matrix4f correction = new Matrix4f(stdFrame).mul(new Matrix4f(actFrame).invert());
        if (slotOffset != 0f) {
            // 保留原有的槽位 offset(沿视图轴微调); angle 已弃用, 朝向由挂载节点决定。
            Matrix4f offsetMatrix = new Matrix4f();
            offsetMatrix.translate(0f, 0f, -slotOffset);
            offsetMatrix.mul(correction);
            correction = offsetMatrix;
        }
        return correction;
    }

    private static String targetKey(ItemStack gun, String active, ItemStack actItem, float slotOffset) {
        com.tacz.guns.api.item.IGun igun = com.tacz.guns.api.item.IGun.getIGunOrNull(gun);
        ResourceLocation gunId = igun == null ? null : igun.getGunId(gun);
        ResourceLocation attachmentId = null;
        IAttachment attachment = actItem == null ? null : IAttachment.getIAttachmentOrNull(actItem);
        if (attachment != null) {
            attachmentId = attachment.getAttachmentId(actItem);
        }
        return gunId + "|" + active + "|" + attachmentId + "|" + Math.round(slotOffset * 100f);
    }

    private static float frameDeltaSeconds() {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 1f / 60f : (now - lastFrameNanos) / 1.0e9f;
        lastFrameNanos = now;
        if (!(dt > 0f) || dt > 0.1f) {
            dt = 1f / 60f;
        }
        return dt;
    }

    public static boolean isScopeAttachment(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        IAttachment ia = IAttachment.getIAttachmentOrNull(item);
        if (ia == null) return false;
        return TimelessAPI.getClientAttachmentIndex(ia.getAttachmentId(item))
                .map(ClientAttachmentIndex::isScope).orElse(false);
    }

    public static ItemStack readStandardScope(ItemStack gun) {
        if (gun == null) return ItemStack.EMPTY;
        CompoundTag tag = ItemNbt.get(gun);
        int hash = tag == null ? 0 : tag.hashCode();
        if (gun == stdScopeCacheGun && hash == stdScopeCacheHash) {
            return stdScopeCache;
        }
        ItemStack result = ItemStack.EMPTY;
        if (tag != null) {
            String key = com.tacz.guns.api.item.nbt.GunItemDataAccessor.GUN_ATTACHMENT_BASE + AttachmentType.SCOPE.name();
            if (tag.contains(key, 10)) {
                ItemStack scope = ItemNbt.parseStack(tag.getCompound(key));
                if (!scope.isEmpty()) result = scope;
            }
        }
        stdScopeCacheGun = gun;
        stdScopeCacheHash = hash;
        stdScopeCache = result;
        return result;
    }

    /** 视图帧(位置 + 朝向)的完整矩阵: 挂载链 + 槽位偏移 + 瞄具模型根节点 + 视图节点。 */
    private static Matrix4f slotFrame(BedrockPart slotNode, ItemStack attachmentItem, ItemStack gun,
                                      Vector3f adapterOffset, List<CustomSlotMount.Step> mountChain,
                                      boolean attachmentNode, int viewIndex) {
        List<BedrockPart> chain = new ArrayList<>();
        BedrockPart cur = slotNode;
        while (cur != null) {
            chain.add(cur);
            cur = cur.getParent();
        }
        com.mojang.blaze3d.vertex.PoseStack ps = new com.mojang.blaze3d.vertex.PoseStack();
        CustomSlotMount.applyTransforms(ps, mountChain, gun);
        if (attachmentNode) {
            ps.translate(0.0F, -1.5F, 0.0F);
        }
        for (int i = chain.size() - 1; i >= 0; i--) {
            chain.get(i).translateAndRotateAndScale(ps);
        }
        if (adapterOffset != null) {
            ps.translate(adapterOffset.x / 16.0F, -adapterOffset.y / 16.0F, adapterOffset.z / 16.0F);
        }
        IAttachment attachment = attachmentItem == null ? null : IAttachment.getIAttachmentOrNull(attachmentItem);
        if (attachment != null) {
            TimelessAPI.getClientAttachmentIndex(attachment.getAttachmentId(attachmentItem)).ifPresent(index -> {
                com.tacz.guns.client.model.BedrockAttachmentModel attachmentModel = index.getAttachmentModel();
                if (attachmentModel != null) {
                    applyViewPath(index, attachmentModel, ps, attachmentItem, viewIndex);
                }
            });
        }
        return new Matrix4f(ps.last().pose());
    }

    private static void applyViewPath(ClientAttachmentIndex index, com.tacz.guns.client.model.BedrockAttachmentModel attachmentModel,
                                      com.mojang.blaze3d.vertex.PoseStack ps, ItemStack attachmentItem, int viewIndex) {
        if (attachmentModel == null) return;
        ps.translate(0f, -1.5f, 0f);
        BedrockPart root = attachmentModel.getRootNode();
        if (root != null) root.translateAndRotateAndScale(ps);
        int resolvedView = viewIndex;
        if (resolvedView < 0) {
            resolvedView = 0;
            int[] views = index.getViews();
            if (views != null && views.length > 0 && ItemNbt.get(attachmentItem) != null) {
                int zoom = com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor.getZoomNumberFromTag(ItemNbt.get(attachmentItem));
                resolvedView = views[zoom % views.length] - 1;
                if (resolvedView < 0) resolvedView = 0;
            }
        }
        List<BedrockPart> view = attachmentModel.getScopeViewPath(resolvedView);
        if (view == null) return;
        for (BedrockPart part : view) {
            if (part != null) part.translateAndRotateAndScale(ps);
        }
    }

    private static Vector3f activeSlotAdapterOffset(ItemStack gun, ItemStack actItem, String activeSlot) {
        if (actItem == null || actItem.isEmpty()) return null;
        IAttachment ia = IAttachment.getIAttachmentOrNull(actItem);
        if (ia == null) return null;
        ResourceLocation attachmentId = ia.getAttachmentId(actItem);
        ResourceLocation adapterId = CustomSlotStorage.getAdapter(gun, activeSlot);
        if (adapterId == null) return null;
        if (!TimelessAPI.getCommonSlotAdapterIndex(adapterId)
                .map(idx -> idx.allowsAttachment(attachmentId)).orElse(false)) {
            return null;
        }
        return ADAPTER_OFFSET_CACHE.computeIfAbsent(adapterId, id ->
                TimelessAPI.getClientSlotAdapterIndex(id)
                        .map(com.tacz.guns.client.resource.index.ClientSlotAdapterIndex::getMountOffset))
                .orElse(null);
    }

    private static Vector3f standardScopeAdapterOffset(ItemStack gun, ItemStack stdItem) {
        if (gun == null || gun.isEmpty()) return null;
        if (stdItem == null || stdItem.isEmpty()) return null;
        IAttachment ia = IAttachment.getIAttachmentOrNull(stdItem);
        if (ia == null) return null;
        ResourceLocation attachmentId = ia.getAttachmentId(stdItem);
        if (attachmentId == null) return null;
        ResourceLocation adapterId = com.tacz.guns.util.SlotAdapterHelper.getEffectiveSlotAdapter(gun, AttachmentType.SCOPE, attachmentId);
        if (adapterId == null) return null;
        return ADAPTER_OFFSET_CACHE.computeIfAbsent(adapterId, id ->
                TimelessAPI.getClientSlotAdapterIndex(id)
                        .map(com.tacz.guns.client.resource.index.ClientSlotAdapterIndex::getMountOffset))
                .orElse(null);
    }

    /** TaCZ SecondOrderDynamics 的同款二阶弹簧, 支持切换时重置起点并按渲染帧真实时间推进。 */
    private static final class SwitchSpring {
        private float py;
        private float pyd;
        private float px;
        private float target;
        private float accumulator;

        private void reset(float value) {
            py = value;
            px = value;
            target = value;
            pyd = 0f;
            accumulator = 0f;
        }

        private float update(float newTarget, float deltaSeconds) {
            target = newTarget;
            accumulator += deltaSeconds * SPRING_SIM_STEPS_PER_SECOND;
            if (accumulator > 0.5f) {
                accumulator = 0.5f;
            }
            while (accumulator >= SPRING_SIM_STEP) {
                step(SPRING_SIM_STEP);
                accumulator -= SPRING_SIM_STEP;
            }
            return py + 0.05f * pyd;
        }

        private void step(float t) {
            float xd = (target - px) / t;
            float y = py + t * pyd;
            pyd = pyd + t * (px + SPRING_K3 * xd - py - SPRING_K1 * pyd) / SPRING_K2;
            px = target;
            py = y;
        }
    }
}
