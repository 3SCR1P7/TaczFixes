package com.ssscript.taczfixes.common.util;

import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

public final class GlassBlockUtil {
    private GlassBlockUtil() {
    }

    public static boolean isGlass(BlockState state) {
        return state.getBlock() instanceof AbstractGlassBlock
                || state.getBlock() instanceof StainedGlassPaneBlock
                || (state.getBlock() instanceof IronBarsBlock
                && NoteBlockInstrument.HAT.equals(state.instrument()));
    }
}
