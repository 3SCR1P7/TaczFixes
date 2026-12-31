package com.ssscript.taczfixes.common.util;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ssscript.taczfixes.common.item.FinishBlueprintItem;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

public final class BlueprintLootModifier extends LootModifier {
    public static final Codec<BlueprintLootModifier> CODEC = RecordCodecBuilder.create(instance ->
            codecStart(instance).and(Codec.STRING.optionalFieldOf("finish", "").forGetter(modifier -> modifier.finish))
                    .apply(instance, BlueprintLootModifier::new));

    private final String finish;

    private BlueprintLootModifier(LootItemCondition[] conditions, String finish) {
        super(conditions);
        this.finish = finish;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        String id = finish;
        if (id.isEmpty()) {
            var finishes = GunArchive.LEGEND_FINISHES;
            id = finishes.get(context.getRandom().nextInt(finishes.size()));
        }
        if (GunArchive.isCreativeFinish(id)) loot.add(FinishBlueprintItem.create(id));
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
