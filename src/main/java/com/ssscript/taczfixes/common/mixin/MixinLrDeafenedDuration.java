package com.ssscript.taczfixes.common.mixin;

import com.ssscript.taczfixes.TaczFixesMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class MixinLrDeafenedDuration {
    @Unique
    private static final ResourceLocation taczfixes$DEAFENED_ID =
            ResourceLocation.fromNamespaceAndPath("lrtactical", "deafened");

    @ModifyVariable(
            method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"),
            argsOnly = true
    )
    private MobEffectInstance taczfixes$shortenDeafened(MobEffectInstance effect) {
        if (!((Object) this instanceof ServerPlayer player) || effect.getDuration() <= 1
                || !taczfixes$DEAFENED_ID.equals(ForgeRegistries.MOB_EFFECTS.getKey(effect.getEffect()))) {
            return effect;
        }

        double soundProofing = player.getAttributeValue(TaczFixesMod.SOUND_PROOFING_ATTRIBUTE.get());
        int duration = Math.max(1, (int) Math.round(effect.getDuration() * (1.0D - 0.8D * soundProofing)));
        if (duration == effect.getDuration()) {
            return effect;
        }

        MobEffectInstance shortened = new MobEffectInstance(
                effect.getEffect(), duration, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon());
        shortened.setCurativeItems(effect.getCurativeItems());
        return shortened;
    }
}
