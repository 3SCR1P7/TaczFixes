package com.ssscript.taczfixes.common.handler;

import com.ssscript.taczfixes.common.util.BlockPenetrationLogic;
import com.ssscript.taczfixes.common.util.RicochetAccess;
import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class BlockPenetrationHandler {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onAmmoHitBlock(AmmoHitBlockEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (event.getAmmo() instanceof RicochetAccess ricochet
                && ricochet.taczfixes$tryRicochet(event.getHitResult())) {
            event.setCanceled(true);
            return;
        }
        if (BlockPenetrationLogic.onBlockHit(event.getAmmo(), event.getHitResult(), event.getState()).passThrough()) {
            event.setCanceled(true);
        }
    }
}
