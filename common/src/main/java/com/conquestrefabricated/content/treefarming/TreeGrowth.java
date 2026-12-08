package com.conquestrefabricated.content.treefarming;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.Nullable;

/**
 * Whatever grows a planted sapling into real trees. Conquest of Arborea does, on Fabric: it owns the tree
 * schematics, so it picks each stage's tree, checks it has room and pastes it (see the fabric module's
 * {@code ArboreaTreeGrowth}). Without it, {@link #NONE} grows nothing and saplings are planted as ordinary ones.
 */
public interface TreeGrowth {

    /** How many tree stages a species grows through after the sapling; 0 if it can't be grown. */
    int stages(ServerLevel level, String species);

    /**
     * Grows the tree at {@code base} (the block a sapling was planted in) to {@code stage}, 1 being the first tree.
     *
     * @param previous the schematic now standing there, or null if it is still a sapling
     * @param seed     picks the schematic, so a stage that fails for room picks the same tree next time
     */
    Outcome grow(ServerLevel level, BlockPos base, String species, int stage, Rotation rotation, @Nullable String previous, long seed);

    /**
     * Grows the tree at {@code base} part of the way into {@code stage}, block by block: the steps after the first
     * {@code from} up to {@code progress} (0 to 1) of the stage. Without a provider that grows block by block, the whole
     * tree at once.
     */
    default Progress step(ServerLevel level, BlockPos base, String species, int stage, Rotation rotation, @Nullable String previous,
                          long seed, int from, double progress) {
        Outcome outcome = grow(level, base, species, stage, rotation, previous, seed);
        return new Progress(outcome.result(), outcome.schematic(), 1, 1);
    }

    enum Result {
        /** The tree stands at its new stage. */
        GROWN,
        /** Partway into its new stage, block by block. */
        GROWING,
        /** Something is in the way of its trunk or branches: try again later. */
        BLOCKED,
        /** Part of where it would grow isn't loaded: try again soon. */
        UNLOADED,
        /** The tree that was there has been cut down or broken up. */
        GONE,
        /** Nothing to grow it into (unknown species, no schematics). */
        MISSING
    }

    /** @param schematic the tree now standing, when {@link Result#GROWN} */
    record Outcome(Result result, @Nullable String schematic) {
        public static Outcome of(Result result) {
            return new Outcome(result, null);
        }
    }

    /**
     * @param schematic the tree growing (or grown)
     * @param applied   steps of the stage now done
     * @param total     steps the stage has
     */
    record Progress(Result result, @Nullable String schematic, int applied, int total) {
    }

    TreeGrowth NONE = new TreeGrowth() {
        @Override
        public int stages(ServerLevel level, String species) {
            return 0;
        }

        @Override
        public Outcome grow(ServerLevel level, BlockPos base, String species, int stage, Rotation rotation, @Nullable String previous, long seed) {
            return Outcome.of(Result.MISSING);
        }
    };

    static TreeGrowth get() {
        return Holder.growth;
    }

    static void use(TreeGrowth growth) {
        Holder.growth = growth;
    }

    final class Holder {
        private static volatile TreeGrowth growth = NONE;

        private Holder() {
        }
    }
}
