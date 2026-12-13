package com.ssscript.taczfixes.client.mixin.compat.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.common.compat.ysm.YsmCompatibilityDiagnostics;
import com.ssscript.taczfixes.common.compat.ysm.YsmDualWieldCompat;
import com.ssscript.taczfixes.common.compat.ysm.YsmGripPoseAdapter;
import com.ssscript.taczfixes.common.network.ServerMessageOffhandActionResult;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"com.elfmcys.yesstevemodel.OOoo0o0oO000ooO0Oo00OoOo"}, remap = false)
public abstract class MixinYsmLivingRendererPose {
    @Inject(method = {"Oo0Oo0o00O00Oo0OOoOOoooo(Lcom/elfmcys/yesstevemodel/o0O0oOooOo0OoOo0oOo00O00;Lnet/minecraft/resources/ResourceLocation;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"}, at = {@At("HEAD")}, require = 0, remap = false)
    private void taczDualWield$restorePreviousTracking(@Coerce Object animatable, ResourceLocation textureOverride,
                                                       float entityYaw, float partialTick, PoseStack poseStack,
                                                       MultiBufferSource buffer, int packedLight,
                                                       CallbackInfo callbackInfo) {
        YsmGripPoseAdapter.endTracking(animatable);
    }

    @Inject(method = {"Oo0Oo0o00O00Oo0OOoOOoooo(Lcom/elfmcys/yesstevemodel/o0O0oOooOo0OoOo0oOo00O00;Lnet/minecraft/resources/ResourceLocation;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"}, at = {@At(value = "INVOKE_ASSIGN", target = "Lcom/elfmcys/yesstevemodel/o0O0oOooOo0OoOo0oOo00O00;o0OOooo0o0OO00OoOOOo0o0O(F)Lcom/elfmcys/yesstevemodel/OO00O0o0OooOOOo00OO00o00;", ordinal = ServerMessageOffhandActionResult.ACTION_SHOOT, remap = false)}, require = ServerMessageOffhandActionResult.ACTION_SHOOT, remap = false)
    private void taczDualWield$mirrorLivingPoseBeforeMesh(@Coerce Object animatable, ResourceLocation textureOverride, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo callbackInfo) throws ReflectiveOperationException, IllegalArgumentException {
        if (YsmDualWieldCompat.mirrorFinalPose(animatable) != null) {
            YsmCompatibilityDiagnostics.markPreMeshPoseHook();
        }
        YsmDualWieldCompat.applyThirdPersonTracking(animatable);
    }

    @Inject(method = {"Oo0Oo0o00O00Oo0OOoOOoooo(Lcom/elfmcys/yesstevemodel/o0O0oOooOo0OoOo0oOo00O00;Lnet/minecraft/resources/ResourceLocation;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"}, at = {@At("RETURN")}, require = 0, remap = false)
    private void taczDualWield$restoreTracking(@Coerce Object animatable, ResourceLocation textureOverride,
                                               float entityYaw, float partialTick, PoseStack poseStack,
                                               MultiBufferSource buffer, int packedLight,
                                               CallbackInfo callbackInfo) {
        YsmGripPoseAdapter.endTracking(animatable);
    }
}
