package com.ssscript.taczfixes.client.mixin.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.ssscript.taczfixes.client.render.GunBarrelHeat;
import com.ssscript.taczfixes.common.compat.ysm.YsmHeldLayerRenderState;
import net.minecraft.client.Minecraft;
import com.ssscript.taczfixes.client.util.dual.DualInspectAnimationFilter;
import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.ssscript.taczfixes.client.util.dual.OffhandDisplayManager;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {BedrockGunModel.class}, remap = false)
public abstract class MixinBedrockGunModelInspect {
    @Inject(method = {"render"}, at = {@At("HEAD")})
    private void dualWield$applyInspectMagazineFollower(PoseStack poseStack, ItemStack gunItem, ItemDisplayContext transformType, RenderType renderType, int light, int overlay, CallbackInfo callback) {
        if (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || transformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            var holder = YsmHeldLayerRenderState.currentEntity();
            if (holder == null) holder = GunBarrelHeat.findRenderHolder(transformType);
            if (holder != Minecraft.getInstance().player) return;
        }
        DualRenderContext.HandPhase phase = DualRenderContext.getPhase();
        if (phase == DualRenderContext.HandPhase.MAIN || (phase == DualRenderContext.HandPhase.OFFHAND && OffhandDisplayManager.isActiveModel((BedrockGunModel) (Object) this))) {
            DualInspectAnimationFilter.applyRuntimeRigidFollowers((BedrockGunModel) (Object) this);
        }
        DualInspectAnimationFilter.applyThirdPersonGripTether((BedrockGunModel) (Object) this, poseStack, transformType);
    }
}
