package com.ssscript.taczfixes.common.compat;

import me.xjqsh.lrtactical.api.item.IConsumable;
import me.xjqsh.lrtactical.api.item.ICustomItem;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.item.IThrowable;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

public final class LrWeapons {
    private static final boolean LOADED = ModList.get().isLoaded("lrtactical");

    private LrWeapons() {}

    public static boolean loaded() {
        return LOADED;
    }

    public static boolean supports(ItemStack stack) {
        return LOADED && stack != null && !stack.isEmpty() && Api.isWeapon(stack);
    }

    public static boolean isConsumable(ItemStack stack) {
        return LOADED && stack != null && !stack.isEmpty() && Api.isConsumable(stack);
    }

    public static boolean canTrack(ItemStack stack) {
        return LOADED && stack != null && !stack.isEmpty() && Api.canTrack(stack);
    }

    public static net.minecraft.resources.ResourceLocation weaponId(ItemStack stack) {
        return canTrack(stack) ? Api.id(stack) : null;
    }

    public static boolean matches(ItemStack original, ItemStack current) {
        return canTrack(original) && original.is(current.getItem()) && Api.matches(original, current);
    }

    // Resolve optional API types only when LRTactical is installed.
    private static final class Api {
        static net.minecraft.resources.ResourceLocation id(ItemStack stack) {
            return ((ICustomItem) stack.getItem()).getId(stack);
        }

        static boolean canTrack(ItemStack stack) {
            return isWeapon(stack) || isConsumable(stack);
        }

        static boolean isConsumable(ItemStack stack) {
            return stack.getItem() instanceof IConsumable;
        }

        static boolean isWeapon(ItemStack stack) {
            return stack.getItem() instanceof IMeleeWeapon || stack.getItem() instanceof IThrowable;
        }

        static boolean matches(ItemStack original, ItemStack current) {
            ICustomItem weapon = (ICustomItem) original.getItem();
            return weapon.getId(original).equals(weapon.getId(current))
                    && weapon.getDisplayId(original).equals(weapon.getDisplayId(current));
        }
    }
}
