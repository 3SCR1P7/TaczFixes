package com.ssscript.taczfixes.client.mixin;

import com.mojang.blaze3d.audio.Channel;
import com.ssscript.taczfixes.client.util.ConfigAudioPreview;
import com.ssscript.taczfixes.client.util.NoiseState;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.EXTEfx;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Channel.class)
public abstract class MixinChannelNoise implements ConfigAudioPreview.ChannelFilter {
    @Shadow @Final private int source;
    @Shadow public abstract void setVolume(float volume);

    @Unique private float taczfixes$baseVolume = 1.0F;
    @Unique private float taczfixes$appliedVolumeMultiplier = 1.0F;
    @Unique private int taczfixes$noiseFilter;
    @Unique private int taczfixes$filterType;
    @Unique private float taczfixes$appliedNoise;
    @Unique private float taczfixes$appliedSoundProofing;
    @Unique private boolean taczfixes$filterAttached;
    @Unique private boolean taczfixes$filterUnavailable;
    @Unique private boolean taczfixes$bandPassUnavailable;
    @Unique private boolean taczfixes$lowPassUnavailable;
    @Unique private boolean taczfixes$preview;

    @ModifyVariable(method = "setVolume", at = @At("HEAD"), argsOnly = true)
    private float taczfixes$applySoundProofingVolume(float volume) {
        taczfixes$baseVolume = volume;
        taczfixes$appliedVolumeMultiplier = taczfixes$preview ? 1.0F : NoiseState.soundProofingVolumeMultiplier();
        return volume * taczfixes$appliedVolumeMultiplier;
    }

    @Inject(method = {"play", "updateStream"}, at = @At("HEAD"))
    private void taczfixes$updateAudioEffects(CallbackInfo ci) {
        if (taczfixes$preview) {
            return;
        }
        if (taczfixes$appliedVolumeMultiplier != NoiseState.soundProofingVolumeMultiplier()) {
            setVolume(taczfixes$baseVolume);
        }

        taczfixes$applyFilter(NoiseState.filterIntensity(), NoiseState.soundProofingFilterIntensity());
    }

    @Override
    public void taczfixes$setPreviewFilter(float noise, float soundProofing) {
        taczfixes$preview = true;
        setVolume(taczfixes$baseVolume);
        taczfixes$applyFilter(noise, soundProofing);
    }

    @Unique
    private void taczfixes$applyFilter(float intensity, float soundProofing) {
        if (taczfixes$filterUnavailable
                || (intensity == taczfixes$appliedNoise && soundProofing == taczfixes$appliedSoundProofing)) {
            return;
        }
        taczfixes$appliedNoise = intensity;
        taczfixes$appliedSoundProofing = soundProofing;

        boolean bandPass = intensity > 0.0F && !taczfixes$bandPassUnavailable;
        if (bandPass && !taczfixes$selectFilterType(EXTEfx.AL_FILTER_BANDPASS)) {
            taczfixes$bandPassUnavailable = true;
            bandPass = false;
        }

        float soundProofingHighGain = 1.0F - 0.92F * soundProofing;
        if (bandPass) {
            // A source has one direct filter, so multiply the two high-frequency gains.
            float noiseHighGain = Math.max(0.0F, 1.0F - 0.92F * intensity);
            EXTEfx.alFilterf(taczfixes$noiseFilter, EXTEfx.AL_BANDPASS_GAIN, Math.max(0.0F, 1.0F - 0.25F * intensity));
            EXTEfx.alFilterf(taczfixes$noiseFilter, EXTEfx.AL_BANDPASS_GAINLF, Math.max(0.0F, 1.0F - 0.70F * intensity));
            EXTEfx.alFilterf(taczfixes$noiseFilter, EXTEfx.AL_BANDPASS_GAINHF, noiseHighGain * soundProofingHighGain);
        } else if (soundProofing > 0.0F && !taczfixes$lowPassUnavailable) {
            if (taczfixes$selectFilterType(EXTEfx.AL_FILTER_LOWPASS)) {
                EXTEfx.alFilterf(taczfixes$noiseFilter, EXTEfx.AL_LOWPASS_GAINHF, soundProofingHighGain);
            } else {
                taczfixes$lowPassUnavailable = true;
            }
        }

        if (bandPass || (soundProofing > 0.0F && !taczfixes$lowPassUnavailable)) {
            AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, taczfixes$noiseFilter);
            taczfixes$filterAttached = true;
        } else if (taczfixes$filterAttached) {
            AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
            taczfixes$filterAttached = false;
        }
    }

    @Unique
    private boolean taczfixes$selectFilterType(int type) {
        if (taczfixes$filterUnavailable) {
            return false;
        }
        if (taczfixes$noiseFilter == 0) {
            if (AL.getCapabilities().ALC_EXT_EFX) {
                taczfixes$noiseFilter = EXTEfx.alGenFilters();
            }
            if (taczfixes$noiseFilter == 0) {
                taczfixes$filterUnavailable = true;
                return false;
            }
        }
        if (taczfixes$filterType != type) {
            EXTEfx.alFilteri(taczfixes$noiseFilter, EXTEfx.AL_FILTER_TYPE, type);
            if (EXTEfx.alGetFilteri(taczfixes$noiseFilter, EXTEfx.AL_FILTER_TYPE) != type) {
                AL10.alGetError();
                return false;
            }
            taczfixes$filterType = type;
        }
        return true;
    }

    @Inject(method = "destroy", at = @At("TAIL"))
    private void taczfixes$releaseNoiseFilter(CallbackInfo ci) {
        if (taczfixes$noiseFilter != 0) {
            EXTEfx.alDeleteFilters(taczfixes$noiseFilter);
            taczfixes$noiseFilter = 0;
        }
    }
}
