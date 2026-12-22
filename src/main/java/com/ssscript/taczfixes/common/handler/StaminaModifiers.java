package com.ssscript.taczfixes.common.handler;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;

final class StaminaModifiers {
    private StaminaModifiers() {}

    static void apply(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double configured) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        double delta = configured - instance.getBaseValue();
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null) {
            if (Math.abs(existing.amount() - delta) < 1.0E-6) return;
            instance.removeModifier(existing);
        }
        if (Math.abs(delta) > 1.0E-6) {
            instance.addTransientModifier(new AttributeModifier(id, delta,
                    AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
