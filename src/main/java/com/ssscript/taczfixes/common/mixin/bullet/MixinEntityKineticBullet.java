package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.util.BlindFire;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.LimbDamageHelper;
import com.ssscript.taczfixes.common.util.ShotOrigin;
import com.ssscript.taczfixes.common.util.OffhandBulletSource;
import com.ssscript.taczfixes.common.util.OffhandShooterManager;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.joml.Vector2d;

import java.util.concurrent.ThreadLocalRandom;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {EntityKineticBullet.class}, remap = false)
public abstract class MixinEntityKineticBullet extends Projectile implements OffhandBulletSource {

    @Unique private int taczfixes$legTarget;
    @Unique private float taczfixes$healthBeforeLegHit;
    @Unique private double taczfixes$blindFireSpreadMultiplier = 1.0;

    protected MixinEntityKineticBullet(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), remap = false)
    private void storeHitLocation(TacHitResult result, Vec3 startVec, Vec3 endVec, CallbackInfo ci) {
        taczfixes$legTarget = -1;
        LimbDamageHelper.storeHitPosition(((EntityKineticBullet) (Object) this).getId(), result.getLocation());
    }

    @Override
    public void taczfixes$markLegHit(LivingEntity target) {
        taczfixes$legTarget = target.getId();
    }

    // Pre-event modifiers (e.g. Equalizer) may already have changed the target's health.
    @Inject(method = "tacAttackEntity", at = @At("HEAD"), remap = false)
    private void taczfixes$beforeLegDamage(EntityKineticBullet.MaybeMultipartEntity parts, float damage,
                                          Pair<DamageSource, DamageSource> sources, CallbackInfo ci) {
        taczfixes$healthBeforeLegHit = parts.core() instanceof LivingEntity target && target.getId() == taczfixes$legTarget
                ? target.getHealth() : 0;
    }

    // Both direct damage components have resolved here. The explosion, if any, is still pending.
    @Inject(method = "tacAttackEntity", at = @At("RETURN"), remap = false)
    private void taczfixes$recordLegDamage(EntityKineticBullet.MaybeMultipartEntity parts, float damage,
                                          Pair<DamageSource, DamageSource> sources, CallbackInfo ci) {
        float before = taczfixes$healthBeforeLegHit;
        taczfixes$healthBeforeLegHit = 0;
        if (before <= 0 || taczfixes$shot == null || !(parts.core() instanceof LivingEntity target)) return;
        if (((EntityKineticBullet) (Object) this).getOwner() instanceof ServerPlayer player) {
            GunArchive.legDamage(taczfixes$shot.archiveGun(player), player, before - target.getHealth());
        }
    }

    @Shadow
    private Vec3 startPos;

    @Unique
    private static final double DUAL_WIELD$OFFHAND_LATERAL_OFFSET = 0.11d;

    @Unique
    private static final double DUAL_WIELD$MAINHAND_LATERAL_OFFSET = 0.11d;

    @Unique
    private static final double DUAL_WIELD$MUZZLE_FORWARD_OFFSET = 0.12d;

    @Unique
    private static final double DUAL_WIELD$MUZZLE_VERTICAL_OFFSET = -0.12d;

    @Unique
    private ShooterDataHolder dualWield$sourceData;

    @Unique
    private boolean dualWield$offhandSource;

    @Unique
    private ShotOrigin taczfixes$shot;

    @Override
    public Vec3 taczfixes$shotStart() {
        return startPos;
    }

    @Override
    public ShotOrigin taczfixes$shotOrigin() {
        return taczfixes$shot;
    }

    @Redirect(method = {"<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;ZLcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;)V"}, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/entity/IGunOperator;getCacheProperty()Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;"))
    private AttachmentCacheProperty dualWield$captureSource(IGunOperator operator, EntityType<? extends Projectile> type, Level level, LivingEntity shooter, ItemStack gunItem, ResourceLocation ammoId, ResourceLocation gunId, ResourceLocation gunDisplayId, boolean tracer, GunData gunData, BulletData bulletData) {
        ShooterDataHolder offhandData = OffhandShooterManager.findOffhandData(shooter, gunItem);
        this.dualWield$offhandSource = offhandData != null;
        if (offhandData != null && offhandData.cacheProperty != null) {
            this.dualWield$sourceData = offhandData;
            return offhandData.cacheProperty;
        }
        return operator.getCacheProperty();
    }

    @Inject(method = {"<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;ZLcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;)V"}, at = {@At("TAIL")})
    private void dualWield$moveOffhandPhysicalMuzzle(EntityType<? extends Projectile> type, Level level, LivingEntity shooter, ItemStack gunItem, ResourceLocation ammoId, ResourceLocation gunId, ResourceLocation gunDisplayId, boolean tracer, GunData gunData, BulletData bulletData, CallbackInfo callback) {
        if (shooter == null) {
            return;
        }
        if (!level.isClientSide()) taczfixes$shot = ShotOrigin.current(shooter, gunItem);
        if (!level.isClientSide() && !dualWield$offhandSource && BlindFire.isActive(shooter, gunItem)) {
            taczfixes$blindFireSpreadMultiplier = BlindFire.spreadMultiplier(gunId);
            EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
            startPos = BlindFire.raiseMuzzle(shooter, bullet.position(), gunId);
            bullet.setPos(startPos.x, startPos.y, startPos.z);
            return;
        }
        boolean offhand = this.dualWield$offhandSource;
        boolean mainhandDual = !offhand && OffhandShooterManager.findOffhandData(shooter, shooter.getOffhandItem()) != null;
        if (!offhand && !mainhandDual) {
            return;
        }
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        Vec3 view = shooter.getViewVector(1.0f);
        Vec3 horizontalView = new Vec3(view.x, 0.0d, view.z);
        if (horizontalView.lengthSqr() < 1.0E-8d) {
            return;
        }
        Vec3 left = new Vec3(horizontalView.z, 0.0d, -horizontalView.x).normalize();
        Vec3 offset;
        if (offhand) {
            Vec3 forward = view.normalize().scale(DUAL_WIELD$MUZZLE_FORWARD_OFFSET);
            offset = left.scale(DUAL_WIELD$OFFHAND_LATERAL_OFFSET).add(forward).add(0.0d, DUAL_WIELD$MUZZLE_VERTICAL_OFFSET, 0.0d);
        } else {
            // 单手瞄准时主手居中, 不偏移
            if (com.tacz.guns.resource.pojo.data.gun.InaccuracyType.getInaccuracyType(shooter)
                    == com.tacz.guns.resource.pojo.data.gun.InaccuracyType.AIM) {
                return;
            }
            offset = left.scale(-DUAL_WIELD$MAINHAND_LATERAL_OFFSET);
        }
        Vec3 originalPosition = bullet.position();
        Vec3 physicalMuzzle = originalPosition.add(offset);
        if (level.clip(new ClipContext(originalPosition, physicalMuzzle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter)).getType() != HitResult.Type.MISS) {
            return;
        }
        bullet.setPos(physicalMuzzle.x, physicalMuzzle.y, physicalMuzzle.z);
        this.startPos = physicalMuzzle;
    }

    @Inject(method = {"<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;ZLcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;)V"}, at = {@At("TAIL")})
    private void blocking$rotateShotDirection(EntityType<? extends Projectile> type, Level level, LivingEntity shooter,
                                              ItemStack gunItem, ResourceLocation ammoId, ResourceLocation gunId,
                                              ResourceLocation gunDisplayId, boolean tracer, GunData gunData,
                                              BulletData bulletData, CallbackInfo callback) {
        if (level.isClientSide() || BlindFire.isActive(shooter, gunItem)
                || !(shooter instanceof net.minecraft.world.entity.player.Player player)) {
            return;
        }
        com.ssscript.taczfixes.common.data.GunTaczFixesData.BlockingConfig cfg =
                com.ssscript.taczfixes.common.util.GunBlocking.resolve(gunItem);
        if (!com.ssscript.taczfixes.common.util.GunBlocking.isEnabled(gunItem)) {
            return;
        }
        double maxDistance = com.ssscript.taczfixes.common.util.GunBlocking.distanceMax(cfg);
        // 与模型同一平滑因子, 保证子弹方向偏转与枪身视觉偏转一致。
        double factor = com.ssscript.taczfixes.common.util.GunBlocking.smoothedFactor(player,
                com.ssscript.taczfixes.common.util.GunBlocking.isOffhandGun(player, gunItem));
        if (factor <= 0.0d) {
            return;
        }
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        double obstacleDistance = com.ssscript.taczfixes.common.util.GunBlocking.nearestDistance(player, maxDistance);
        boolean dual = com.ssscript.taczfixes.common.util.DualWieldEligibility.isDualWielding(player);
        double facingDeg = dual
                ? com.ssscript.taczfixes.common.util.GunBlocking.facingDual(cfg)
                : com.ssscript.taczfixes.common.util.GunBlocking.facing(cfg, gunItem);
        Vec3 offset = com.ssscript.taczfixes.common.util.GunBlocking.shotOffset(
                player.getLookAngle(), obstacleDistance,
                com.ssscript.taczfixes.common.util.GunBlocking.angleDeg(cfg) * factor,
                com.ssscript.taczfixes.common.util.GunBlocking.deflection(cfg), facingDeg);
        if (offset.lengthSqr() < 1.0E-8d) {
            return;
        }
        Vec3 position = bullet.position().add(offset);
        bullet.setPos(position.x, position.y, position.z);
    }

    @Redirect(method = {"modifyProperty(Ljava/lang/String;Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;", remap = true))
    private ItemStack dualWield$resolveDamageGun(LivingEntity shooter) {
        return this.dualWield$sourceData == null ? shooter.getMainHandItem() : shooter.getOffhandItem();
    }

    @Redirect(method = {"modifyProperty(Ljava/lang/String;Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;"}, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/entity/IGunOperator;getDataHolder()Lcom/tacz/guns/entity/shooter/ShooterDataHolder;"))
    private ShooterDataHolder dualWield$resolveDamageData(IGunOperator operator) {
        return this.dualWield$sourceData == null ? operator.getDataHolder() : this.dualWield$sourceData;
    }

    @Inject(method = {"writeSpawnData"}, at = {@At("TAIL")})
    private void dualWield$writeHandSource(RegistryFriendlyByteBuf buffer, CallbackInfo callback) {
        buffer.writeBoolean(this.dualWield$offhandSource);
    }

    @Inject(method = {"readSpawnData"}, at = {@At("TAIL")})
    private void dualWield$readHandSource(RegistryFriendlyByteBuf buffer, CallbackInfo callback) {
        this.dualWield$offhandSource = buffer.readBoolean();
    }

    @Inject(method = {"tick"}, at = {@At("HEAD")})
    private void dualWield$pushOffhandSkillContext(CallbackInfo callback) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        if (this.dualWield$sourceData != null && !bullet.level().isClientSide()) {
            OffhandShooterManager.pushActiveData(this.dualWield$sourceData);
        }
    }

    @Inject(method = {"tick"}, at = {@At("TAIL")})
    private void dualWield$popOffhandSkillContext(CallbackInfo callback) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        if (this.dualWield$sourceData != null && !bullet.level().isClientSide()) {
            OffhandShooterManager.popActiveData();
        }
    }

    // TaCZ's default spread uses this vanilla overload. Scripted spread uses the Vector2d overload below.
    @Override
    public void shootFromRotation(Entity shooter, float pitch, float yaw, float roll, float speed, float inaccuracy) {
        double multiplier = taczfixes$blindFireSpreadMultiplier;
        float scaled = inaccuracy == 0.0F && multiplier > 1.0D
                ? (float) (multiplier - 1.0D)
                : (float) (inaccuracy * multiplier);
        super.shootFromRotation(shooter, pitch, yaw, roll, speed, scaled);
    }

    @ModifyVariable(method = "shoot(DDFLorg/joml/Vector2d;)V", at = @At("HEAD"), argsOnly = true, remap = false)
    private Vector2d taczfixes$blindFireSpread(Vector2d spread) {
        double multiplier = taczfixes$blindFireSpreadMultiplier;
        if (multiplier == 1.0) return spread;
        Vector2d scaled = new Vector2d(spread).mul(multiplier);
        double extraSpread = (multiplier - 1.0) * 0.26;
        if (extraSpread <= 0) return scaled;
        // Even guns with zero base spread are inaccurate in this stance.
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return scaled.add(random.nextDouble(-extraSpread, extraSpread), random.nextDouble(-extraSpread, extraSpread));
    }

    @Override
    public boolean dualWield$isOffhandSource() {
        return this.dualWield$offhandSource;
    }
}
