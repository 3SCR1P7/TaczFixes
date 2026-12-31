package com.ssscript.taczfixes.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ssscript.taczfixes.client.util.attachment.AttachmentAnimationManager;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import com.ssscript.taczfixes.client.util.dual.WeaponGaze;
import com.tacz.guns.api.client.animation.statemachine.AnimationState;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateContext;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把 TaCZ 自身触发到枪械状态机的输入（shoot/reload/cancel_reload/blot/fire_select/inspect/
 * bayonet_* / idle / run / walk / draw / put_away）同时转发给配件状态机。
 *
 * <p>TaCZ 在 LocalPlayerShoot/Reload/Bolt/FireSelect/Inspect/Melee、TickAnimationEvent 等位置
 * 调用 {@code AnimationStateMachine#trigger}，因此从一个入口即可完整覆盖，无需逐个改动玩法类。
 */
@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(value = {AnimationStateMachine.class}, remap = false)
public abstract class MixinAnimationStateMachineTrigger implements WeaponGaze.Inspection {
    @Unique
    private AnimationState<?> taczfixes$inspection;

    // Follow the accepted state, including custom clips and queued stages. A rejected key press has no effect.
    @WrapOperation(method = "trigger", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/client/animation/statemachine/AnimationState;transition(Lcom/tacz/guns/api/client/animation/statemachine/AnimationStateContext;Ljava/lang/String;)Lcom/tacz/guns/api/client/animation/statemachine/AnimationState;"), remap = false)
    private AnimationState<?> taczfixes$watchInspection(AnimationState<?> state, AnimationStateContext context,
                                                        String input, Operation<AnimationState<?>> original) {
        AnimationState<?> next = original.call(state, context, input);
        if (next != null) {
            if (state == taczfixes$inspection) taczfixes$inspection = null;
            if ("inspect".equals(input)) taczfixes$inspection = next;
            if (context instanceof GunAnimationStateContext gun && ("inspect".equals(input)
                    || "reload".equals(input) || "cancel_reload".equals(input) || "draw".equals(input))) {
                var stack = ((MixinGunAnimationStateContextAccessor) gun).taczfixes$getCurrentGunItem();
                ReactiveFinish.input((AnimationStateMachine<?>) (Object) this, stack, input);
            }
        }
        return next;
    }

    @Inject(method = "exit", at = @At("RETURN"), remap = false)
    private void taczfixes$endInspection(CallbackInfo callback) {
        taczfixes$inspection = null;
    }

    @Override
    public boolean taczfixes$isInspecting() {
        return taczfixes$inspection != null;
    }

    @Inject(method = {"trigger"}, at = {@At("HEAD")}, remap = false)
    private void taczfixes$forwardInputToAttachments(String input, CallbackInfo callback) {
        AnimationStateMachine<?> self = (AnimationStateMachine<?>) (Object) this;
        if (!(self.getContext() instanceof GunAnimationStateContext gunContext)) {
            return;
        }
        ItemStack gunItem = ((MixinGunAnimationStateContextAccessor) gunContext).taczfixes$getCurrentGunItem();
        AttachmentAnimationManager.onGunInput(gunItem, input);
    }
}
