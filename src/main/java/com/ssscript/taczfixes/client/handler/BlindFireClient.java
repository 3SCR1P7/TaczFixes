package com.ssscript.taczfixes.client.handler;

import com.ssscript.taczfixes.client.util.AimingStaminaClientState;
import com.ssscript.taczfixes.client.util.BlindFireAnimation;
import com.ssscript.taczfixes.common.network.ClientMessageBlindFire;
import com.ssscript.taczfixes.common.network.NetworkHandler;
import com.ssscript.taczfixes.common.util.BlindFire;
import com.ssscript.taczfixes.common.util.DualWieldStackId;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.event.common.GunFireEvent;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.glfw.GLFW;

public final class BlindFireClient {
    public static final KeyMapping KEY = new KeyMapping("key.taczfixes.blind_fire", GLFW.GLFW_KEY_X,
            "key.categories.taczfixes");
    private static LocalPlayer lastPlayer;
    private static ClientLevel lastLevel;
    private static boolean lastSent;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        updateInput();
    }

    @SubscribeEvent
    public void onGunFire(GunFireEvent event) {
        if (!event.getLogicalSide().isClient() || !(event.getShooter() instanceof Player player)
                || !BlindFire.isRequested(player)) return;
        Minecraft mc = Minecraft.getInstance();
        var fired = event.getGunItemStack();
        mc.execute(() -> {
            if (player.level() == mc.level && DualWieldStackId.matches(fired, player.getMainHandItem())) {
                BlindFireAnimation.onShot(player);
            }
        });
    }

    public static void updateInput() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) return;
        LocalPlayer player = mc.player;
        boolean newContext = player != lastPlayer || mc.level != lastLevel;
        if (newContext) {
            if (lastPlayer != null) BlindFire.setActive(lastPlayer, false);
            lastPlayer = player;
            lastLevel = mc.level;
        }
        if (player == null || mc.getConnection() == null) {
            lastSent = false;
            return;
        }
        boolean requested = mc.screen == null && KEY.isDown() && BlindFire.canUse(player) && hasStamina(player);
        if (requested == lastSent && !newContext) return;
        BlindFire.setActive(player, requested);
        lastSent = requested;
        NetworkHandler.CHANNEL.sendToServer(new ClientMessageBlindFire(requested));
        if (requested) {
            IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
            if (operator.isAim()) operator.aim(false);
        }
    }

    public static void receive(int id, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(id) instanceof Player player && (player != mc.player || !active)) {
            BlindFire.setActive(player, active);
        }
    }

    private static boolean hasStamina(LocalPlayer player) {
        var stack = player.getMainHandItem();
        if (!BlindFire.consumesStamina(stack)) return true;
        if (BlindFire.isRequested(player)) return AimingStaminaClientState.getStamina() != 0f;
        return AimingStaminaClientState.hasStaminaToAim(stack);
    }
}
