package com.ssscript.taczfixes.client.mixin.compat.lr;

import net.minecraft.client.renderer.block.model.ItemTransforms;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "me.xjqsh.lrtactical.client.renderer.item.FlashShieldItemRenderer", remap = false)
public interface MixinLrShieldTransforms {
    @Accessor("transforms") ItemTransforms taczfixes$transforms();
    @Accessor("displayOffset") Vector3f taczfixes$displayOffset();
}
