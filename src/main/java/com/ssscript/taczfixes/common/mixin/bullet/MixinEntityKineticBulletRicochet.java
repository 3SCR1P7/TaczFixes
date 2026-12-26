package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.BlockPenetrationLogic;
import com.ssscript.taczfixes.common.util.MetalImpactSparks;
import com.ssscript.taczfixes.common.util.BulletPenetrationAccess;
import com.ssscript.taczfixes.common.util.RicochetAccess;
import com.ssscript.taczfixes.common.util.WindBallistics;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Mixin(value = EntityKineticBullet.class, priority = 2000)
public class MixinEntityKineticBulletRicochet implements RicochetAccess, BulletPenetrationAccess {
    private static final int TEMPORARY_PIERCE_LIMIT = Integer.MAX_VALUE - 1;

    @Shadow(remap = false)
    private int pierce;
    @Shadow(remap = false)
    private ResourceLocation gunId;
    @Shadow(remap = false)
    private boolean explosion;

    @org.spongepowered.asm.mixin.Unique
    private BlockPenetrationLogic.PenetrationState taczfixes_penetrationState;
    @org.spongepowered.asm.mixin.Unique
    private BlockPenetrationLogic.ImpactStamp taczfixes_blockImpact;

    @Override
    public BlockPenetrationLogic.PenetrationState taczfixes$getPenetrationState() {
        return taczfixes_penetrationState;
    }

    @Override
    public void taczfixes$setPenetrationState(BlockPenetrationLogic.PenetrationState state) {
        taczfixes_penetrationState = state;
    }

    @Override
    public BlockPenetrationLogic.ImpactStamp taczfixes$getBlockImpact() {
        return taczfixes_blockImpact;
    }

    @Override
    public void taczfixes$setBlockImpact(BlockPenetrationLogic.ImpactStamp impact) {
        taczfixes_blockImpact = impact;
    }

