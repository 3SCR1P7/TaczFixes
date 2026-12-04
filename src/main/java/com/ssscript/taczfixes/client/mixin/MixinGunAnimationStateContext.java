package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.common.util.GunLuaHelper;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.luaj.vm2.LuaValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * 给 TaCZ 枪械动画状态机上下文补充与逻辑机同名的 Lua 查询函数:
 * getMainhandGun / getOffhandGun / getLevel / getExp / getDurability / getDurabilityMax /
 * getChargePower / getChargePowerMax / getEnchantments / getPlayerFacing / getPlayerTarget /
 * getPlayerPosition / getInput / getDualWieldState / tfGetCustomAttachment。
 *
 * <p>状态机脚本里直接 {@code context:getLevel()} 之类的写法即可；主手枪械上下文读的就是
 * TaCZ 状态机当前绑定的枪械（currentGunItem）。
 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(value = {GunAnimationStateContext.class}, remap = false)
public abstract class MixinGunAnimationStateContext {
    @Shadow(remap = false)
    private ItemStack currentGunItem;

    @Unique
    public String getMainhandGun() {
        return GunLuaHelper.handGunId(Minecraft.getInstance().player, true);
    }

    @Unique
    public String getOffhandGun() {
        return GunLuaHelper.handGunId(Minecraft.getInstance().player, false);
    }

    @Unique
    public int getLevel() {
        return GunLuaHelper.level(this.currentGunItem);
    }

    @Unique
    public int getExp() {
        return GunLuaHelper.exp(this.currentGunItem);
    }

    @Unique
    public int getDurability() {
        return GunLuaHelper.durability(this.currentGunItem);
    }

    @Unique
    public int getDurabilityMax() {
        return GunLuaHelper.durabilityMax(this.currentGunItem);
    }

    @Unique
    public int getChargePower() {
        return GunLuaHelper.chargePower(this.currentGunItem);
    }

    @Unique
    public int getChargePowerMax() {
        return GunLuaHelper.chargePowerMax(this.currentGunItem);
    }

    @Unique
    public LuaValue getEnchantments() {
        return GunLuaHelper.enchantments(this.currentGunItem);
    }

    @Unique
    public LuaValue getPlayerFacing() {
        return GunLuaHelper.facing(Minecraft.getInstance().player);
    }

    @Unique
    public LuaValue getPlayerTarget() {
        return GunLuaHelper.target(Minecraft.getInstance().player);
    }

    @Unique
    public LuaValue getPlayerPosition() {
        return GunLuaHelper.position(Minecraft.getInstance().player);
    }

    @Unique
    public LuaValue getInput() {
        return GunLuaHelper.input(Minecraft.getInstance().player);
    }

    @Unique
    public LuaValue getDualWieldState() {
        return GunLuaHelper.dualWieldState(Minecraft.getInstance().player, this.currentGunItem, false);
    }

    @Unique
    public String tfGetCustomAttachment(String slotId) {
        return GunLuaHelper.customAttachment(this.currentGunItem, slotId);
    }
}
