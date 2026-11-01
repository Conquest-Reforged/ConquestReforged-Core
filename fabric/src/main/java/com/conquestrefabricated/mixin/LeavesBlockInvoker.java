package com.conquestrefabricated.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reaches a leaf block's own falling-leaf particle. An access widener can't open it: Conquest's leaves override
 * it as protected, and a public method can't be overridden with less access.
 */
@Mixin(LeavesBlock.class)
public interface LeavesBlockInvoker {

    @Invoker("spawnFallingLeavesParticle")
    void conquest$spawnFallingLeavesParticle(Level level, BlockPos pos, RandomSource random);
}
