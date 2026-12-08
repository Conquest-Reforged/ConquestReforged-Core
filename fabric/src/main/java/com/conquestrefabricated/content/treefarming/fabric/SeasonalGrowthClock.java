package com.conquestrefabricated.content.treefarming.fabric;

import com.conquestrefabricated.content.treefarming.GrowthClock;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/**
 * A growth clock from Conquest Seasons, through its Fabric entrypoint {@value #ENTRYPOINT}: a
 * {@code Function<ServerLevel, Map<String, Object>>} answering, for a level it keeps seasons in, {@code id} (a String),
 * {@code clock} (a {@code ToLongFunction<BlockPos>}) and {@code rate} (a {@code ToDoubleFunction<BlockPos>}), and null
 * for any other. Only JDK and vanilla types cross, so neither mod needs the other to compile; without it trees grow on
 * game time.
 */
final class SeasonalGrowthClock implements GrowthClock {

    static final String ENTRYPOINT = "conquest-growth-clock";
    private static final Logger LOGGER = LoggerFactory.getLogger("Conquest Tree Farming");

    private volatile @Nullable List<Function<ServerLevel, Map<String, Object>>> providers;
    /** The last answer and what was made of it: a provider answers the same map until something changes. */
    private @Nullable Map<String, Object> lastAnswer;
    private @Nullable Clock lastClock;

    @Override
    @SuppressWarnings("unchecked")
    public synchronized @Nullable Clock of(ServerLevel level) {
        for (Function<ServerLevel, Map<String, Object>> provider : providers()) {
            Map<String, Object> answer;
            try {
                answer = provider.apply(level);
            } catch (RuntimeException e) {
                LOGGER.error("Growth clock provider {} failed", provider.getClass().getName(), e);
                continue;
            }
            if (answer == null) {
                continue;
            }
            if (answer == lastAnswer) {
                return lastClock;
            }
            if (answer.get("id") instanceof String id && answer.get("clock") instanceof ToLongFunction<?> now) {
                ToDoubleFunction<BlockPos> rate = answer.get("rate") instanceof ToDoubleFunction<?> r ? (ToDoubleFunction<BlockPos>) r : pos -> 1.0;
                lastAnswer = answer;
                lastClock = new Clock(id, (ToLongFunction<BlockPos>) now, rate);
                return lastClock;
            }
        }
        return null;
    }

    /** Lets go of the last level's clock (the server stopped). */
    synchronized void clear() {
        lastAnswer = null;
        lastClock = null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Function<ServerLevel, Map<String, Object>>> providers() {
        List<Function<ServerLevel, Map<String, Object>>> found = providers;
        if (found == null) {
            List raw = FabricLoader.getInstance().getEntrypoints(ENTRYPOINT, Function.class);
            found = List.copyOf(raw);
            providers = found;
            LOGGER.info("Growth clocks: {}", found.isEmpty() ? "none, trees grow on game time" : found.size());
        }
        return found;
    }
}
