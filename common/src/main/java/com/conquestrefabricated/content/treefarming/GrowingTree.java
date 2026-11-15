package com.conquestrefabricated.content.treefarming;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.Rotation;

/**
 * One planted sapling on its way to being a tree, remembered by {@link GrowingTrees} until its last stage.
 *
 * @param pos       the block the sapling was planted in, as {@link net.minecraft.core.BlockPos#asLong}; the trunk's
 *                  base stands there once it is a tree
 * @param sapling   the sapling block's id, to tell it is still there before the first tree
 * @param stage     0 while a sapling, then the tree stage standing
 * @param schematic the tree standing, empty while a sapling
 * @param rotation  which way the tree is turned - the same at every stage
 * @param due       game time of the next stage
 * @param seed      picks each stage's tree
 */
public record GrowingTree(long pos, String species, String sapling, int stage, String schematic, Rotation rotation,
                          long due, long seed) {

    public static final Codec<GrowingTree> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("pos").forGetter(GrowingTree::pos),
            Codec.STRING.fieldOf("species").forGetter(GrowingTree::species),
            Codec.STRING.fieldOf("sapling").forGetter(GrowingTree::sapling),
            Codec.INT.fieldOf("stage").forGetter(GrowingTree::stage),
            Codec.STRING.optionalFieldOf("schematic", "").forGetter(GrowingTree::schematic),
            Rotation.CODEC.fieldOf("rotation").forGetter(GrowingTree::rotation),
            Codec.LONG.fieldOf("due").forGetter(GrowingTree::due),
            Codec.LONG.fieldOf("seed").forGetter(GrowingTree::seed)
    ).apply(i, GrowingTree::new));

    public GrowingTree grown(int stage, String schematic, long due) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, due, seed);
    }

    public GrowingTree dueAt(long due) {
        return new GrowingTree(pos, species, sapling, stage, schematic, rotation, due, seed);
    }
}
