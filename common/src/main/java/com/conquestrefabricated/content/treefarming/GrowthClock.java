package com.conquestrefabricated.content.treefarming;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/**
 * The time planted trees grow by. Game time, unless a seasons mod gives a level a clock of its own: Conquest Seasons
 * does, on Fabric (see the fabric module's {@code SeasonalGrowthClock}), whose clock stands still in the cold and runs
 * at game speed in summer warmth, place by place. {@link GrowingTrees} measures every stage on its tree's clock.
 */
public interface GrowthClock {

    /** What trees on game time record as their clock. */
    String GAME = "game";

    /**
     * A level's clock, or null to grow on game time.
     *
     * @param id    names the clock and its settings; a tree that grew on another is rebased onto this one
     * @param now   the time at a place, in ticks at full speed
     * @param rate  how fast {@code now} runs at a place at the moment, 0 to 1
     */
    record Clock(String id, ToLongFunction<BlockPos> now, ToDoubleFunction<BlockPos> rate) {
    }

    @Nullable Clock of(ServerLevel level);

    GrowthClock NONE = level -> null;

    static GrowthClock get() {
        return Holder.clock;
    }

    static void use(GrowthClock clock) {
        Holder.clock = clock;
    }

    final class Holder {
        private static volatile GrowthClock clock = NONE;

        private Holder() {
        }
    }
}
