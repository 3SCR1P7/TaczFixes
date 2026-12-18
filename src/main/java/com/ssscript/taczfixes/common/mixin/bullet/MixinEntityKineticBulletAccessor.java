package com.ssscript.taczfixes.common.mixin.bullet;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityKineticBullet.class)
public interface MixinEntityKineticBulletAccessor {
    @Accessor(value = "shotDamageMultiplier", remap = false)
    float taczfixes$getShotDamageMultiplier();

    @Accessor(value = "ammoId", remap = false)
    void taczfixes$setAmmoId(ResourceLocation ammoId);

    @Accessor(value = "gunId", remap = false)
    ResourceLocation taczfixes$getGunId();

    @Invoker(value = "modifyProperty", remap = false)
    <T> T taczfixes$modifyProperty(String id, Class<T> type, T original);

    @Accessor(value = "explosion", remap = false)
    boolean taczfixes$isExplosive();

    @Accessor(value = "explosionDamage", remap = false)
    float taczfixes$getExplosionDamage();

    @Accessor(value = "explosionRadius", remap = false)
    float taczfixes$getExplosionRadius();

    @Accessor(value = "explosionDestroyBlock", remap = false)
    boolean taczfixes$destroysBlocks();

    @Accessor(value = "igniteEntity", remap = false)
    boolean taczfixes$isIncendiary();

    @Accessor(value = "gravity", remap = false)
    float taczfixes$getGravity();

    @Accessor(value = "friction", remap = false)
    float taczfixes$getFriction();

    @Accessor(value = "life", remap = false)
    int taczfixes$getLife();
}
