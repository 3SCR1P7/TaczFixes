package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.data.AttachmentTaczFixesManager;
import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.BlockPenetrationLogic;
import com.ssscript.taczfixes.common.util.BulletPenetrationAccess;
import com.ssscript.taczfixes.common.util.RicochetAccess;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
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

@Mixin(EntityKineticBullet.class)
public class MixinEntityKineticBulletRicochet implements RicochetAccess, BulletPenetrationAccess {
    @Shadow(remap = false)
    private int pierce;
    @Shadow(remap = false)
    private ResourceLocation gunId;

    private boolean taczfixes_ricocheted = false;
    private double taczfixes_rx, taczfixes_ry, taczfixes_rz;
    private float taczfixes_ricochetDamage = 1.0f;
    private float taczfixes_penetrationDamageMultiplier = 1.0f;
    private double taczfixes_penetrationAbilityMultiplier = 1.0D;
    private double taczfixes_penetrationRandomMultiplier = 1.0D;
    private long taczfixes_ricochetCheckTick = Long.MIN_VALUE;
    private long taczfixes_ricochetCheckPos;
    private boolean taczfixes_ricochetCheckResult;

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
        double variation = Config.BLOCK_PENETRATION_VARIATION.get();
        this.taczfixes_penetrationRandomMultiplier = 1.0D - variation
                + ThreadLocalRandom.current().nextDouble() * variation * 2.0D;
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$ricochetBeforePenetration(BlockHitResult result, Vec3 startVec, Vec3 endVec,
                                                    CallbackInfo callback) {
        if (taczfixes$tryRicochet(result)) {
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
        if (angle < minAngle) return false;
        if (this.pierce < 1) return false;

        if (!ric.top_bottom_enable
                && (result.getDirection() == Direction.UP
                || result.getDirection() == Direction.DOWN)) {
            return false;
        }

        double maxAngle = Math.toRadians(ric.max_angle);
        double chanceMin = ric.chance_min;
        double chanceMax = ric.chance_max;
        double chance = angle >= maxAngle ? chanceMax
                : chanceMin + (chanceMax - chanceMin) * (angle - minAngle) / (maxAngle - minAngle);
        if (Math.random() >= chance) return false;

        if (bullet.level() instanceof net.minecraft.server.level.ServerLevel level) {
            BlockPenetrationLogic.sendHitEffect(level, bullet, result.getBlockPos(), result.getLocation(),
                    result.getDirection());
        }

        this.pierce--;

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
        double baseDamageMultiplier = Double.isFinite(ric.damage_multiplier)
                ? ric.damage_multiplier : Config.BULLET_RICOCHET_DAMAGE_MULTIPLIER.get();
        double damageVariation = ric.damage_variation;
        double randomDamageOffset = (ThreadLocalRandom.current().nextDouble() * 2.0D - 1.0D)
                * damageVariation;
        this.taczfixes_ricochetDamage = (float) Math.max(0.0D, baseDamageMultiplier + randomDamageOffset);
        this.taczfixes_rx = reflected.x;
        this.taczfixes_ry = reflected.y;
        this.taczfixes_rz = reflected.z;
        return true;
    }

    @Inject(method = "m_8119_", at = @At("RETURN"), remap = false)
    private void afterTick(CallbackInfo ci) {
        if (this.taczfixes_ricocheted) {
            ((EntityKineticBullet) (Object) this).setDeltaMovement(new Vec3(this.taczfixes_rx, this.taczfixes_ry, this.taczfixes_rz));
            this.taczfixes_ricocheted = false;
        }
    }

    @ModifyArg(method = "onHitEntity",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/entity/EntityKineticBullet;tacAttackEntity(Lcom/tacz/guns/entity/EntityKineticBullet$MaybeMultipartEntity;FLorg/apache/commons/lang3/tuple/Pair;)V"),
            index = 1, remap = false)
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
        if (this.taczfixes_ricochetDamage != 1.0f) {
            damage *= this.taczfixes_ricochetDamage;
            this.taczfixes_ricochetDamage = 1.0f;
        }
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
