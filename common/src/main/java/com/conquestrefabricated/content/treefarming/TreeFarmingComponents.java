package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.core.Namespaces;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.Identifier;

/** The data component tree farming adds; registered by the loader module (see the fabric {@code TreeFarmingInit}). */
public final class TreeFarmingComponents {

    public static final Identifier SEEDLING_ID = Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "seedling");

    /** A potted seedling's species, pot, soil, water and growth. */
    public static final DataComponentType<Seedling> SEEDLING = DataComponentType.<Seedling>builder()
            .persistent(Seedling.CODEC)
            .networkSynchronized(Seedling.STREAM_CODEC)
            .build();

    private TreeFarmingComponents() {
    }
}
