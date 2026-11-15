package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.core.Namespaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The planted saplings of one dimension that are still growing, by position, and the clock that grows them.
 *
 * <p>Kept by position rather than in a block entity: once the first tree is pasted the base is one of the
 * schematic's own logs, which has nowhere to keep anything. Whether the tree is still there is asked of the world
 * at each stage instead - the sapling block before the first tree, and Conquest of Arborea's check that most of
 * the last tree's wood still stands after it - so a felled tree, a broken sapling or a replaced block is simply
 * forgotten. Time is the game clock, so a tree in an unloaded chunk catches up the next time it is loaded, straight
 * to the stage it would have reached.</p>
 */
public class GrowingTrees extends SavedData {

    public static final SavedDataType<GrowingTrees> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "growing_trees"),
            GrowingTrees::new,
            GrowingTree.CODEC.listOf().xmap(GrowingTrees::new, GrowingTrees::entries),
            null);

    /** Ticks between looks at the trees. */
    private static final int INTERVAL = 100;
    /** How long to wait after a tree had no room, or its ground wasn't loaded. */
    private static final long BLOCKED_RETRY = TreeFarming.DAY, UNLOADED_RETRY = 400L;

    private final Map<Long, GrowingTree> trees = new HashMap<>();

    public GrowingTrees() {
    }

    private GrowingTrees(List<GrowingTree> entries) {
        for (GrowingTree tree : entries) {
            trees.put(tree.pos(), tree);
        }
    }

    private List<GrowingTree> entries() {
        return new ArrayList<>(trees.values());
    }

    public static GrowingTrees of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Starts the clock on a sapling just planted at {@code pos}. */
    public void plant(ServerLevel level, BlockPos pos, String species, Block sapling) {
        long seed = level.getRandom().nextLong();
        Rotation rotation = Rotation.values()[level.getRandom().nextInt(4)];
        long due = level.getGameTime() + duration(0, seed);
        trees.put(pos.asLong(), new GrowingTree(pos.asLong(), species, BuiltInRegistries.BLOCK.getKey(sapling).toString(),
                0, "", rotation, due, seed));
        setDirty();
    }

    public int size() {
        return trees.size();
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % INTERVAL != 0) {
            return;
        }
        GrowingTrees store = level.getDataStorage().get(TYPE);
        if (store != null && !store.trees.isEmpty()) {
            store.grow(level);
        }
    }

    /** Every loaded tree whose time has come moves on a stage. */
    private void grow(ServerLevel level) {
        long now = level.getGameTime();
        TreeGrowth growth = TreeGrowth.get();
        for (GrowingTree tree : List.copyOf(trees.values())) {
            if (tree.due() > now) {
                continue;
            }
            BlockPos pos = BlockPos.of(tree.pos());
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null || !level.shouldTickBlocksAt(pos)) {
                continue;
            }
            if (tree.stage() == 0 && !BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(tree.sapling())) {
                forget(tree);
                continue;
            }
            int stages = growth.stages(level, tree.species());
            if (tree.stage() >= stages) {
                forget(tree);
                continue;
            }
            // Every stage whose time has passed (a tree left unloaded catches up), grown as one paste.
            int target = tree.stage() + 1;
            long next = tree.due() + duration(target, tree.seed());
            while (target < stages && next <= now) {
                target++;
                next += duration(target, tree.seed());
            }
            String previous = tree.stage() == 0 ? null : tree.schematic();
            TreeGrowth.Outcome outcome = growth.grow(level, pos, tree.species(), target, tree.rotation(), previous, tree.seed());
            if (outcome.result() == TreeGrowth.Result.BLOCKED && target > tree.stage() + 1) {
                // No room for the stage it is due; the next one up may still fit.
                target = tree.stage() + 1;
                next = now + duration(target, tree.seed());
                outcome = growth.grow(level, pos, tree.species(), target, tree.rotation(), previous, tree.seed());
            }
            switch (outcome.result()) {
                case GROWN -> {
                    if (target >= stages) {
                        forget(tree);
                    } else {
                        update(tree.grown(target, outcome.schematic() == null ? "" : outcome.schematic(), Math.max(next, now + 1)));
                    }
                }
                case BLOCKED -> update(tree.dueAt(now + BLOCKED_RETRY));
                case UNLOADED -> update(tree.dueAt(now + UNLOADED_RETRY));
                case GONE, MISSING -> forget(tree);
            }
        }
    }

    /** Ticks from reaching {@code stage} to the next, a little longer or shorter tree by tree so a row doesn't grow as one. */
    static long duration(int stage, long seed) {
        double days = stage == 0 ? TreeFarming.saplingDays() : TreeFarming.treeStageDays();
        long h = (seed + stage) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        double jitter = 0.8 + 0.45 * ((h >>> 11) * 0x1.0p-53);
        return Math.max(1L, Math.round(days * jitter * TreeFarming.DAY));
    }

    private void update(GrowingTree tree) {
        trees.put(tree.pos(), tree);
        setDirty();
    }

    private void forget(GrowingTree tree) {
        trees.remove(tree.pos());
        setDirty();
    }
}
