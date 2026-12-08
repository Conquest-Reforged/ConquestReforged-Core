package com.conquestrefabricated.content.treefarming.fabric;

import com.conquestrefabricated.content.treefarming.GrowingTrees;
import com.conquestrefabricated.content.treefarming.GrowthClock;
import com.conquestrefabricated.content.treefarming.LeafDrops;
import com.conquestrefabricated.content.treefarming.PottingRecipe;
import com.conquestrefabricated.content.treefarming.TreeCommand;
import com.conquestrefabricated.content.treefarming.TreeFarming;
import com.conquestrefabricated.content.treefarming.TreeFarmingComponents;
import com.conquestrefabricated.content.treefarming.TreeGrowth;
import com.conquestrefabricated.core.Namespaces;
import dev.architectury.event.events.common.TickEvent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Fabric-side registration for tree farming: the seedling component, the potting recipe, the growing clock and Arborea. */
public final class TreeFarmingInit {

    private TreeFarmingInit() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, TreeFarmingComponents.SEEDLING_ID, TreeFarmingComponents.SEEDLING);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, PottingRecipe.ID, PottingRecipe.SERIALIZER);
        TickEvent.SERVER_LEVEL_POST.register(GrowingTrees::tick);
        TreeGrowth.use(new ArboreaTreeGrowth());
        SeasonalGrowthClock clock = new SeasonalGrowthClock();
        GrowthClock.use(clock);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clock.clear());
        LeafDrops.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> TreeCommand.register(dispatcher));
    }

    public static void registerClient() {
        TreeFarming.useClientTime(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.level == null ? -1L : minecraft.level.getGameTime();
        });
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "seedling_growth"),
                SeedlingGrowthProperty.MAP_CODEC);
    }
}
