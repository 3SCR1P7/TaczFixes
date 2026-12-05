package com.ssscript.taczfixes.client.mixin;

import com.tacz.guns.client.resource.ClientIndexManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeTabs.class)
public abstract class MixinCreativeModeTabsGunPacks {
    @Shadow
    private static CreativeModeTab.ItemDisplayParameters CACHED_PARAMETERS;

    @Unique
    private static long taczfixes$lastGunPackRevision = Long.MIN_VALUE;

    @Inject(method = "tryRebuildTabContents", at = @At("HEAD"))
    private static void taczfixes$refreshAfterGunPackReload(FeatureFlagSet features, boolean hasPermissions,
                                                             HolderLookup.Provider registries,
                                                             CallbackInfoReturnable<Boolean> callback) {
        long revision = ClientIndexManager.resourceRevision();
        if (revision != taczfixes$lastGunPackRevision) {
            CACHED_PARAMETERS = null;
            taczfixes$lastGunPackRevision = revision;
        }
    }
}
