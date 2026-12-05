package com.ssscript.taczfixes.client.mixin.model.attachment;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.render.PbrBloom;
import com.ssscript.taczfixes.client.render.PbrRenderer;
import com.ssscript.taczfixes.client.util.refit.ScopeCullHelper;
import com.ssscript.taczfixes.client.util.dual.DualRenderContext;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.compat.ar.ARCompat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = BedrockAttachmentModel.class, remap = false)
public abstract class MixinBedrockAttachmentModelScopeMask {
    @Shadow private ItemStack attachmentItem;
    @Shadow protected List<List<BedrockPart>> divisionNodePaths;
    @Shadow protected List<List<BedrockPart>> ocularNodePaths;
    @Shadow protected List<Boolean> isScopeOcular;
    @Unique private static MultiBufferSource.BufferSource taczfixes$reticleBuffers;

    // This runs after the lens stencil is drawn, including inside the accelerated render callback.
    @Inject(method = "renderOcularAndDivision", at = @At("TAIL"))
    private void taczfixes$captureScopeMask(PoseStack poseStack, ItemDisplayContext displayContext,
                                            RenderType renderType, int light, int overlay, boolean selective,
                                            MultiBufferSource bufferSource, CallbackInfo callback) {
        if (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                && DualRenderContext.getPhase() != DualRenderContext.HandPhase.OFFHAND
                && !ScopeCullHelper.isStandbyOpticPass()) {
            int count = Math.min(ocularNodePaths.size(), divisionNodePaths.size());
            PbrBloom.captureScopeMask(attachmentItem, () -> {
                RenderType pbr = PbrRenderer.resolve(renderType);
                if (count == 0 || !PbrRenderer.isPbrType(pbr)) return;
                if (taczfixes$reticleBuffers == null) {
                    taczfixes$reticleBuffers = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
                }
                var model = (MixinBedrockAttachmentModelScopeSuppress) (Object) this;
                boolean accelerated = ARCompat.shouldAccelerate();
                if (accelerated) ARCompat.disableAcceleration();
                try {
                    for (int i = 0; i < Math.min(count, 127); i++) {
                        List<BedrockPart> path = divisionNodePaths.get(i);
                        if (path.isEmpty() || selective && !isScopeOcular.get(i)) continue;
                        PbrBloom.selectReticle(i);
                        model.taczfixes$renderTempPart(poseStack, displayContext, pbr, light, overlay,
                                path, taczfixes$reticleBuffers);
                        taczfixes$reticleBuffers.endBatch(pbr);
                    }
                } finally {
                    if (accelerated) ARCompat.resetAcceleration();
                }
            });
        }
    }
}
