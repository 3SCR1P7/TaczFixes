package com.ssscript.taczfixes.common.item;

import com.ssscript.taczfixes.TaczFixesMod;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.ItemNbt;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class FinishBlueprintItem extends Item {
    private static final String FINISH = "Finish";

    public FinishBlueprintItem() {
        super(new Properties().rarity(Rarity.EPIC));
    }

    public static ItemStack create(String id) {
        ItemStack stack = new ItemStack(TaczFixesMod.FINISH_BLUEPRINT.get());
        ItemNbt.mutate(stack, tag -> tag.putString(FINISH, id));
        return stack;
    }

    public String finish(ItemStack stack) {
        CompoundTag tag = ItemNbt.get(stack);
        return tag == null ? "" : tag.getString(FINISH);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String id = finish(stack);
        if (!GunArchive.isCreativeFinish(id)) return;
        String name = id.substring(GunArchive.REACTIVE_PREFIX.length());
        lines.add(Component.translatable("gui.taczfixes.finish." + name).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("item.taczfixes.finish_blueprint.hint").withStyle(ChatFormatting.GRAY));
    }
}
