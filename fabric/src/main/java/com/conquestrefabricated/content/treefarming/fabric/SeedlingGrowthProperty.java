package com.conquestrefabricated.content.treefarming.fabric;

import com.conquestrefabricated.content.treefarming.Seedling;
import com.conquestrefabricated.content.treefarming.TreeFarming;
import com.conquestrefabricated.content.treefarming.TreeFarmingComponents;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * {@code conquest:seedling_growth}, for item models: how far a potted seedling has grown, 0 to 1, by the client's
 * clock - so its model grows with it in a chest or the hand without the server touching the stack.
 */
public record SeedlingGrowthProperty() implements RangeSelectItemModelProperty {

    public static final MapCodec<SeedlingGrowthProperty> MAP_CODEC = MapCodec.unit(new SeedlingGrowthProperty());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        Seedling seedling = stack.get(TreeFarmingComponents.SEEDLING);
        if (seedling == null) {
            return 0.0F;
        }
        return seedling.at(level != null ? level.getGameTime() : TreeFarming.now(null)).growth();
    }

    @Override
    public MapCodec<SeedlingGrowthProperty> type() {
        return MAP_CODEC;
    }
}
