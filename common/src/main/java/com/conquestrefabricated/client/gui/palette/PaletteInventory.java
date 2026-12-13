package com.conquestrefabricated.client.gui.palette;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Palette contents with subgroups: some slots open a nested palette (their stack is only the icon) and a
 * nested palette has a back slot that returns to its parent. Slot 0 is always the centre (the held item).
 */
public class PaletteInventory extends SimpleContainer {

    /** Slot index of the back slot in a subgroup's palette (first radial slot, top of the wheel). */
    public static final int BACK_SLOT = 1;

    private final Map<Integer, PaletteInventory> children = new HashMap<>();
    private final Component title;
    private final int memberCount;
    @Nullable
    private PaletteInventory parent;

    PaletteInventory(Component title, int memberCount, ItemStack... stacks) {
        super(stacks);
        this.title = title;
        this.memberCount = memberCount;
    }

    void addChild(int slot, PaletteInventory child) {
        children.put(slot, child);
        child.parent = this;
    }

    /** The subgroup opened by this slot, if it is a subgroup icon. */
    public Optional<PaletteInventory> getChild(int slot) {
        return Optional.ofNullable(children.get(slot));
    }

    public Optional<PaletteInventory> getParent() {
        return Optional.ofNullable(parent);
    }

    public boolean isBackSlot(int slot) {
        return parent != null && slot == BACK_SLOT;
    }

    /** True for slots that navigate (subgroup icons and the back slot) rather than hold a pickable item. */
    public boolean isNavigation(int slot) {
        return isBackSlot(slot) || children.containsKey(slot);
    }

    /** The subgroup's title (empty for the family's main palette). */
    public Component getTitle() {
        return title;
    }

    /** How many blocks this subgroup holds (including the held item when it is one of them). */
    public int getMemberCount() {
        return memberCount;
    }
}
