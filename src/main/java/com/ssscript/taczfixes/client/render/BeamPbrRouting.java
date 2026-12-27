package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.ssscript.taczfixes.common.config.Config;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** 镭射光束接入 PBR 泛光的公共路由: TaCZ 原版与 Arcana 高级光束共用。 */
public final class BeamPbrRouting {
    private static RenderType entityBeamType;
    private static boolean entityBeamResolved;
    private static MultiBufferSource.BufferSource scopedBeams;

    private BeamPbrRouting() {
    }

    public static boolean enabled() {
        return PbrBloom.directBloom() && Config.PBR_BLOOM_LASER.get();
    }

    public static boolean capturePackBeam() {
        return ShaderPackGunEffects.capturesBloom() && Config.PBR_BLOOM_LASER.get();
    }

    public static VertexConsumer buffer(MultiBufferSource source, RenderType original) {
        if (capturePackBeam()) {
            // Keep the pack's own laser draw and mirror only its vertex stream for bloom.
            return VertexMultiConsumer.create(source.getBuffer(original), ShaderPackGunEffects.captureBeam());
        }
        if (!enabled()) {
            return source.getBuffer(original);
        }
        RenderType entityType = entityBeamType();
        if (entityType == null) {
            return source.getBuffer(original);
        }
        // 镭射光束是自发光内容: 标记本帧需要泛光链路。
        PbrRenderer.markEmissionSource();
        if (deferScopedBeam()) {
            if (scopedBeams == null) {
                scopedBeams = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
            }
            source = scopedBeams;
        }
        return new BeamEntityVertexConsumer(source.getBuffer(PbrRenderer.resolve(entityType)));
    }

    public static boolean deferScopedBeam() {
        return PbrRenderer.isHandGeometry() && PbrBloom.pureScopeAiming();
    }

    public static void drawScopedBeams() {
        if (scopedBeams != null) {
            scopedBeams.endBatch();
        }
    }

    static boolean isBeamType(RenderType type) {
        return type == entityBeamType();
    }

    private static RenderType entityBeamType() {
        if (!entityBeamResolved) {
            entityBeamResolved = true;
            try {
                var field = Class.forName("com.tacz.guns.client.model.functional.BeamRenderer$LaserBeamRenderState")
                        .getDeclaredField("LASER_BEAM_ENTITY");
                field.setAccessible(true);
                entityBeamType = (RenderType) field.get(null);
            } catch (ReflectiveOperationException | RuntimeException e) {
                entityBeamType = null;
            }
        }
        return entityBeamType;
    }
}
