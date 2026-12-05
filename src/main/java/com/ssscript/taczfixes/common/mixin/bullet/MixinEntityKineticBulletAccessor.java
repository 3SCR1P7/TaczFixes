package com.ssscript.taczfixes.common.mixin.bullet;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityKineticBullet.class)
public interface MixinEntityKineticBulletAccessor {
    @Accessor(value = "shotDamageMultiplier", remap = false)
    float taczfixes$getShotDamageMultiplier();

    @Accessor(value = "ammoId", remap = false)
    void taczfixes$setAmmoId(ResourceLocation ammoId);

    @Accessor(value = "gunId", remap = false)
    ResourceLocation taczfixes$getGunId();
}
