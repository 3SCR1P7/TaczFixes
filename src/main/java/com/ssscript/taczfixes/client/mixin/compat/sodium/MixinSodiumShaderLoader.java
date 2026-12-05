package com.ssscript.taczfixes.client.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.client.render.LightManager;
import com.ssscript.taczfixes.client.render.ShaderSourceValidator;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderConstants;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderParser;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderType;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Sodium(1.21.1)地形着色器注入彩色光。
 * 注入是"尽力而为": 注入后先试编译, 不通过就原样放回, 不会把渲染管线改崩。
 */
@Mixin(value = ShaderLoader.class, remap = false)
public abstract class MixinSodiumShaderLoader {

    @ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gl/shader/ShaderParser;parseShader(Ljava/lang/String;Lnet/caffeinemc/mods/sodium/client/gl/shader/ShaderConstants;)Lnet/caffeinemc/mods/sodium/client/gl/shader/ShaderParser$ParsedShader;"),
            remap = false)
    private static ShaderParser.ParsedShader taczfixes$injectColoredLight(ShaderParser.ParsedShader shader,
                                                                         ShaderType type, ResourceLocation name,
                                                                         ShaderConstants constants) {
        if (type != ShaderType.VERTEX || name == null || !name.getPath().contains("block_layer_opaque")) {
            return shader;
        }

        String source = shader.src();
        String injected;
        try {
            injected = LightManager.sodiumVVSHInjection(source);
        } catch (Throwable t) {
            TaczFixesMod.LOGGER.debug("Could not inject colored light into sodium shader {}", name, t);
            return shader;
        }
        if (injected == null || injected.equals(source)) {
            return shader;
        }
        if (ShaderSourceValidator.compiles(GL20.GL_VERTEX_SHADER, List.of(injected))) {
            return new ShaderParser.ParsedShader(injected, shader.includeIds());
        }
        TaczFixesMod.LOGGER.debug("Discarding colored light injection for sodium shader {} because the driver rejected it", name);
        return shader;
    }
}
