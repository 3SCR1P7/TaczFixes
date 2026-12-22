package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.util.WaterSplashEffect;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityKineticBullet.class, priority = 2100)
public abstract class MixinEntityKineticBulletWaterSplash {
    @Unique private WaterSplashEffect.Trace taczfixes$waterTrace;

    @ModifyArg(method = "onBulletTick", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/block/BlockRayTrace;rayTraceBlocks(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"),
            index = 1, remap = false, require = 0)
    private ClipContext taczfixes$traceWater(ClipContext context) {
        Entity bullet = (Entity) (Object) this;
        taczfixes$waterTrace = null;
        if (bullet.isInWater() || !(bullet.level() instanceof ServerLevel)) return context;
        taczfixes$waterTrace = new WaterSplashEffect.Trace(context.getFrom(), context.getTo(), bullet);
        return taczfixes$waterTrace;
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), remap = false)
    private void taczfixes$waterBeforeEntity(TacHitResult hit, Vec3 from, Vec3 to, CallbackInfo ci) {
        taczfixes$splashUntil(hit.getLocation());
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"), remap = false)
    private void taczfixes$waterBeforeBlock(BlockHitResult hit, Vec3 from, Vec3 to, CallbackInfo ci) {
        taczfixes$splashUntil(hit.getLocation());
        taczfixes$waterTrace = null;
    }

    @Unique
    private void taczfixes$splashUntil(Vec3 end) {
        if (taczfixes$waterTrace == null || !taczfixes$waterTrace.reached(end)) return;
        Entity bullet = (Entity) (Object) this;
        WaterSplashEffect.spawn((ServerLevel) bullet.level(), taczfixes$waterTrace.entry(), bullet.getDeltaMovement().length());
        taczfixes$waterTrace = null;
    }
}
