package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.content.blocks.block.trees.LeavesFruit;
import com.conquestrefabricated.content.blocks.block.trees.LeavesGroundFruit;
import dev.architectury.event.events.common.LootEvent;
import net.minecraft.advancements.criterion.ItemPredicate;
import net.minecraft.advancements.criterion.StatePropertiesPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What foliage gives besides itself and the odd stick. Leaves never drop saplings - a tree is grown from its seed
 * (see {@link PottingRecipe}) - so:
 *
 * <ul>
 *   <li><b>Seeds.</b> Broken (or decayed) without shears, a block given to {@link #seed} has a chance of dropping
 *   that seed. The module that owns the seed items says which foliage drops which.</li>
 *   <li><b>Fruit.</b> Only leaves with growth stages bear fruit ({@link LeavesFruit}, {@link LeavesGroundFruit}):
 *   picked when ripe, as before, and now also dropped when a ripe one is broken - a felled orchard keeps its crop.</li>
 * </ul>
 *
 * <p>Both are added as extra pools when a block's loot table loads, on top of whatever the table is - generated,
 * vanilla's or a datapack's - without rewriting it.</p>
 */
public final class LeafDrops {

    private record Seed(ItemLike seed, float chance) {
    }

    private static final Map<Identifier, List<Seed>> SEEDS = new HashMap<>();
    private static boolean registered;

    private LeafDrops() {
    }

    /** {@code block} (an id like {@code minecraft:oak_leaves}) has a {@code chance} of dropping {@code seed}. */
    public static synchronized void seed(String block, ItemLike seed, float chance) {
        SEEDS.computeIfAbsent(Identifier.parse(block), key -> new ArrayList<>()).add(new Seed(seed, chance));
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        LootEvent.MODIFY_LOOT_TABLE.register((key, context, builtin) -> {
            Identifier table = key.identifier();
            if (!table.getPath().startsWith("blocks/")) {
                return;
            }
            Identifier blockId = table.withPath(table.getPath().substring("blocks/".length()));
            for (Seed seed : SEEDS.getOrDefault(blockId, List.of())) {
                context.addPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(InvertedLootItemCondition.invert(MatchTool.toolMatches(ItemPredicate.Builder.item().of(BuiltInRegistries.ITEM, Items.SHEARS))))
                        .when(ExplosionCondition.survivesExplosion())
                        .add(LootItem.lootTableItem(seed.seed()).when(LootItemRandomChanceCondition.randomChance(seed.chance()))));
            }
            Block block = BuiltInRegistries.BLOCK.getValue(blockId);
            ItemLike fruit = fruitOf(block);
            if (fruit != null && block instanceof CropBlock crop) {
                context.addPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(CropBlock.AGE, crop.getMaxAge())))
                        .when(ExplosionCondition.survivesExplosion())
                        .add(LootItem.lootTableItem(fruit)));
            }
        });
    }

    private static @Nullable ItemLike fruitOf(Block block) {
        if (block instanceof LeavesFruit leaves) {
            return leaves.fruit();
        }
        if (block instanceof LeavesGroundFruit leaves) {
            return leaves.fruit();
        }
        return null;
    }
}
