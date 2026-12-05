package com.ssscript.taczfixes.common.util;

/**
 * 子弹生成时固化的「致密」「破甲」「风爆」数值。
 *
 * <p>由 {@code MixinEntityKineticBulletEnchant} 在子弹构造时按开火那只手的枪械写入，
 * 命中结算/伤害拆分时只读子弹自己的数值，主副手互不干扰，也不会因为切枪/换手而串用。</p>
 */
public interface GunBulletEnchants {
    /** 致密：子弹伤害倍率(1 + 每级16%)。 */
    float taczfixes$densityDamageFactor();

    /** 破甲：转换为绝对伤害的比例 L/(L+2)，未附魔为 0。 */
    float taczfixes$breachAbsoluteRatio();

    /** 风爆：附魔等级，未附魔为 0。 */
    int taczfixes$windBurstLevel();
}
