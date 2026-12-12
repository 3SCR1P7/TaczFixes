package com.ssscript.taczfixes.common.mixin.bullet;

import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import com.ssscript.taczfixes.common.util.BulletPenetrationAccess;
import com.ssscript.taczfixes.common.util.RicochetAccess;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.muksc.tacztweaks.core.BulletRayTracer", remap = false)
public abstract class MixinTaczTweaksBlockPenetration {
    @Shadow(remap = false)
    @Final
    private EntityKineticBullet entity;

    @Inject(method = "handle", at = @At(value = "INVOKE",
            target = "Lme/muksc/tacztweaks/data/manager/BulletInteractionManager;handleBlockInteraction(Lcom/tacz/guns/entity/EntityKineticBullet;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/level/block/state/BlockState;)Lme/muksc/tacztweaks/data/manager/BulletInteractionManager$InteractionResult;",
            shift = At.Shift.BEFORE, remap = false), cancellable = true, require = 0, remap = false)
    private void taczfixes$handleBlockPenetration(BlockHitResult hit, BlockState state,
                                           CallbackInfoReturnable<BlockHitResult> callback) {
        if (hit == null || hit.getType() == HitResult.Type.MISS || state == null) {
            return;
        }
        AmmoHitBlockEvent event = new AmmoHitBlockEvent(entity.level(), hit, state, entity);
        boolean cancelled = NeoForge.EVENT_BUS.post(event).isCanceled();
        BulletPenetrationAccess penetration = (BulletPenetrationAccess) entity;
        if (penetration.taczfixes$wasBlockPenetrationAttempted()) {
            callback.setReturnValue(penetration.taczfixes$wasLastBlockPenetrated() ? null : hit);
            return;
        }
        if (cancelled) {
            boolean ricocheted = entity instanceof RicochetAccess access
                    && access.taczfixes$wasRicocheted(hit);
            callback.setReturnValue(ricocheted ? hit : null);
        }
    }
}
