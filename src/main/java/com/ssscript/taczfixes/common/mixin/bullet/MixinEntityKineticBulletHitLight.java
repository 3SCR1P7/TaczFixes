package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.data.GunTaczFixesData;
import com.ssscript.taczfixes.common.data.TaczFixesDataManager;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.network.ServerMessageGunLight;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 服务端子弹命中(方块/实体)时, 向附近客户端同步动态光照(爆炸光 + 本 tick 起点到命中点的 bullet 光)。 */
@Mixin(EntityKineticBullet.class)
public class MixinEntityKineticBulletHitLight {

    @Inject(method = "onHitBlock", at = @At("HEAD"), remap = false)
    private void taczfixes$hitBlockLight(BlockHitResult hitResult, Vec3 from, Vec3 to, CallbackInfo callback) {
        // TaCZ 每 tick 都会调用 onHitBlock(未命中时 result 为 MISS), 只有真实命中才应触发光照。
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            return;
        }
        taczfixes$sendHitLight((EntityKineticBullet) (Object) this, from, to);
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), remap = false)
    private void taczfixes$hitEntityLight(TacHitResult hitResult, Vec3 from, Vec3 to, CallbackInfo callback) {
        taczfixes$sendHitLight((EntityKineticBullet) (Object) this, from, hitResult.getLocation());
    }

    private static void taczfixes$sendHitLight(EntityKineticBullet bullet, Vec3 from, Vec3 hitPos) {
        if (bullet.level().isClientSide) {
            return;
        }
        GunTaczFixesData.LightConfig light;
        if (bullet instanceof com.ssscript.taczfixes.common.util.LightBulletAccess access && access.taczfixes$isLightCaptured()) {
            light = access.taczfixes$getLightConfig();
        } else {
            light = TaczFixesDataManager.resolveLight(bullet.getGunId());
        }
        if (light == null) {
            return;
        }
        Vec3 to = hitPos == null ? bullet.position() : hitPos;
        Vec3 start = from == null ? new Vec3(bullet.xo, bullet.yo, bullet.zo) : from;
        PacketDistributor.TargetPoint point = new PacketDistributor.TargetPoint(
                to.x, to.y, to.z, 64.0d, bullet.level().dimension());
        if (light.explosion != null && light.explosion.time != null && light.explosion.time > 0) {
            NetworkHandler.CHANNEL.send(PacketDistributor.NEAR.with(() -> point),
                    new ServerMessageGunLight(true, light.explosion.time,
                            orDefault(light.explosion.level_max, 15), orDefault(light.explosion.level_min, 0),
                            com.ssscript.taczfixes.common.util.GunLightColor.parse(light.explosion.color),
                            to.x, to.y, to.z, to.x, to.y, to.z));
        }
        if (light.bullet != null && light.bullet.time != null && light.bullet.time > 0) {
            NetworkHandler.CHANNEL.send(PacketDistributor.NEAR.with(() -> point),
                    new ServerMessageGunLight(false, light.bullet.time,
                            orDefault(light.bullet.level_max, 15), orDefault(light.bullet.level_min, 0),
                            com.ssscript.taczfixes.common.util.GunLightColor.parse(light.bullet.color),
                            start.x, start.y, start.z, to.x, to.y, to.z));
        }
    }

    private static int orDefault(Integer value, int fallback) {
        return value == null ? fallback : value;
    }
}
