package com.ssscript.taczfixes.common.network;

import com.ssscript.taczfixes.client.render.KillEffectRenderer;
import com.ssscript.taczfixes.common.util.GunArchive.KillEffect;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public record ServerMessageKillEffect(KillEffect effect, Vec3 position, float scale) {
    public static void broadcast(ServerPlayer shooter, LivingEntity target, KillEffect effect, float sizeMultiplier) {
        float scale = target.getType() == EntityType.ENDER_DRAGON ? 3.6f : target instanceof ServerPlayer ? 1f : 1.5f;
        var message = new ServerMessageKillEffect(effect, target.position(), scale * sizeMultiplier);
        for (ServerPlayer viewer : shooter.serverLevel().players()) {
            if (viewer == shooter || viewer.distanceToSqr(target) <= 128 * 128) {
                NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), message);
            }
        }
    }

    public static void encode(ServerMessageKillEffect message, FriendlyByteBuf buf) {
        // Older clients decode the original payload as NONE and skip the trailing finish effect.
        buf.writeEnum(message.effect.followsFinish() ? KillEffect.NONE : message.effect);
        buf.writeDouble(message.position.x);
        buf.writeDouble(message.position.y);
        buf.writeDouble(message.position.z);
        buf.writeFloat(message.scale);
        // Clients that know the first four legend effects also need a safe NONE fallback.
        if (message.effect.usesExtendedId()) buf.writeEnum(KillEffect.NONE);
        if (message.effect.followsFinish()) buf.writeEnum(message.effect);
    }

    public static ServerMessageKillEffect decode(FriendlyByteBuf buf) {
        KillEffect effect = buf.readEnum(KillEffect.class);
        Vec3 position = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        float scale = buf.readFloat();
        while (effect == KillEffect.NONE && buf.isReadable()) effect = buf.readEnum(KillEffect.class);
        return new ServerMessageKillEffect(effect, position, scale);
    }

    public static void handle(ServerMessageKillEffect message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> KillEffectRenderer.spawn(message.effect, message.position, message.scale));
        context.setPacketHandled(true);
    }
}
