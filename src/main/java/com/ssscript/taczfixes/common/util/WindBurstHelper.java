package com.ssscript.taczfixes.common.util;

import com.ssscript.taczfixes.common.config.Config;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 风爆：命中实体时按概率触发原版「风爆」附魔的爆炸效果。
 *
 * <p>参数与 {@code data/minecraft/enchantment/wind_burst.json} 完全一致:
 * 半径 3.5、击退倍率按等级取 1.2 / 1.75 / 2.2(超过 3 级走 1.5 + 0.35×(级-1))、
 * 触发方块交互、风弹爆炸免疫方块标签、gust_emitter_small/large 粒子与
 * entity.wind_charge.wind_burst 音效。爆炸在射手位置生成且不造成伤害,
 * 因此效果就是把射手弹起、并把周围实体推开(和原版一致)。</p>
 *
 * <p>原版风爆要求玩家处于下落状态, 枪械无法满足, 因此这里仅在命中实体时判定;
 * 冷却按玩家计, 触发成功后才开始冷却。</p>
 */
public final class WindBurstHelper {
    private static final float RADIUS = 3.5F;
    private static final LevelBasedValue KNOCKBACK_MULTIPLIER = LevelBasedValue.lookup(
            List.of(1.2F, 1.75F, 2.2F), LevelBasedValue.perLevel(1.5F, 0.35F));
    private static final Map<UUID, Long> LAST_TRIGGER = new ConcurrentHashMap<>();

    private WindBurstHelper() {
    }

    public static void tryTrigger(EntityKineticBullet bullet, LivingEntity shooter) {
        if (!GunEnchantmentHelper.isEnabled() || !(shooter.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        int enchantLevel = ((GunBulletEnchants) bullet).taczfixes$windBurstLevel();
        if (enchantLevel <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        long cooldown = Config.ENCH_WIND_BURST_COOLDOWN_MS.get();
        Long last = LAST_TRIGGER.get(shooter.getUUID());
        if (last != null && now - last < cooldown) {
            return;
        }
        double chance = Config.ENCH_WIND_BURST_CHANCE_PERCENT.get() / 100.0D;
        if (chance <= 0.0D || shooter.getRandom().nextDouble() >= chance) {
            return;
        }
        LAST_TRIGGER.put(shooter.getUUID(), now);
        if (LAST_TRIGGER.size() > 1024) {
            long expireBefore = now - Math.max(cooldown, 60000L);
            LAST_TRIGGER.entrySet().removeIf(entry -> entry.getValue() < expireBefore);
        }
        trigger(serverLevel, shooter, enchantLevel);
    }

    private static void trigger(ServerLevel level, LivingEntity shooter, int enchantLevel) {
        Optional<HolderSet<Block>> immuneBlocks = BuiltInRegistries.BLOCK
                .getTag(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS).map(tag -> tag);
        ExplosionDamageCalculator calculator = new SimpleExplosionDamageCalculator(
                true, false, Optional.of(KNOCKBACK_MULTIPLIER.calculate(enchantLevel)), immuneBlocks);
        Vec3 pos = shooter.position();
        level.explode(null, null, calculator, pos.x, pos.y, pos.z, RADIUS, false,
                Level.ExplosionInteraction.TRIGGER,
                ParticleTypes.GUST_EMITTER_SMALL, ParticleTypes.GUST_EMITTER_LARGE,
                SoundEvents.WIND_CHARGE_BURST);
    }
}
