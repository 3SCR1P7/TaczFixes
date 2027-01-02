package com.ssscript.taczfixes.client.mixin.shader;

import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(ShaderInstance.class)
public interface ShaderSamplerAccessor {
    @Accessor("samplerNames")
    List<String> taczfixes$samplerNames();

    @Accessor("samplerMap")
    Map<String, Object> taczfixes$samplerMap();
}
