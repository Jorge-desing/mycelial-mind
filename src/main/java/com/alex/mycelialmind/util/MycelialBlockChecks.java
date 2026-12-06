package com.alex.mycelialmind.util;

import com.alex.mycelialmind.registry.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;

/** Common-safe block predicate helpers shared across gameplay entities and client acoustics. */
public final class MycelialBlockChecks {
    private MycelialBlockChecks() {}

    public static boolean isMycelialNode(BlockState state) {
        return state.is(ModBlocks.MYCELIAL_NODE.get())
                || state.is(ModBlocks.INCUBATOR_NODE.get())
                || state.is(ModBlocks.SENTINEL_NODE.get())
                || state.is(ModBlocks.SYMBIOTIC_NODE.get());
    }
}
