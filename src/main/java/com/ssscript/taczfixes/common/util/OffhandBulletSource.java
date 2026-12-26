package com.ssscript.taczfixes.common.util;

public interface OffhandBulletSource {
    boolean dualWield$isOffhandSource();
    ShotOrigin taczfixes$shotOrigin();
    void taczfixes$markLegHit(net.minecraft.world.entity.LivingEntity target);
    net.minecraft.world.phys.Vec3 taczfixes$shotStart();
}
