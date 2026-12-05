package com.ssscript.taczfixes.common.mixin.bullet;

import com.ssscript.taczfixes.common.util.GunBulletEnchants;
import com.ssscript.taczfixes.common.util.GunEnchantmentHelper;
import com.ssscript.taczfixes.common.util.OverloadDamage;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityKineticBullet.class)
public class MixinEntityKineticBulletLevelDamage {
    /** 子弹生成时携带当前这一发的「超载」倍率(按开火的手分开), 命中伤害只读子弹自己的倍率。 */
    @Inject(method = "<init>", at = @At("RETURN"), require = 0, remap = false)
    private void taczfixes$stampOverloadFactor(CallbackInfo ci) {
        EntityKineticBullet bullet = (EntityKineticBullet) (Object) this;
        if (bullet.getOwner() instanceof LivingEntity shooter) {
            OverloadDamage.stampBullet(bullet, shooter);
        }
    }

    @Inject(method = "getDamage", at = @At("RETURN"), cancellable = true, remap = false)
    private void taczfixes$applyLevelAndRiptide(Vec3 hitPos, CallbackInfoReturnable<Float> cir) {
        Entity owner = ((EntityKineticBullet) (Object) this).getOwner();
        if (!(owner instanceof LivingEntity shooter)) {
            return;
        }
        float factor = 1.0f;
        if (GunEnchantmentHelper.isEnabled()) {
            factor *= GunEnchantmentHelper.getRiptideDamageFactor(shooter);
            factor *= OverloadDamage.getBulletFactor((EntityKineticBullet) (Object) this);
            factor *= ((GunBulletEnchants) (Object) this).taczfixes$densityDamageFactor();
        }
        if (factor != 1.0f) {
            cir.setReturnValue(cir.getReturnValue() * factor);
        }
    }
}
