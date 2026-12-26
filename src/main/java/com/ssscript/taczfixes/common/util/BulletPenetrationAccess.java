package com.ssscript.taczfixes.common.util;

public interface BulletPenetrationAccess {
    BlockPenetrationLogic.PenetrationState taczfixes$getPenetrationState();

    void taczfixes$setPenetrationState(BlockPenetrationLogic.PenetrationState state);

    BlockPenetrationLogic.ImpactStamp taczfixes$getBlockImpact();

    void taczfixes$setBlockImpact(BlockPenetrationLogic.ImpactStamp impact);

    void taczfixes$setPenetrationDamageMultiplier(float multiplier);

    double taczfixes$getPenetrationAbilityMultiplier();

    double taczfixes$getPenetrationRandomMultiplier();

    double taczfixes$getPierceDamageReduction();

    int taczfixes$getPierceForBudget();

    void taczfixes$beginPenetrationTick();

    void taczfixes$restorePierceForBlock();

    void taczfixes$setBlockPenetrationOutcome(boolean attempted, boolean penetrated);

    boolean taczfixes$wasBlockPenetrationAttempted();

    boolean taczfixes$wasLastBlockPenetrated();

    boolean taczfixes$hasPenetratedBlock();

    boolean taczfixes$hasRicocheted();

    boolean taczfixes$wasEntityPenetrationAttempted();

    boolean taczfixes$canContinueAfterEntity();
}
