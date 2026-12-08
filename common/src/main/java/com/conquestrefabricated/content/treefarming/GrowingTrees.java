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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The planted saplings of one dimension that are still growing, by position, and the clock that grows them.
 *
 * <p>Kept by position rather than in a block entity: once the first tree is pasted the base is one of the
 * schematic's own logs, which has nowhere to keep anything. Whether the tree is still there is asked of the world as it
 * grows - the sapling block before the first step, and Conquest of Arborea's check that the wood it expects still
 * stands after that - so a felled tree, a broken sapling or a replaced block is simply forgotten.</p>
 *
 * <p>Time is the level's {@link GrowthClock}: game time, or with a seasons mod each place's own growing time, which
 * stands still in the cold and runs at game speed in summer warmth. A tree records which clock its times are on; one
 * saved on another (the seasons mod added, removed or reconfigured) is moved onto this one with its progress kept.</p>
 *
 * <p>A tree grows into each stage block by block over the whole stage ({@link TreeGrowth#step}): a step is due each
 * time another share of the stage has passed, so a stage of a few hundred blocks over two in-game weeks puts a block in
 * every half minute or so, and the next stage starts as the last ends. A tree in an unloaded chunk catches up the next
 * time it is loaded - the rest of its stage at once, or, if whole stages have passed, straight to the stage it would have
 * reached; nothing is read for it (not even its clock) while it is unloaded.</p>
 */
public class GrowingTrees extends SavedData {

    public static final SavedDataType<GrowingTrees> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "growing_trees"),
            GrowingTrees::new,
            GrowingTree.CODEC.listOf().xmap(GrowingTrees::new, GrowingTrees::entries),
            null);

    /** How long to wait after a tree had no room, or its ground wasn't loaded. */
    private static final long BLOCKED_RETRY = TreeFarming.DAY, UNLOADED_RETRY = 100L;
    /**
     * Game ticks between looks at whether a tree is still there when nothing is due: on a seasonal clock a tree can wait
     * all winter (or for ever, where it never warms up), and a tree felled meanwhile should be forgotten - and the leaves
     * on its growing shoots cleared - then, not at its next warm step.
     */
    private static final long STANDING_EVERY = 200L;

    /** Stages per species, as Arborea says: asked once, as a tree is stepped every few ticks. */
    private static final Map<String, Integer> STAGES = new ConcurrentHashMap<>();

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

    /** Starts the clock on a sapling just planted at {@code pos}: a random tree, turned any way, at the config's pace. */
    public void plant(ServerLevel level, BlockPos pos, String species, Block sapling) {
        plant(level, pos, species, sapling, level.getRandom().nextLong(), Rotation.values()[level.getRandom().nextInt(4)], 0L, 0L);
    }

    /**
     * Starts the clock on a sapling at {@code pos}, as given: {@code pace} ticks a stage (0 for the config's), the
     * first step after {@code delay} ticks.
     */
    public void plant(ServerLevel level, BlockPos pos, String species, Block sapling, long seed, Rotation rotation, long pace, long delay) {
        GrowthClock.Clock clock = GrowthClock.get().of(level);
        long start = now(clock, level, pos) + Math.max(0L, delay);
        trees.put(pos.asLong(), new GrowingTree(pos.asLong(), species, BuiltInRegistries.BLOCK.getKey(sapling).toString(),
                0, "", rotation, start, seed, start, duration(0, seed, pace), 0, 0, pace, clockId(clock)));
        setDirty();
    }

    /** The time at {@code pos} on its level's growth clock: game time, or the seasons' growing time there. */
    public static long now(ServerLevel level, BlockPos pos) {
        return now(GrowthClock.get().of(level), level, pos);
    }

    /** How fast that clock runs at {@code pos} at the moment, 0 to 1 (always 1 on game time). */
    public static double rate(ServerLevel level, BlockPos pos) {
        GrowthClock.Clock clock = GrowthClock.get().of(level);
        return clock == null ? 1.0 : clock.rate().applyAsDouble(pos);
    }

    /** The id of the clock trees in {@code level} grow on now. */
    public static String clockId(ServerLevel level) {
        return clockId(GrowthClock.get().of(level));
    }

    private static long now(@Nullable GrowthClock.Clock clock, ServerLevel level, BlockPos pos) {
        return clock == null ? level.getGameTime() : clock.now().applyAsLong(pos);
    }

    private static String clockId(@Nullable GrowthClock.Clock clock) {
        return clock == null ? GrowthClock.GAME : clock.id();
    }

    public @Nullable GrowingTree at(BlockPos pos) {
        return trees.get(pos.asLong());
    }

    public int size() {
        return trees.size();
    }

    public static void tick(ServerLevel level) {
        GrowingTrees store = level.getDataStorage().get(TYPE);
        if (store != null && !store.trees.isEmpty()) {
            store.grow(level);
        }
    }

    /** Every loaded tree with something due takes it. */
    private void grow(ServerLevel level) {
        GrowthClock.Clock clock = GrowthClock.get().of(level);
        String clockId = clockId(clock);
        List<GrowingTree> due = null;
        List<GrowingTree> moved = null;
        List<GrowingTree> idle = null;
        for (GrowingTree tree : trees.values()) {
            BlockPos pos = BlockPos.of(tree.pos());
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                continue; // caught up when it is loaded again
            }
            long now = now(clock, level, pos);
            GrowingTree was = tree;
            if (tree.legacy()) {
                // Saved before block-by-block growth: its next stage begins over a whole stage - at its old due time
                // on the clock it was saved on, else now.
                long start = tree.clock().equals(clockId) ? Math.max(now, tree.due()) : now;
                tree = tree.begunAt(start, duration(tree.stage(), tree.seed(), tree.pace()), clockId);
            } else if (!tree.clock().equals(clockId)) {
                tree = tree.onClock(clockId, now, tree.clock().equals(GrowthClock.GAME) ? level.getGameTime() : -1L);
            }
            if (tree != was) {
                (moved == null ? moved = new ArrayList<>() : moved).add(tree);
            }
            if (tree.due() <= now) {
                (due == null ? due = new ArrayList<>() : due).add(tree);
            } else if (Math.floorMod(level.getGameTime() + tree.pos(), STANDING_EVERY) == 0) {
                (idle == null ? idle = new ArrayList<>() : idle).add(tree);
            }
        }
        if (moved != null) {
            moved.forEach(this::update);
        }
        if (idle != null) {
            idle.forEach(tree -> checkStanding(level, tree));
        }
        if (due == null) {
            return;
        }
        TreeGrowth growth = TreeGrowth.get();
        for (GrowingTree tree : due) {
            BlockPos pos = BlockPos.of(tree.pos());
            long now = now(clock, level, pos);
            if (!level.shouldTickBlocksAt(pos)) {
                update(tree.dueAt(now + UNLOADED_RETRY));
                continue;
            }
            // Until a block of the first tree is in, the sapling is the tree (Arborea clears it only as the first block
            // goes in). Not "until begun": a stage begins with no block applied, and in the cold it can wait like that
            // all winter - a sapling broken meanwhile must not grow into a tree from nothing in spring.
            if (tree.stage() == 0 && tree.applied() == 0
                    && !BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(tree.sapling())) {
                forget(tree);
                continue;
            }
            int stages = STAGES.computeIfAbsent(tree.species(), species -> growth.stages(level, species));
            if (tree.stage() >= stages) {
                forget(tree);
                continue;
            }
            if (!tree.begun() && now >= tree.start() + tree.span()) {
                catchUp(level, pos, tree, stages, now, growth);
            } else {
                step(level, pos, tree, stages, now, growth);
            }
        }
    }

    /**
     * A tree with nothing due, looked at: a broken sapling or a felled tree is forgotten. Arborea is asked for the
     * steps it already has (none new), which checks its wood still stands and, if not, clears its growing shoots' leaves.
     */
    private void checkStanding(ServerLevel level, GrowingTree tree) {
        BlockPos pos = BlockPos.of(tree.pos());
        if (!level.shouldTickBlocksAt(pos)) {
            return;
        }
        if (tree.stage() == 0 && tree.applied() == 0) {
            if (!BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(tree.sapling())) {
                forget(tree);
            }
            return;
        }
        if (!tree.begun() || tree.applied() == 0) {
            return; // a stage not under way: its start checks the last one still stands
        }
        String previous = tree.stage() == 0 ? null : tree.schematic();
        // Just under its applied steps, so the steps asked for round to exactly those done.
        double progress = (tree.applied() - 0.5) / tree.total();
        TreeGrowth.Progress p = TreeGrowth.get().step(level, pos, tree.species(), tree.stage() + 1, tree.rotation(), previous, tree.seed(),
                tree.applied(), progress);
        if (p.result() == TreeGrowth.Result.GONE) {
            forget(tree);
        }
    }

    /** The next steps of the stage growing, as far as its share of time says. */
    private void step(ServerLevel level, BlockPos pos, GrowingTree tree, int stages, long now, TreeGrowth growth) {
        double progress = tree.span() <= 0 ? 1.0 : Math.min(1.0, Math.max(0.0, (now - tree.start()) / (double) tree.span()));
        String previous = tree.stage() == 0 ? null : tree.schematic();
        TreeGrowth.Progress p = growth.step(level, pos, tree.species(), tree.stage() + 1, tree.rotation(), previous, tree.seed(),
                tree.applied(), progress);
        switch (p.result()) {
            case GROWING -> {
                long next = tree.start() + (long) Math.ceil(tree.span() * (p.applied() + 1) / (double) Math.max(1, p.total()));
                update(tree.stepped(p.applied(), p.total(), Math.max(next, now + 1)));
            }
            case GROWN -> reached(tree, tree.stage() + 1, p.schematic(), tree.start() + tree.span(), stages, now);
            case BLOCKED -> update(tree.stepped(p.applied(), tree.begun() ? p.total() : 0, now).held(BLOCKED_RETRY, now + BLOCKED_RETRY));
            case UNLOADED -> update(tree.dueAt(now + UNLOADED_RETRY));
            case GONE, MISSING -> forget(tree);
        }
    }

    /**
     * A tree whose whole next stage passed before its first step (its chunk was unloaded): every stage whose time has
     * passed, grown as one paste - then on block by block from wherever its clock has got to.
     */
    private void catchUp(ServerLevel level, BlockPos pos, GrowingTree tree, int stages, long now, TreeGrowth growth) {
        int target = tree.stage() + 1;
        long end = tree.start() + tree.span();
        while (target < stages && end + duration(target, tree.seed(), tree.pace()) <= now) {
            end += duration(target, tree.seed(), tree.pace());
            target++;
        }
        String previous = tree.stage() == 0 ? null : tree.schematic();
        TreeGrowth.Outcome outcome = growth.grow(level, pos, tree.species(), target, tree.rotation(), previous, tree.seed());
        if (outcome.result() == TreeGrowth.Result.BLOCKED && target > tree.stage() + 1) {
            // No room for the stage it is due; the next one up may still fit.
            target = tree.stage() + 1;
            end = now;
            outcome = growth.grow(level, pos, tree.species(), target, tree.rotation(), previous, tree.seed());
        }
        switch (outcome.result()) {
            case GROWN, GROWING -> reached(tree, target, outcome.schematic(), end, stages, now);
            case BLOCKED -> update(tree.held(BLOCKED_RETRY, now + BLOCKED_RETRY));
            case UNLOADED -> update(tree.dueAt(now + UNLOADED_RETRY));
            case GONE, MISSING -> forget(tree);
        }
    }

    private void reached(GrowingTree tree, int stage, @Nullable String schematic, long start, int stages, long now) {
        if (stage >= stages) {
            forget(tree);
            return;
        }
        GrowingTree next = tree.reached(stage, schematic == null ? "" : schematic, start, duration(stage, tree.seed(), tree.pace()));
        update(next.dueAt(Math.max(next.start(), now + 1)));
    }

    /**
     * Ticks from reaching {@code stage} to the next: the tree's own pace if it has one, else the config's, a little
     * longer or shorter tree by tree so a row doesn't grow as one.
     */
    static long duration(int stage, long seed, long pace) {
        if (pace > 0) {
            return pace;
        }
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
