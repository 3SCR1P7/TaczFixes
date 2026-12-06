package com.ssscript.taczfixes.common.util;

import net.minecraft.world.phys.BlockHitResult;

public interface RicochetAccess {
    boolean taczfixes$tryRicochet(BlockHitResult result);

    boolean taczfixes$wasRicocheted(BlockHitResult result);
}
