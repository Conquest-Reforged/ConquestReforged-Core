package com.conquestrefabricated.client.gui.palette;

import com.conquestrefabricated.core.item.family.Family;
import com.conquestrefabricated.core.item.family.FamilyRegistry;
import com.conquestrefabricated.core.item.family.subgroup.PaletteSubgroup;
import com.conquestrefabricated.core.item.family.subgroup.PaletteSubgroups;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class Palette {

    public static Container createPalette(ItemStack first, List<ItemStack> family) {
        List<ItemStack> result = new ArrayList<>(family.size());
        result.add(copyOne(first));
        for (ItemStack stack : family) {
            if (ItemStack.isSameItem(stack, first)) {
                if (ItemStack.matches(first, stack)) {
                    continue;
                }
            }
            result.add(copyOne(stack));
        }
        return new SimpleContainer(result.toArray(new ItemStack[0]));
    }

    public static Optional<Container> getPalette(ItemStack stack) {
        return getPalette(stack, stack.getItem());
    }

    private static Optional<Container> getPalette(ItemStack stack, Item item) {
        if (item instanceof BlockItem) {
            return getPalette(stack, ((BlockItem) item).getBlock());
        }
        return Optional.empty();
    }

    private static Optional<Container> getPalette(ItemStack stack, Block block) {
        if (block == Blocks.AIR) {
            return Optional.empty();
        }

        Family<Block> family = FamilyRegistry.BLOCKS.getFamily(block);
        if (family.isAbsent()) {
            return Optional.empty();
            //Below for Debug
            //return Optional.of(createPalette(stack, createDebugPalette(5, 50)));
        }

        NonNullList<ItemStack> items = NonNullList.create();
        family.addAllItems(family.getGroup(), items);

        return Optional.of(createPalette(stack, block, items));
    }

    /**
     * Splits the family into its main wheel and its subgroups (see PaletteSubgroups). A family with no
     * subgroup gets exactly the plain palette as before. When the held block is in a subgroup, that
     * subgroup's palette is returned (its back slot leads to the main wheel).
     */
    private static Container createPalette(ItemStack first, Block held, List<ItemStack> family) {
        // group members by subgroup, keeping family order; remember where each subgroup first appears
        Map<PaletteSubgroup, List<ItemStack>> grouped = new LinkedHashMap<>();
        List<Object> order = new ArrayList<>(family.size());
        for (ItemStack stack : family) {
            Optional<PaletteSubgroup> subgroup = stack.getItem() instanceof BlockItem blockItem
                    ? PaletteSubgroups.find(blockItem.getBlock())
                    : Optional.empty();
            if (subgroup.isPresent()) {
                List<ItemStack> members = grouped.get(subgroup.get());
                if (members == null) {
                    grouped.put(subgroup.get(), members = new ArrayList<>());
                    order.add(subgroup.get());
                }
                members.add(stack);
            } else {
                order.add(stack);
            }
        }

        // a subgroup needs two members and must leave something in the main wheel
        grouped.values().removeIf(members -> members.size() < 2 || members.size() >= family.size());
        if (grouped.isEmpty()) {
            return createPalette(first, family);
        }

        List<ItemStack> main = new ArrayList<>();
        main.add(copyOne(first));
        Map<Integer, PaletteSubgroup> icons = new LinkedHashMap<>();
        for (Object entry : order) {
            if (entry instanceof PaletteSubgroup subgroup) {
                List<ItemStack> members = grouped.get(subgroup);
                if (members != null) {
                    icons.put(main.size(), subgroup);
                    main.add(copyOne(members.get(0)));
                } else {
                    // too small: its members stay inline
                    for (ItemStack stack : family) {
                        if (stack.getItem() instanceof BlockItem blockItem
                                && PaletteSubgroups.find(blockItem.getBlock()).orElse(null) == subgroup) {
                            addUnlessHeld(main, first, stack);
                        }
                    }
                }
            } else {
                addUnlessHeld(main, first, (ItemStack) entry);
            }
        }

        PaletteInventory root = new PaletteInventory(Component.empty(), family.size(), main.toArray(new ItemStack[0]));
        PaletteInventory open = root;
        for (Map.Entry<Integer, PaletteSubgroup> icon : icons.entrySet()) {
            List<ItemStack> members = grouped.get(icon.getValue());
            List<ItemStack> sub = new ArrayList<>(members.size() + 2);
            sub.add(copyOne(first));
            sub.add(ItemStack.EMPTY); // back slot (PaletteInventory.BACK_SLOT)
            boolean holdsMember = false;
            for (ItemStack stack : members) {
                holdsMember |= stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == held;
                addUnlessHeld(sub, first, stack);
            }
            PaletteInventory child = new PaletteInventory(icon.getValue().getTitle(), members.size(), sub.toArray(new ItemStack[0]));
            root.addChild(icon.getKey(), child);
            if (holdsMember) {
                open = child;
            }
        }
        return open;
    }

    private static void addUnlessHeld(List<ItemStack> list, ItemStack first, ItemStack stack) {
        if (ItemStack.isSameItem(stack, first) && ItemStack.matches(first, stack)) {
            return;
        }
        list.add(copyOne(stack));
    }

    private static List<ItemStack> createDebugPalette(int min, int max) {
        Random random = new Random(System.currentTimeMillis());
        int size = min + random.nextInt((max - min));

        NonNullList<ItemStack> items = NonNullList.create();
        List<Block> blocks = new ArrayList<>(BuiltInRegistries.BLOCK.stream().toList());
        while (items.size() < size) {
            int index = random.nextInt(blocks.size());
            ItemStack itemStack = new ItemStack(blocks.get(index));
            if (itemStack.isEmpty()) {
                continue;
            }
            items.add(itemStack);
        }

        return items;
    }

    private static ItemStack copyOne(ItemStack stack) {
        stack = stack.copy();
        stack.setCount(1);
        return stack;
    }
}
