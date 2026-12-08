package com.conquestrefabricated.content.treefarming.fabric;

import com.conquestrefabricated.content.treefarming.TreeGrowth;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

/**
 * Trees grown by Conquest of Arborea, through its Fabric entrypoint {@value #ENTRYPOINT}: a
 * {@code BiFunction<ServerLevel, CompoundTag, CompoundTag>} taking a request and answering it. Only JDK and vanilla
 * types cross, so neither mod needs the other to compile, and without Arborea there are simply no providers.
 *
 * <ul>
 *   <li>{@code {op: "stages", species}} answers {@code {stages}}, 0 if it can't grow that species;</li>
 *   <li>{@code {op: "grow", species, stage, x, y, z, rotation, seed, previous?}} answers {@code {result, schematic?}},
 *   the result being one of {@link TreeGrowth.Result}'s names in lower case.</li>
 * </ul>
 */
final class ArboreaTreeGrowth implements TreeGrowth {

    static final String ENTRYPOINT = "conquest-tree-growth";
    private static final Logger LOGGER = LoggerFactory.getLogger("Conquest Tree Farming");

    private volatile @Nullable List<BiFunction<ServerLevel, CompoundTag, CompoundTag>> providers;

    @Override
    public int stages(ServerLevel level, String species) {
        CompoundTag request = new CompoundTag();
        request.putString("op", "stages");
        request.putString("species", species);
        int stages = 0;
        for (BiFunction<ServerLevel, CompoundTag, CompoundTag> provider : providers()) {
            CompoundTag answer = ask(provider, level, request);
            if (answer != null) {
                stages = Math.max(stages, answer.getIntOr("stages", 0));
            }
        }
        return stages;
    }

    @Override
    public Outcome grow(ServerLevel level, BlockPos base, String species, int stage, Rotation rotation, @Nullable String previous, long seed) {
        CompoundTag request = new CompoundTag();
        request.putString("op", "grow");
        request.putString("species", species);
        request.putInt("stage", stage);
        request.putInt("x", base.getX());
        request.putInt("y", base.getY());
        request.putInt("z", base.getZ());
        request.putString("rotation", rotation.getSerializedName());
        request.putLong("seed", seed);
        if (previous != null && !previous.isEmpty()) {
            request.putString("previous", previous);
        }
        for (BiFunction<ServerLevel, CompoundTag, CompoundTag> provider : providers()) {
            CompoundTag answer = ask(provider, level, request);
            if (answer == null) {
                continue;
            }
            Result result;
            try {
                result = Result.valueOf(answer.getStringOr("result", "missing").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                result = Result.MISSING;
            }
            if (result != Result.MISSING) {
                String schematic = answer.getStringOr("schematic", "");
                return new Outcome(result, schematic.isEmpty() ? null : schematic);
            }
        }
        return Outcome.of(Result.MISSING);
    }

    @Override
    public Progress step(ServerLevel level, BlockPos base, String species, int stage, Rotation rotation, @Nullable String previous,
                         long seed, int from, double progress) {
        CompoundTag request = growRequest(base, species, stage, rotation, previous, seed);
        request.putInt("from", from);
        request.putDouble("progress", progress);
        for (BiFunction<ServerLevel, CompoundTag, CompoundTag> provider : providers()) {
            CompoundTag answer = ask(provider, level, request);
            if (answer == null) {
                continue;
            }
            Result result = result(answer);
            if (result == Result.MISSING) {
                continue;
            }
            String schematic = answer.getStringOr("schematic", "");
            if (!answer.contains("total")) {
                // An Arborea from before block-by-block growth: it grew the whole tree at once.
                return new Progress(result, schematic.isEmpty() ? null : schematic, 1, 1);
            }
            return new Progress(result, schematic.isEmpty() ? null : schematic, answer.getIntOr("applied", from), answer.getIntOr("total", 0));
        }
        return new Progress(Result.MISSING, null, from, 0);
    }

    private static CompoundTag growRequest(BlockPos base, String species, int stage, Rotation rotation, @Nullable String previous, long seed) {
        CompoundTag request = new CompoundTag();
        request.putString("op", "grow");
        request.putString("species", species);
        request.putInt("stage", stage);
        request.putInt("x", base.getX());
        request.putInt("y", base.getY());
        request.putInt("z", base.getZ());
        request.putString("rotation", rotation.getSerializedName());
        request.putLong("seed", seed);
        if (previous != null && !previous.isEmpty()) {
            request.putString("previous", previous);
        }
        return request;
    }

    private static Result result(CompoundTag answer) {
        try {
            return Result.valueOf(answer.getStringOr("result", "missing").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Result.MISSING;
        }
    }

    private static @Nullable CompoundTag ask(BiFunction<ServerLevel, CompoundTag, CompoundTag> provider, ServerLevel level, CompoundTag request) {
        try {
            return provider.apply(level, request.copy());
        } catch (RuntimeException e) {
            LOGGER.error("Tree growth provider {} failed on {}", provider.getClass().getName(), request, e);
            return null;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<BiFunction<ServerLevel, CompoundTag, CompoundTag>> providers() {
        List<BiFunction<ServerLevel, CompoundTag, CompoundTag>> found = providers;
        if (found == null) {
            List raw = FabricLoader.getInstance().getEntrypoints(ENTRYPOINT, BiFunction.class);
            found = List.copyOf(raw);
            providers = found;
            LOGGER.info("Tree growth providers: {}", found.isEmpty() ? "none, saplings plant as ordinary ones" : found.size());
        }
        return found;
    }
}
