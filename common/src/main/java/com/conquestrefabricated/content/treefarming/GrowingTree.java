package com.conquestrefabricated.content.treefarming;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.Rotation;

/**
 * One planted sapling on its way to being a tree, remembered by {@link GrowingTrees} until its last stage.
 *
 * <p>A tree is always growing into its next stage, block by block: the stage began at {@code start} and takes
 * {@code span} ticks, and {@code applied} of its {@code total} steps are done ({@code total} 0 until the first step,
 * when Arborea says how many there are). Times are on the tree's {@code clock} (see {@link GrowthClock}): game time, or a
 * seasons mod's growing time, which only runs while it is warm enough.</p>
 *
 * @param pos       the block the sapling was planted in, as {@link net.minecraft.core.BlockPos#asLong}; the trunk's
 *                  base stands there once it is a tree
 * @param sapling   the sapling block's id, to tell it is still there before the first tree
 * @param stage     0 while a sapling, then the tree stage standing
 * @param schematic the tree standing, empty while a sapling
 * @param rotation  which way the tree is turned - the same at every stage
 * @param due       time of the next thing to do: the next step, or a retry
 * @param seed      picks each stage's tree and the order it grows in
 * @param start     time the stage now growing began
 * @param span      ticks the stage now growing takes
 * @param applied   steps of that stage done
 * @param total     steps that stage has; 0 until it has begun
 * @param pace      ticks per stage for this tree alone (the {@code /conquest tree plant} command's), 0 for the config's
 * @param clock     the clock {@code due} and {@code start} are on: {@link GrowthClock#GAME} or a seasons clock's id
 */
public record GrowingTree(long pos, String species, String sapling, int stage, String schematic, Rotation rotation,
                          long due, long seed, long start, long span, int applied, int total, long pace, String clock) {

    public static final Codec<GrowingTree> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("pos").forGetter(GrowingTree::pos),
            Codec.STRING.fieldOf("species").forGetter(GrowingTree::species),
            Codec.STRING.fieldOf("sapling").forGetter(GrowingTree::sapling),
            Codec.INT.fieldOf("stage").forGetter(GrowingTree::stage),
            Codec.STRING.optionalFieldOf("schematic", "").forGetter(GrowingTree::schematic),
            Rotation.CODEC.fieldOf("rotation").forGetter(GrowingTree::rotation),
            Codec.LONG.fieldOf("due").forGetter(GrowingTree::due),
            Codec.LONG.fieldOf("seed").forGetter(GrowingTree::seed),
            // Added with block-by-block growth: trees saved before it start their next stage at their old due time.
            Codec.LONG.optionalFieldOf("start", -1L).forGetter(GrowingTree::start),
            Codec.LONG.optionalFieldOf("span", 0L).forGetter(GrowingTree::span),
            Codec.INT.optionalFieldOf("applied", 0).forGetter(GrowingTree::applied),
            Codec.INT.optionalFieldOf("total", 0).forGetter(GrowingTree::total),
            Codec.LONG.optionalFieldOf("pace", 0L).forGetter(GrowingTree::pace),
            // Added with seasons: every tree saved before them grew on game time.
            Codec.STRING.optionalFieldOf("clock", GrowthClock.GAME).forGetter(GrowingTree::clock)
    ).apply(i, GrowingTree::new));

    /**
     * Saved before block-by-block growth, with no stage timing yet. Told by its span: every stage since has one, while
     * its start may be anything, below zero too (a tree moved onto a seasonal clock, whose time began near zero).
     */
    public boolean legacy() {
        return span <= 0;
    }

    /** Whether the stage now growing has taken its first step. */
    public boolean begun() {
        return total > 0;
    }

    public GrowingTree dueAt(long due) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, due, seed, start, span, applied, total, pace, clock);
    }

    /** Partway through the stage now growing. */
    public GrowingTree stepped(int applied, int total, long due) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, due, seed, start, span, applied, total, pace, clock);
    }

    /** {@code stage} reached and standing as {@code schematic}; the next stage begins at {@code start}. */
    public GrowingTree reached(int stage, String schematic, long start, long span) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, start, seed, start, span, 0, 0, pace, clock);
    }

    /** The stage's clock held back by {@code ticks} (it had no room), to try again at {@code due}. */
    public GrowingTree held(long ticks, long due) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, due, seed, start + ticks, span, applied, total, pace, clock);
    }

    /** The stage begun afresh at {@code start} on {@code clock}, taking {@code span} (a tree saved before block-by-block growth). */
    public GrowingTree begunAt(long start, long span, String clock) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, start, seed, start, span, 0, 0, pace, clock);
    }

    /**
     * The same tree moved onto another clock, its progress kept: as far through its stage as it was (by its steps once
     * begun, by its time before that), due now. A stage still waiting to begin keeps its wait.
     *
     * @param now    the time on the new clock
     * @param oldNow the time on the tree's old clock, or -1 if that clock can't be read any more (its mod removed, its
     *               settings changed)
     */
    public GrowingTree onClock(String clock, long now, long oldNow) {
        long newStart;
        if (begun()) {
            newStart = now - Math.round(span * (applied / (double) total));
        } else if (oldNow >= 0 && start > oldNow) {
            newStart = now + (start - oldNow);
        } else if (oldNow >= 0 && span > 0) {
            newStart = now - Math.min(span, oldNow - start);
        } else {
            newStart = now;
        }
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, Math.max(now, newStart), seed,
                newStart, span, applied, total, pace, clock);
    }
}
