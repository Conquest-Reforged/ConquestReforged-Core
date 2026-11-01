package com.conquestrefabricated.content.treefelling.fabric;

import com.conquestrefabricated.content.treefelling.TreeFelling;
import com.conquestrefabricated.mixin.LeavesBlockInvoker;
import com.mojang.math.Transformation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Leaves coming off a felled tree, on the client: shaken loose as the canopy swings through the air, more the
 * faster it is going, and a handful more where a leaf block breaks against the ground (or the tree pops). Each
 * is a falling-leaf particle coloured as the block was on the tree, or for untinted leaves (cherry petals and
 * the like) the block's own.
 */
@Environment(EnvType.CLIENT)
public final class FellingLeafEffects {

    /** Chance per update of a leaf display letting go of one leaf: a little at rest, more per block it moved. */
    private static final double SHED_BASE = 0.005;
    private static final double SHED_PER_BLOCK = 0.03;
    private static final double SHED_MAX = 0.08;
    /** Chance of a leaf block giving off a leaf as it breaks (or the tree pops). */
    private static final double BURST_CHANCE = 0.35;
    /** The most leaf particles made in one tick, so a big canopy popping all at once doesn't flood the world. */
    private static final int BUDGET_PER_TICK = 60;

    private static final Map<Display.BlockDisplay, Vec3> LAST = new WeakHashMap<>();
    private static long budgetTick = Long.MIN_VALUE;
    private static int budget;

    private FellingLeafEffects() {
    }

    /** Every client tick of every display. */
    public static void tick(Display.BlockDisplay display) {
        BlockState state = fellingLeaf(display);
        if (state == null) {
            return;
        }
        Vec3 now = centre(display);
        Vec3 last = LAST.put(display, now);
        // The server only moves a display every few ticks; between times there's nothing new.
        if (last == null || last.distanceToSqr(now) < 1.0E-6) {
            return;
        }
        RandomSource random = display.level().getRandom();
        double chance = Math.min(SHED_MAX, SHED_BASE + last.distanceTo(now) * SHED_PER_BLOCK);
        if (random.nextDouble() < chance) {
            emit(display, state, now, random);
        }
    }

    /** A display has gone from the client: a leaf block broken on the ground, or the whole tree popping. */
    public static void removed(Display.BlockDisplay display) {
        BlockState state = fellingLeaf(display);
        LAST.remove(display);
        if (state == null) {
            return;
        }
        RandomSource random = display.level().getRandom();
        if (random.nextDouble() < BURST_CHANCE) {
            Vec3 at = centre(display);
            emit(display, state, at.add(random.nextGaussian() * 0.3, random.nextDouble() * 0.5, random.nextGaussian() * 0.3), random);
        }
    }

    /** The leaf block a felled-tree display shows, or null if it isn't one. */
    private static @Nullable BlockState fellingLeaf(Display.BlockDisplay display) {
        if ((display.getGlowColorOverride() & 0xFF000000) != TreeFelling.DISPLAY_MARKER || display.blockRenderState() == null) {
            return null;
        }
        BlockState state = display.blockRenderState().blockState();
        return state.is(BlockTags.LEAVES) ? state : null;
    }

    /** Where the middle of the block shown is now (or where it is heading, which is a few ticks off at most). */
    private static Vec3 centre(Display.BlockDisplay display) {
        Transformation transformation = Display.createTransformation(display.getEntityData());
        Vector3f middle = transformation.getMatrix().transformPosition(0.5F, 0.5F, 0.5F, new Vector3f());
        return display.position().add(middle.x(), middle.y(), middle.z());
    }

    private static void emit(Display.BlockDisplay display, BlockState state, Vec3 at, RandomSource random) {
        if (!(display.level() instanceof ClientLevel level)) {
            return;
        }
        if (budgetTick != level.getGameTime()) {
            budgetTick = level.getGameTime();
            budget = BUDGET_PER_TICK;
        }
        if (budget-- <= 0) {
            return;
        }
        // A tinted leaf is coloured as it was on the tree. The block's own particle would ask the world for the
        // tint where the leaf is now - air, since the tree came down - and come out grey.
        List<BlockTintSource> tints = Minecraft.getInstance().getBlockColors().getTintSources(state);
        if (!tints.isEmpty()) {
            int colour = 0xFF000000 | tints.getFirst().colorInWorld(state, level, origin(display));
            level.addParticle(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, colour),
                    at.x + random.nextGaussian() * 0.25, at.y - 0.4, at.z + random.nextGaussian() * 0.25, 0, 0, 0);
        } else if (state.getBlock() instanceof LeavesBlock leaves) {
            // Untinted ones (cherry petals and the like) have their own particle; it comes from the bottom of
            // the block it is given.
            ((LeavesBlockInvoker) leaves).conquest$spawnFallingLeavesParticle(level, BlockPos.containing(at.x, at.y + 0.5, at.z), random);
        }
    }

    /** Where the block stood in the tree, carried in the display's marker (see {@code FallingTree#marker}). */
    private static BlockPos origin(Display.BlockDisplay display) {
        int marker = display.getGlowColorOverride();
        return display.blockPosition().offset((byte) (marker >> 16), (byte) (marker >> 8), (byte) marker);
    }
}
