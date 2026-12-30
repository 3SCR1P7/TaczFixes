package com.ssscript.taczfixes.client.util.camo;

import com.ssscript.taczfixes.common.util.GunArchive.Challenge;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 同一片段仅编译一次。每种奖励传入独立配色、图案、速度和发光系数。 */
final class ChallengeCamos {
    private ChallengeCamos() {}

    static void appendTo(List<CamoDefinition> definitions, String source) {
        for (Challenge challenge : Challenge.values()) {
            Style style = switch (challenge) {
                case MARKSMAN -> new Style(0x414C50, 0xF1C47C, 0, 0.20f, 0.29f);
                case LONG_SHOT -> new Style(0x315180, 0xB6F8FF, 1, 0.20f, 0.29f);
                case THROUGH_WALLS -> new Style(0x4B5057, 0xFFAB43, 2, 0.20f, 0.25f);
                case BANK_SHOT -> new Style(0x211B50, 0xFCEBFF, 3, 0.20f, 0.22f);
                case CLOSE_QUARTERS -> new Style(0x350E1D, 0xFFE896, 4, 0.25f, 0.34f);
                case SHARPSHOOTER -> new Style(0x123E70, 0xE3FDFF, 5, 0.25f, 0.24f);
                case DOUBLE_KILL -> new Style(0x0A2334, 0xA2FFEE, 6, 0.25f, 0.36f);
                case VETERAN -> new Style(0x656A4D, 0xC3B38B, 7, 0, 0);
                case WINTER_OFFENSIVE -> new Style(0xCBD7DF, 0xF7FBFF, 30, 0, 0);
                case DRAGON_SLAYER -> new Style(0x3F236C, 0xFFCE8E, 8, 0.16f, 0.25f);
                case WITHER_HUNTER -> new Style(0x151731, 0xDBF4FF, 9, 0.125f, 0.29f);
                case DEEP_DARK -> new Style(0x113246, 0x94FFE2, 10, 0.24f, 0.34f);
                case ROOKIE -> new Style(0x2B6759, 0xCFE594, 12, 0.20f, 0.14f);
                case EXPERT -> new Style(0x233C77, 0x9ADFFF, 13, 0.20f, 0.21f);
                case BATTLE_HARDENED -> new Style(0x342C32, 0xFFE5A2, 11, 0.14f, 0.19f);
                case TIMELESS -> new Style(0x75302A, 0xFCD68A, 14, 0.20f, 0.23f);
                case WAGER -> new Style(0x56162B, 0xFFDE95, 15, 0.25f, 0.23f);
                case ELBOW -> new Style(0x373B44, 0xF25B32, 16, 0.20f, 0.26f);
                case LAST_ROUND -> new Style(0x201C20, 0xFFE296, 17, 0.25f, 0.32f);
                case FOCUS -> new Style(0x092C36, 0xC6FFF1, 18, 0.20f, 0.18f);
                case ONE_HIT -> new Style(0xE8E4DE, 0xFF2649, 19, 0.25f, 0.43f);
                case STORM_SHOT -> new Style(0x141738, 0xE4EFFF, 21, 0.20f, 0.44f);
                case SKY_HUNTER -> new Style(0x09576C, 0xFFDF8B, 22, 0.20f, 0.23f);
                case JUDGMENT_DAY -> new Style(0x271223, 0xFFF3A4, 23, 0.20f, 0.42f);
                case LEG_MASTER -> new Style(0x123030, 0xD5FF96, 24, 0.20f, 0.29f);
                case POSEIDON -> new Style(0x081B48, 0xDBFAFF, 20, 0.125f, 0.32f);
                case BLIND_SPOT -> new Style(0x071A20, 0xC7FF76, 25, 0.25f, 0.36f);
                case HIGH_GROUND -> new Style(0x48213B, 0xFFE6A5, 26, 0.10f, 0.26f);
                case BELOW_THE_SURFACE -> new Style(0x081B44, 0xBAFFFA, 27, 0.125f, 0.38f);
                case VANISHING_ACT -> new Style(0x321644, 0xFFE3F5, 28, 0.16f, 0.31f);
                case SILENT_NETHER -> new Style(0x210E1C, 0xFFD185, 29, 0.14f, 0.31f);
                // ReactiveFinish registers these skins with their own shader.
                case STARGAZER, RIFT_SHOT, ENCORE, TWILIGHT_OF_KINGS, POLAR_OPPOSITES, LEGEND,
                        BEAT_THE_FUSE, BANK_ARTIST, VOID_WALK, LAST_STAND -> null;
            };
            if (style == null) continue;
            DynamicCamo.Rarity rarity = switch (challenge) {
                case WAGER, LAST_ROUND, ONE_HIT, JUDGMENT_DAY, CLOSE_QUARTERS, DRAGON_SLAYER,
                        POSEIDON, WITHER_HUNTER, DEEP_DARK, BANK_SHOT, BLIND_SPOT, HIGH_GROUND,
                        BELOW_THE_SURFACE, VANISHING_ACT, SILENT_NETHER -> DynamicCamo.Rarity.RARE;
                default -> DynamicCamo.Rarity.NORMAL;
            };
            float[][] params = {rgb(style.base), rgb(style.accent), {style.pattern, style.speed, 0, 0}};
            definitions.add(new CamoDefinition(ResourceLocation.tryParse(challenge.camoId()), challenge.rewardKey(),
                    null, source, 0.72f, style.emissive, params, DynamicCamo.Projection.REWARD, rarity, -1, -1));
        }
    }

    private static float[] rgb(int color) {
        return new float[]{(color >> 16) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, 1};
    }

    private record Style(int base, int accent, int pattern, float speed, float emissive) {}
}
