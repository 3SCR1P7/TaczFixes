package com.ssscript.taczfixes.client.handler;

import com.mojang.blaze3d.platform.InputConstants;
import com.ssscript.taczfixes.client.screen.GunArchiveScreen;
import com.tacz.guns.api.item.IGun;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

public final class GunArchiveInput {
    public static final KeyMapping OPEN = new KeyMapping("key.taczfixes.gun_archive", KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_S, "key.categories.taczfixes");

    private static boolean inventory(Screen screen) {
        return screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen;
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (inventory(Minecraft.getInstance().screen) && !OPEN.isUnbound()
                && IGun.getIGunOrNull(event.getItemStack()) != null) {
            event.getToolTip().add(Component.translatable("gui.taczfixes.archive.hint", OPEN.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    @SubscribeEvent
    public void key(ScreenEvent.KeyPressed.Pre event) {
        if (OPEN.isActiveAndMatches(InputConstants.getKey(event.getKeyCode(), event.getScanCode()))
                && open(event.getScreen())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if (OPEN.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))
                && open(event.getScreen())) event.setCanceled(true);
    }

    private boolean open(Screen screen) {
        if (!inventory(screen) || screen.getFocused() instanceof EditBox || OPEN.isUnbound()) return false;
        AbstractContainerScreen<?> inventory = (AbstractContainerScreen<?>) screen;
        Slot slot = inventory.getSlotUnderMouse();
        if (slot == null || !inventory.getMenu().getCarried().isEmpty()) return false;
        ItemStack stack = slot.getItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return false;
        Minecraft.getInstance().setScreen(new GunArchiveScreen(screen, stack, gun));
        return true;
    }
}
