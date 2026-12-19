package com.ssscript.taczfixes.client.mixin;

import com.ssscript.taczfixes.client.util.ClientZeroingData;
import com.ssscript.taczfixes.client.util.ClientWindData;
import com.tacz.guns.resource.network.CommonNetworkCache;
import com.tacz.guns.resource.network.DataType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(value = CommonNetworkCache.class, remap = false)
public abstract class MixinCommonNetworkCache {
    @Inject(method = "fromNetwork(Ljava/util/Map;)V", at = @At("RETURN"))
    private void taczfixes$loadZeroingDistances(Map<DataType, Map<ResourceLocation, String>> cache, CallbackInfo ci) {
        ClientZeroingData.load(cache.getOrDefault(DataType.ATTACHMENT_DATA, Map.of()));
        ClientWindData.load(cache);
    }

    @Inject(method = "clear", at = @At("RETURN"))
    private void taczfixes$clearZeroingDistances(CallbackInfo ci) {
        ClientZeroingData.clear();
        ClientWindData.clear();
    }
}
