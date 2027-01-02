package com.ssscript.taczfixes.client.mixin.model;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.tacz.guns.client.model.bedrock.BedrockCubeBox;
import com.tacz.guns.client.model.bedrock.BedrockCubePerFace;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {BedrockCubeBox.class, BedrockCubePerFace.class}, remap = false)
public abstract class MixinBedrockCubeCompile {
    // Keep the original compile loop and vertex calls so surface renderers can
    // still intercept individual faces. Each invocation owns its scratch vectors.
    @WrapOperation(method = "compile", at = @At(value = "NEW", target = "(Lorg/joml/Vector3fc;)Lorg/joml/Vector3f;"))
    private Vector3f taczfixes$reuseNormal(Vector3fc source, Operation<Vector3f> original,
                                           @Share("normal") LocalRef<Vector3f> scratch) {
        Vector3f normal = scratch.get();
        if (normal != null) return normal.set(source);
        normal = original.call(source);
        scratch.set(normal);
        return normal;
    }

    @WrapOperation(method = "compile", at = @At(value = "NEW", target = "(FFFF)Lorg/joml/Vector4f;"))
    private Vector4f taczfixes$reusePosition(float x, float y, float z, float w, Operation<Vector4f> original,
                                             @Share("position") LocalRef<Vector4f> scratch) {
        Vector4f position = scratch.get();
        if (position != null) return position.set(x, y, z, w);
        position = original.call(x, y, z, w);
        scratch.set(position);
        return position;
    }
}
