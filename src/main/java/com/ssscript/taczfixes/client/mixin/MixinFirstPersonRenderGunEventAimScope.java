package com.ssscript.taczfixes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.ssscript.taczfixes.client.render.PbrRenderer;
import com.ssscript.taczfixes.client.util.refit.CustomSlotAimMatrix;
import com.ssscript.taczfixes.client.util.refit.ScopeSwitchState;
import com.ssscript.taczfixes.common.data.GunPosAlterManager;
import com.ssscript.taczfixes.common.util.AttachmentGroupOffsetHelper;
import com.ssscript.taczfixes.common.util.PosAlterStorage;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** group_offset 平移了瞄具的渲染位置, 必须同步计入开镜瞄准定位(否则镜片中心与瞄准点错位)。 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(targets = "com.tacz.guns.client.event.FirstPersonRenderGunEvent", remap = false)
public class MixinFirstPersonRenderGunEventAimScope {

    /** 镜内视图模型/缩放使用当前自定义槽瞄具, 挂载偏移保持原生槽。 */
    @WrapOperation(method = "applyFirstPersonPositioningTransform",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/TimelessAPI;getClientAttachmentIndex(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;"),
            remap = false)
    private static Optional<com.tacz.guns.client.resource.index.ClientAttachmentIndex> taczfixes$activeScopeIndex(
            ResourceLocation id, Operation<Optional<com.tacz.guns.client.resource.index.ClientAttachmentIndex>> original,
            @Local(argsOnly = true) ItemStack gunStack) {
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null || ScopeSwitchState.getActiveSlot(gunStack) == null) return original.call(id);
        ResourceLocation activeId = ScopeSwitchState.attachmentId(gun, gunStack, AttachmentType.SCOPE);
        if (activeId == null || com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(activeId)) return original.call(id);
        return com.tacz.guns.api.TimelessAPI.getClientAttachmentIndex(activeId);
    }

    /**
     * 原生槽为空时, 开镜定位仍要走 scope 挂载路径(标准槽瞄具的定位方式), 而不是机瞄路径。
     * 纯 sight 与组合镜的 sight 视图同样适用: 否则枪身按机瞄姿态定位, 自定义槽瞄具的
     * 瞄准点与相机位置会与标准槽安装时不一致。
     * 枪械模型没有 scope_pos 挂载点时保持原行为, 避免把开镜定位退化成默认物品姿态。
     */
    @WrapOperation(method = "applyFirstPersonPositioningTransform",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/item/IGun;getAttachmentId(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/api/item/attachment/AttachmentType;)Lnet/minecraft/resources/ResourceLocation;"),
            remap = false)
    private static ResourceLocation taczfixes$emptyNativeScopeId(IGun gun, ItemStack stack, AttachmentType type,
                                                                 Operation<ResourceLocation> original,
                                                                 @Local(argsOnly = true) com.tacz.guns.client.model.BedrockGunModel model) {
        ResourceLocation value = original.call(gun, stack, type);
        if (type == AttachmentType.SCOPE
                && com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(value)
                && model != null && model.getScopePosPath() != null) {
            ResourceLocation custom = ScopeSwitchState.activeCustomOpticId(stack);
            if (custom != null) {
                return custom;
            }
        }
        return value;
    }

    @WrapOperation(method = "applyFirstPersonPositioningTransform",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/item/IGun;getAttachmentTag(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/api/item/attachment/AttachmentType;)Lnet/minecraft/nbt/CompoundTag;"),
            remap = false)
    private static CompoundTag taczfixes$activeScopeTag(IGun gun, ItemStack stack, AttachmentType type,
                                                        Operation<CompoundTag> original) {
        return type == AttachmentType.SCOPE ? ScopeSwitchState.attachmentTag(gun, stack, type) : original.call(gun, stack, type);
    }

    /** 瞄准定位矩阵由 getScopeMountOffset(...)->getPositioningNodeInverse(path, mountOffset, view) 生成;
     *  mountOffset 以 (-x/16, y/16, -z/16) 平移写入矩阵, 故补入渲染端等值位移需要 (gx, -gy, gz)。 */
    @WrapOperation(method = "applyFirstPersonPositioningTransform",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/client/event/FirstPersonRenderGunEvent;getScopeMountOffset(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Ljava/util/Optional;)Lorg/joml/Vector3f;"),
            require = 0, remap = false)
    private static Vector3f taczfixes$aimWithGroupOffset(ItemStack gunStack, ResourceLocation scopeId, Optional variant,
                                                         Operation<Vector3f> original) {
        Vector3f base = original.call(gunStack, scopeId, variant);
        if (gunStack == null || gunStack.isEmpty()) return base;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return base;
        float[] sum = taczfixes$sumOffsets(gun, gunStack, AttachmentType.SCOPE.name().toLowerCase(Locale.ROOT));
        float x = sum == null ? 0.0F : sum[0];
        float y = sum == null ? 0.0F : sum[1];
        float z = sum == null ? 0.0F : sum[2];
        float posAlterZ = GunPosAlterManager.isEnabled(gunStack, "scope")
                ? PosAlterStorage.get(gunStack, "scope") : 0.0F;
        if (x == 0.0F && y == 0.0F && z == 0.0F && posAlterZ == 0.0F) return base;
        Vector3f v = base == null ? new Vector3f() : base;
        v.x += x;
        v.y -= y;
        v.z += z + posAlterZ;
        return v;
    }

    /** 在 TaCZ 和自定义槽的切镜插值前，确定机瞄的最终位置。 */
    @WrapOperation(method = "applyFirstPersonPositioningTransform",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/client/event/FirstPersonRenderGunEvent;getPositioningNodeInverse(Ljava/util/List;Lorg/joml/Vector3f;I)Lorg/joml/Matrix4f;"),
            require = 0, remap = false)
    private static Matrix4f taczfixes$ironViewOffset(List<BedrockPart> path, Vector3f mountOffset, int mountIndex,
                                                     Operation<Matrix4f> original,
                                                     @Local(argsOnly = true) ItemStack gunStack,
                                                     @Local(argsOnly = true) com.tacz.guns.client.model.BedrockGunModel model) {
        Matrix4f matrix = original.call(path, mountOffset, mountIndex);
        // 瞄具也可能没有挂载偏移。只有机瞄直接使用模型缓存的 iron_view 路径。
        if (path != null && !path.isEmpty() && path == model.getIronSightPath()) {
            IGun gun = IGun.getIGunOrNull(gunStack);
            if (gun != null) {
                float[] sum = taczfixes$sumOffsets(gun, gunStack, "iron_view");
                if (sum != null) matrix.translateLocal(-sum[0] / 16f, -sum[1] / 16f, -sum[2] / 16f);
                PbrRenderer.adjustIronView(model, gunStack, matrix);
            }
        }
        Matrix4f custom = CustomSlotAimMatrix.applyToPositioningMatrix(model, gunStack, matrix);
        return custom != null ? custom : matrix;
    }

    @Unique
    private static float[] taczfixes$sumOffsets(IGun gun, ItemStack gunStack, String group) {
        EnumMap<AttachmentType, ItemStack> attachments = new EnumMap<>(AttachmentType.class);
        for (AttachmentType type : AttachmentType.values()) {
            ItemStack attachment = gun.getAttachment(gunStack, type);
            if (attachment != null && !attachment.isEmpty()) {
                attachments.put(type, attachment);
            }
        }
        return AttachmentGroupOffsetHelper.sumOffsets(attachments, group);
    }
}
