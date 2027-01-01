package com.ssscript.taczfixes.common.handler;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.ssscript.taczfixes.common.config.Config;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.ssscript.taczfixes.common.util.GunArchive.Challenge;
import com.tacz.guns.api.item.IGun;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

final class ChallengeCommand {
    private static final String KEY = "command.taczfixes.challenge.";
    private static final Map<ResourceLocation, Challenge> CHALLENGES = Arrays.stream(Challenge.values())
            .collect(Collectors.toUnmodifiableMap(Challenge::commandId, challenge -> challenge));
    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(
            id -> Component.translatable(KEY + "unknown", id.toString()));

    private ChallengeCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("challenge").requires(source -> source.hasPermission(2) && Config.GUN_CHALLENGES_ENABLED.get())
                .then(action("grant", true))
                .then(action("revoke", false));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> action(String name, boolean grant) {
        return Commands.literal(name).then(Commands.argument("targets", EntityArgument.players())
                .then(Commands.literal("everything").executes(context -> apply(context, grant, null)))
                .then(Commands.literal("only").then(Commands.argument("challenge", ResourceLocationArgument.id())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(CHALLENGES.keySet(), builder))
                        .executes(context -> {
                            ResourceLocation id = ResourceLocationArgument.getId(context, "challenge");
                            Challenge challenge = CHALLENGES.get(id);
                            if (challenge == null) throw UNKNOWN.create(id);
                            return apply(context, grant, challenge);
                        }))));
    }

    private static int apply(CommandContext<CommandSourceStack> context, boolean grant, Challenge only)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        var targets = EntityArgument.getPlayers(context, "targets");
        int changed = 0;
        int unarmed = 0;
        for (ServerPlayer player : targets) {
            ItemStack gun = player.getMainHandItem();
            if (IGun.getIGunOrNull(gun) == null) gun = player.getOffhandItem();
            if (IGun.getIGunOrNull(gun) == null) {
                unarmed++;
                continue;
            }
            if (GunArchive.changeChallenges(gun, only, grant)) {
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
                changed++;
            }
        }
        if (unarmed > 0) source.sendFailure(Component.translatable(KEY + "no_gun", unarmed));
        if (changed > 0) {
            Component scope = only == null ? Component.translatable(KEY + "everything") : only.title();
            Component result = Component.translatable(KEY + (grant ? "grant" : "revoke"), changed, scope);
            source.sendSuccess(() -> result, true);
        } else if (unarmed < targets.size()) {
            source.sendFailure(Component.translatable(KEY + "unchanged"));
        }
        return changed;
    }
}
