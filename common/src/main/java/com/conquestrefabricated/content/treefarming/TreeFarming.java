package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.client.gui.config.ConquestConfig;
import com.conquestrefabricated.core.Namespaces;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

/**
 * Growing trees from seed. A seed or fruit is potted with soil ({@link PottingRecipe}) into a potted seedling
 * ({@link PottedSeedlingItem}, which carries a {@link Seedling}); kept watered, it grows into a sapling, which is
 * planted and then grows through the stages of one of Conquest of Arborea's trees ({@link GrowingTrees}, by way of
 * {@link TreeGrowth}).
 *
 * <p>Core never names a seed, pot or soil: the potting recipes (data) say which seed makes which species and
 * sapling, and the pots and soils are found through the tags below, so the items belong to whichever module adds
 * them.</p>
 */
public final class TreeFarming {

    /** Anything a seedling can be potted in. */
    public static final TagKey<Item> POTS = itemTag("seedling_pots");
    /** Pots that hold twice the water of a small one. */
    public static final TagKey<Item> LARGE_POTS = itemTag("seedling_pots/large");
    /** Anything a seedling can be potted into. */
    public static final TagKey<Item> SOILS = itemTag("seedling_soils");
    /** Soils a seedling grows quicker in, and which hold their water longer. */
    public static final TagKey<Item> RICH_SOILS = itemTag("seedling_soils/rich");
    /** Soils a seedling grows slower in, and which dry out sooner. */
    public static final TagKey<Item> POOR_SOILS = itemTag("seedling_soils/poor");
    /** Ground a sapling can be planted in, beyond vanilla's {@code supports_vegetation} and {@code dirt}. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "tree_ground"));

    /** Growth speed in rich and poor soil, against 1 for any other. */
    public static final float RICH_GROWTH = 1.25F, POOR_GROWTH = 0.7F;
    /** How long a pot's water lasts in rich and poor soil, against 1 for any other. */
    public static final float RICH_WATER = 1.25F, POOR_WATER = 0.75F;

    public static final long DAY = 24000L;

    /** The client's clock, for tooltips and the item model: set by the client entrypoint. */
    private static volatile @Nullable LongSupplier clientTime;

    private TreeFarming() {
    }

    /** Game days a seedling takes to grow into a sapling, in ordinary soil. */
    public static double seedlingDays() {
        return Math.max(0.01, ConquestConfig.INSTANCE.seedlingDays.get());
    }

    /** Game days a small pot of ordinary soil stays watered. */
    public static double waterDays() {
        return Math.max(0.01, ConquestConfig.INSTANCE.seedlingWaterDays.get());
    }

    /** Game days from planting a sapling to its first tree. */
    public static double saplingDays() {
        return Math.max(0.0, ConquestConfig.INSTANCE.saplingDays.get());
    }

    /** Game days from each tree stage to the next. */
    public static double treeStageDays() {
        return Math.max(0.0, ConquestConfig.INSTANCE.treeStageDays.get());
    }

    public static boolean isGround(BlockState state) {
        return state.is(BlockTags.SUPPORTS_VEGETATION) || state.is(BlockTags.DIRT) || state.is(GROUND);
    }

    public static float soilGrowth(ItemStack soil) {
        return soil.is(RICH_SOILS) ? RICH_GROWTH : soil.is(POOR_SOILS) ? POOR_GROWTH : 1.0F;
    }

    public static float soilWater(ItemStack soil) {
        return soil.is(RICH_SOILS) ? RICH_WATER : soil.is(POOR_SOILS) ? POOR_WATER : 1.0F;
    }

    public static float potWater(ItemStack pot) {
        return pot.is(LARGE_POTS) ? 2.0F : 1.0F;
    }

    public static void useClientTime(LongSupplier time) {
        clientTime = time;
    }

    /** The game time here, or the client's if there is no level to ask; -1 if neither knows. */
    public static long now(@Nullable Level level) {
        if (level != null) {
            return level.getGameTime();
        }
        LongSupplier time = clientTime;
        return time == null ? -1L : time.getAsLong();
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, path));
    }
}