    private boolean taczfixes_ricocheted = false;
    private double taczfixes_rx, taczfixes_ry, taczfixes_rz;
    private float taczfixes_penetrationDamageMultiplier = 1.0f;
    private double taczfixes_penetrationAbilityMultiplier = 1.0D;
    private double taczfixes_penetrationRandomMultiplier = 1.0D;
    private double taczfixes_pierceDamageReduction = 1.0D;
    private long taczfixes_ricochetCheckTick = Long.MIN_VALUE;
    private long taczfixes_ricochetCheckPos;
    private boolean taczfixes_ricochetCheckResult;
    private int taczfixes_pierceForBudget = 1;
    private boolean taczfixes_hasCapturedPierceForBudget;
    private int taczfixes_nativePierceBeforeTick = 1;
    private boolean taczfixes_nativePierceOverridden;
    private boolean taczfixes_blockPenetrationAttempted;
    private boolean taczfixes_lastBlockPenetrated;
    private boolean taczfixes_hasPenetratedBlock;
    private boolean taczfixes_hasRicocheted;
    private boolean taczfixes_entityPenetrationAttempted;
    private boolean taczfixes_canContinueAfterEntity = true;

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;ZLcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;)V",
            at = @At("TAIL"), remap = false)
    private void taczfixes$capturePenetrationMultiplier(EntityType<? extends Projectile> type, Level level,
                                                         LivingEntity shooter, ItemStack gunStack,
                                                         ResourceLocation ammoId, ResourceLocation gunId,
                                                         ResourceLocation gunDisplayId, boolean tracer,
                                                         GunData gunData, BulletData bulletData, CallbackInfo ci) {
        double base = TaczFixesDataManager.resolveBulletPenetrationMultiplier(gunId);
        double adjusted = AttachmentTaczFixesManager.applyBulletPenetration(gunStack, base);
        this.taczfixes_penetrationAbilityMultiplier = Double.isFinite(adjusted)
                ? Math.max(0.0D, adjusted) : 0.0D;
        double damageReduction = TaczFixesDataManager.resolvePierceDamageReduction(gunId);
        damageReduction = AttachmentTaczFixesManager.applyPierceDamageReduction(gunStack, damageReduction);
        this.taczfixes_pierceDamageReduction = Double.isFinite(damageReduction)
                ? Math.max(0.0D, Math.min(1.0D, damageReduction)) : 1.0D;
        double variation = Config.BLOCK_PENETRATION_VARIATION.get();
        this.taczfixes_penetrationRandomMultiplier = 1.0D - variation
                + ThreadLocalRandom.current().nextDouble() * variation * 2.0D;
        this.taczfixes_pierceForBudget = Math.max(0, this.pierce);
    }

    @Inject(method = "onBulletTick", at = @At("HEAD"), remap = false)
    private void taczfixes$beginPenetrationTick(CallbackInfo ci) {
        taczfixes$beginPenetrationTick();
    }

    @Inject(method = "onBulletTick", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/entity/EntityKineticBullet;onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V",
            shift = At.Shift.BEFORE), remap = false)
    private void taczfixes$restorePierceBeforeBlockImpact(CallbackInfo ci) {
        taczfixes$restorePierceForBlock();
    }

    @Inject(method = "onBulletTick", at = @At("TAIL"), remap = false)
    private void taczfixes$restorePierceAfterBulletTick(CallbackInfo ci) {
        taczfixes$restorePierceForBlock();
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), remap = false)
    private void taczfixes$prepareEntityPenetration(TacHitResult result, Vec3 startVec, Vec3 endVec,
                                                   CallbackInfo ci) {
        this.taczfixes_entityPenetrationAttempted = false;
        this.taczfixes_canContinueAfterEntity = true;
        if (!Config.BLOCK_PENETRATION_ENABLED.get() || !Config.ENTITY_PENETRATION_TAKEOVER.get()) {
            taczfixes$restorePierceForBlock();
            return;
        }
        if (ci.isCancelled() || result == null || result.getEntity() == null) {
            return;
        }

        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        BlockPenetrationLogic.EntityHitPreparation preparation = BlockPenetrationLogic.prepareEntityHit(
                bullet, result.getEntity(), result.getLocation(), startVec, endVec);
        if (!preparation.active()) {
            return;
        }
        this.taczfixes_entityPenetrationAttempted = true;
        BlockPenetrationLogic.completeEntityHit(bullet, preparation);
        this.taczfixes_canContinueAfterEntity = preparation.canContinue();
        if (!preparation.canContinue()) {
            this.pierce = 1;
        }
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$ricochetBeforePenetration(BlockHitResult result, Vec3 startVec, Vec3 endVec,
                                                    CallbackInfo callback) {
        if (taczfixes$tryRicochet(result)) {
            EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
            MetalImpactSparks.spawn(bullet, result, bullet.level().getBlockState(result.getBlockPos()));
            callback.cancel();
        }
    }

    @Override
    public boolean taczfixes$tryRicochet(BlockHitResult result) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        if (result == null || result.getType() == HitResult.Type.MISS || bullet.level().isClientSide) {
            return false;
        }
        long tick = bullet.level().getGameTime();
        long pos = result.getBlockPos().asLong();
        if (this.taczfixes_ricochetCheckTick == tick && this.taczfixes_ricochetCheckPos == pos) {
            return this.taczfixes_ricochetCheckResult;
        }
        this.taczfixes_ricochetCheckTick = tick;
        this.taczfixes_ricochetCheckPos = pos;
        this.taczfixes_ricochetCheckResult = taczfixes$performRicochet(bullet, result);
        return this.taczfixes_ricochetCheckResult;
    }

    @Override
    public boolean taczfixes$wasRicocheted(BlockHitResult result) {
        if (result == null || result.getType() == HitResult.Type.MISS) {
            return false;
        }
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        return this.taczfixes_ricochetCheckTick == bullet.level().getGameTime()
                && this.taczfixes_ricochetCheckPos == result.getBlockPos().asLong()
                && this.taczfixes_ricochetCheckResult;
    }

    @Override
    public void taczfixes$setPenetrationDamageMultiplier(float multiplier) {
        this.taczfixes_penetrationDamageMultiplier = Float.isFinite(multiplier)
                ? Math.max(0.0F, Math.min(1.0F, multiplier)) : 1.0F;
    }

    @Override
    public double taczfixes$getPenetrationAbilityMultiplier() {
        return this.taczfixes_penetrationAbilityMultiplier;
    }

    @Override
    public double taczfixes$getPenetrationRandomMultiplier() {
        return this.taczfixes_penetrationRandomMultiplier;
    }

    @Override
    public double taczfixes$getPierceDamageReduction() {
        return this.taczfixes_pierceDamageReduction;
    }

    @Override
    public int taczfixes$getPierceForBudget() {
        return this.taczfixes_pierceForBudget;
    }

    @Override
    public void taczfixes$beginPenetrationTick() {
        taczfixes$restorePierceForBlock();
        if (!this.taczfixes_hasCapturedPierceForBudget) {
            this.taczfixes_pierceForBudget = Math.max(0, this.pierce);
            this.taczfixes_hasCapturedPierceForBudget = true;
        }
        this.taczfixes_blockPenetrationAttempted = false;
        this.taczfixes_lastBlockPenetrated = false;
        this.taczfixes_entityPenetrationAttempted = false;
        this.taczfixes_canContinueAfterEntity = true;
        if (!Config.BLOCK_PENETRATION_ENABLED.get() || this.explosion
                || ((EntityKineticBullet) (Object) this).level().isClientSide) {
            return;
        }
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        if (bullet.level().getServer() == null) {
            return;
        }
        this.taczfixes_nativePierceBeforeTick = this.pierce;
        this.taczfixes_nativePierceOverridden = true;
        this.pierce = TEMPORARY_PIERCE_LIMIT;
    }

    @Override
    public void taczfixes$restorePierceForBlock() {
        if (this.taczfixes_nativePierceOverridden) {
            this.pierce = this.taczfixes_nativePierceBeforeTick;
            this.taczfixes_nativePierceOverridden = false;
        }
    }

    @Override
    public void taczfixes$setBlockPenetrationOutcome(boolean attempted, boolean penetrated) {
        this.taczfixes_blockPenetrationAttempted = attempted;
        this.taczfixes_lastBlockPenetrated = penetrated;
        this.taczfixes_hasPenetratedBlock |= penetrated;
    }

    @Override
    public boolean taczfixes$hasPenetratedBlock() {
        return taczfixes_hasPenetratedBlock;
    }

    @Override
    public boolean taczfixes$hasRicocheted() {
        return taczfixes_hasRicocheted;
    }

    @Override
    public boolean taczfixes$wasBlockPenetrationAttempted() {
        return this.taczfixes_blockPenetrationAttempted;
    }

    @Override
    public boolean taczfixes$wasLastBlockPenetrated() {
        return this.taczfixes_lastBlockPenetrated;
    }

    @Override
    public boolean taczfixes$wasEntityPenetrationAttempted() {
        return this.taczfixes_entityPenetrationAttempted;
    }

    @Override
    public boolean taczfixes$canContinueAfterEntity() {
        return this.taczfixes_canContinueAfterEntity;
    }

    private boolean taczfixes$performRicochet(EntityKineticBullet bullet, BlockHitResult result) {
        GunTaczFixesData.RicochetConfig ric = gunId == null ? null : TaczFixesDataManager.resolveRicochet(gunId);
        if (ric == null || !ric.enable) return false;

        if (!hasRicochetTag(ric.block_tags, bullet.level().getBlockState(result.getBlockPos()))) return false;
        if (isGunDisabled()) return false;

        Vec3 velocity = bullet.getDeltaMovement();
        double speed = velocity.length();
        if (speed < 1e-7) return false;

        Vec3 normal = Vec3.atLowerCornerOf(result.getDirection().getNormal());
        double cosAngle = Math.abs(velocity.dot(normal) / speed);
        double angle = Math.acos(Math.min(cosAngle, 1.0));
        double minAngle = Math.toRadians(ric.min_angle);
        double maxAngle = Math.max(minAngle, Math.toRadians(ric.max_angle));
        boolean usePenetrationBudget = Config.BLOCK_PENETRATION_ENABLED.get();
        double hardnessBudgetFactor = 0.0D;
        double remainingBudget = 0.0D;
        double criticalAngle = minAngle;
        if (usePenetrationBudget) {
            BlockState state = bullet.level().getBlockState(result.getBlockPos());
            hardnessBudgetFactor = BlockPenetrationLogic.getHardnessBudgetFactor(
                    state.getDestroySpeed(bullet.level(), result.getBlockPos()));
            remainingBudget = BlockPenetrationLogic.getRemainingPenetrationBudget(bullet, result.getLocation());
            if (!Double.isFinite(hardnessBudgetFactor) || !Double.isFinite(remainingBudget)) {
                return false;
            }
            double budgetRatio = remainingBudget / (remainingBudget + 2.0D * hardnessBudgetFactor);
            criticalAngle = minAngle + (maxAngle - minAngle) * budgetRatio;
        } else if (this.pierce < 1) {
            return false;
        }
        if (angle < criticalAngle) return false;

        if (!ric.top_bottom_enable
                && (result.getDirection() == Direction.UP
                || result.getDirection() == Direction.DOWN)) {
            return false;
        }

        double chanceMin = ric.chance_min;
        double chanceMax = ric.chance_max;
        double chanceProgress = maxAngle <= criticalAngle ? 1.0D
                : Math.max(0.0D, Math.min(1.0D, (angle - criticalAngle) / (maxAngle - criticalAngle)));
        double chance = chanceMin + (chanceMax - chanceMin) * chanceProgress;
        if (Math.random() >= chance) return false;

        if (usePenetrationBudget) {
            double ricochetCost = hardnessBudgetFactor * Math.max(0.1D, Math.cos(angle));
            if (!BlockPenetrationLogic.consumeRicochetBudget(bullet, result.getLocation(), ricochetCost)) {
                return false;
            }
        } else {
            this.pierce--;
        }

        if (bullet.level() instanceof net.minecraft.server.level.ServerLevel level) {
            BlockPenetrationLogic.sendHitEffect(level, bullet, result.getBlockPos(), result.getLocation(),
                    result.getDirection());
        }

        double dot = velocity.dot(normal);
        double ratioMin = ric.reflect_angle_ratio_min;
        double ratioMax = ric.reflect_angle_ratio_max;
        double ratio = ratioMin + Math.random() * (ratioMax - ratioMin);
        if (ratio < 0.0) ratio = 0.0;
        if (ratio > 1.0) ratio = 1.0;
        Vec3 reflected;
        if (ratio >= 1.0) {
            reflected = velocity.subtract(normal.scale(2 * dot));
        } else {
            double absDot = Math.abs(dot);
            Vec3 tangent = velocity.subtract(normal.scale(dot));
            double tLen = tangent.length();
            if (tLen < 1e-10) {
                reflected = normal.scale(speed);
            } else {
                double theta = Math.atan2(tLen, absDot);
                double thetaR = Math.PI / 2 - (Math.PI / 2 - theta) * ratio;
                Vec3 tangentDir = tangent.scale(1.0 / tLen);
                reflected = normal.scale(speed * Math.cos(thetaR))
                        .add(tangentDir.scale(speed * Math.sin(thetaR)));
            }
        }

        bullet.setPos(result.getLocation().add(normal.scale(0.1)));
        bullet.setDeltaMovement(Vec3.ZERO);

        this.taczfixes_ricocheted = true;
        this.taczfixes_hasRicocheted = true;
        this.taczfixes_rx = reflected.x;
        this.taczfixes_ry = reflected.y;
        this.taczfixes_rz = reflected.z;
        return true;
    }

    @Inject(method = "m_8119_", at = @At("RETURN"), remap = false)
    private void afterTick(CallbackInfo ci) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        if (this.taczfixes_ricocheted) {
            bullet.setDeltaMovement(new Vec3(this.taczfixes_rx, this.taczfixes_ry, this.taczfixes_rz));
            this.taczfixes_ricocheted = false;
        }
        WindBallistics.apply(bullet);
    }

    // 爆头倍率结算后、区分生物和非生物之前，统一修改攻击、事件和消息共用的 damage。
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "onHitEntity",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/entity/EntityKineticBullet$MaybeMultipartEntity;core()Lnet/minecraft/world/entity/Entity;", ordinal = 0),
            ordinal = 0, remap = false)
    private float taczfixes$attenuateEntityHitDamage(float damage) {
        return taczfixes$applyImpactDamageMultipliers(damage);
    }

    @ModifyArg(method = "onHitEntity",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/entity/ITargetEntity;onProjectileHit(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/damagesource/DamageSource;F)V"),
            index = 3, remap = false)
    private float taczfixes$attenuateCustomTargetDamage(float damage) {
        return taczfixes$applyImpactDamageMultipliers(damage);
    }

    private float taczfixes$applyImpactDamageMultipliers(float damage) {
        return damage * this.taczfixes_penetrationDamageMultiplier;
    }

    private static boolean hasRicochetTag(java.util.List<String> tags, BlockState state) {
        if (tags == null) return false;
        for (String tagStr : tags) {
            ResourceLocation loc = ResourceLocation.tryParse(tagStr);
            if (loc == null) continue;
            TagKey<Block> tagKey = TagKey.create(Registries.BLOCK, loc);
            if (state.is(tagKey)) return true;
        }
        return false;
    }

    private boolean isGunDisabled() {
        List<? extends String> disabled = Config.BULLET_RICOCHET_DISABLED_GUNS.get();
        return disabled.contains(this.gunId.toString());
    }
}
