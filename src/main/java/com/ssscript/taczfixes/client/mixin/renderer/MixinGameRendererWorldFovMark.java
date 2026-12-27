package com.ssscript.taczfixes.client.mixin.renderer;

import com.ssscript.taczfixes.client.handler.ScopeFovTransitionHandler;
import com.ssscript.taczfixes.client.screen.LrRecolorScreen;
import com.ssscript.taczfixes.client.util.BlindFireAnimation;
import com.ssscript.taczfixes.client.util.dual.ThirdPersonAnimationTracker;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 标记 GameRenderer#renderLevel 即将进行的世界层 getFov 调用, 供 FOV 过渡只作用于世界层。 */
@Mixin(GameRenderer.class)
public class MixinGameRendererWorldFovMark {

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void taczfixes$markWorldFov(DeltaTracker deltaTracker, CallbackInfo ci) {
        BlindFireAnimation.beginFrame();
        LrRecolorScreen.updateFrame();
        ThirdPersonAnimationTracker.updateFrame(deltaTracker.getGameTimeDeltaPartialTick(false));
        ScopeFovTransitionHandler.markWorldFovCall();
    }
}
