package com.ssscript.taczfixes.common.util;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.IGun;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

/**
 * 枪械动画状态机上下文（context）与逻辑机脚本（api）共用的 Lua 查询实现。
 *
 * <p>两边都暴露同名函数，保证枪包作者在状态机脚本与逻辑机脚本里可以写同一套调用：
 * 枪械 id / 等级 / 经验 / 耐久 / 电量 / 附魔 / 玩家朝向·视线·坐标·按键 / 双持状态 / 自定义槽位配件。
 * 状态机侧为了控制对象生命周期而包一层（{@code MixinGunAnimationStateContext}、
 * {@code AttachmentAnimationStateContext}、{@code OffhandGunAnimationContext} 均转调这里）。
 */
public final class GunLuaHelper {
    public static final String EMPTY_GUN_ID = DefaultAssets.EMPTY_GUN_ID.toString();

    private GunLuaHelper() {
    }

    /** 某只手上的枪械 id；不是枪械返回 {@code tacz:empty}。 */
    public static String handGunId(LivingEntity shooter, boolean mainhand) {
        if (shooter == null) {
            return EMPTY_GUN_ID;
        }
        return gunId(mainhand ? shooter.getMainHandItem() : shooter.getOffhandItem());
    }

    /** 物品栈对应的枪械 id；不是枪械返回 {@code tacz:empty}。 */
    public static String gunId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return EMPTY_GUN_ID;
        }
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return EMPTY_GUN_ID;
        }
        ResourceLocation id = gun.getGunId(stack);
        if (id == null || id.equals(DefaultAssets.EMPTY_GUN_ID)) {
            return EMPTY_GUN_ID;
        }
        return id.toString();
    }

    /** 枪械经验等级。 */
    public static int level(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt("GunLevel");
    }

    /** 枪械经验值。 */
    public static int exp(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt("GunLevelExp");
    }

    /** 枪械当前耐久（未配置耐久返回 0）。 */
    public static int durability(ItemStack stack) {
        return DurabilityStorage.get(stack);
    }

    /** 枪械耐久上限（未配置耐久返回 0）。 */
    public static int durabilityMax(ItemStack stack) {
        return DurabilityStorage.getMax(stack);
    }

    /** 枪械当前电量（FE，未配置电量返回 0）。 */
    public static int chargePower(ItemStack stack) {
        return ChargeStorage.get(stack);
    }

    /** 枪械电量上限（FE，未配置电量返回 0）。 */
    public static int chargePowerMax(ItemStack stack) {
        return ChargeStorage.getMax(stack);
    }

    /** 附魔列表 {{id, level}, ...}。 */
    public static LuaValue enchantments(ItemStack stack) {
        LuaTable result = new LuaTable();
        if (stack == null || stack.isEmpty()) {
            return result;
        }
        ListTag list = stack.getEnchantmentTags();
        int index = 1;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String id = entry.getString("id");
            if (id.isEmpty()) {
                continue;
            }
            LuaTable pair = new LuaTable();
            pair.set(1, LuaValue.valueOf(id));
            pair.set(2, LuaValue.valueOf(entry.getInt("lvl")));
            result.set(index++, pair);
        }
        return result;
    }

    /** 玩家面向 {偏航, 俯仰}（与子弹运动角体系一致）。 */
    public static LuaValue facing(LivingEntity shooter) {
        return ShooterLuaHelper.facing(shooter);
    }

    /** 玩家视线指向的方块坐标 {X, Y, Z}，未命中返回 {0,0,0}。 */
    public static LuaValue target(LivingEntity shooter) {
        return ShooterLuaHelper.target(shooter);
    }

    /** 玩家坐标 {X, Y, Z}。 */
    public static LuaValue position(LivingEntity shooter) {
        return ShooterLuaHelper.position(shooter);
    }

    /** 玩家当前按下的按键列表。 */
    public static LuaValue input(LivingEntity shooter) {
        return ShooterLuaHelper.input(shooter);
    }

    /**
     * 双持状态："right"（主手）/ "left"（副手）/ "none"（未双持）。
     *
     * @param currentGun    当前上下文所绑定的枪械；用于无明确主副手标志时判断左右
     * @param knownOffhand  上下文是否确定绑定的是副手枪械
     */
    public static LuaValue dualWieldState(LivingEntity shooter, ItemStack currentGun, boolean knownOffhand) {
        if (shooter == null || !DualWieldEligibility.isDualWielding(shooter)) {
            return LuaValue.valueOf("none");
        }
        if (knownOffhand) {
            return LuaValue.valueOf("left");
        }
        if (currentGun == null || currentGun.isEmpty()) {
            return LuaValue.valueOf("right");
        }
        if (ItemStack.matches(currentGun, shooter.getOffhandItem())
                && !ItemStack.matches(currentGun, shooter.getMainHandItem())) {
            return LuaValue.valueOf("left");
        }
        return LuaValue.valueOf("right");
    }

    /** 当前枪械某个自定义槽位上的配件 id；没有配件返回 {@code tacz:empty}。 */
    public static String customAttachment(ItemStack gun, String slotId) {
        if (gun == null || gun.isEmpty() || slotId == null) {
            return "tacz:empty";
        }
        ResourceLocation id = CustomSlotStorage.getAttachmentId(gun, slotId);
        return id == null ? "tacz:empty" : id.toString();
    }
}
