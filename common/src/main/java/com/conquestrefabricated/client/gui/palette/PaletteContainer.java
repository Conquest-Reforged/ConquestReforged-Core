package com.conquestrefabricated.client.gui.palette;

import com.conquestrefabricated.client.gui.AbstractContainer;
import com.conquestrefabricated.client.gui.Hotbar;
import com.conquestrefabricated.client.gui.palette.component.PaletteSettings;
import com.conquestrefabricated.client.gui.palette.component.PaletteSlot;
import com.conquestrefabricated.client.gui.palette.component.Style;
import com.conquestrefabricated.client.gui.palette.shape.Bounds;
import com.conquestrefabricated.client.gui.palette.shape.FloatMath;
import com.conquestrefabricated.client.gui.palette.shape.Point;
import com.conquestrefabricated.client.gui.palette.shape.Polygon;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class PaletteContainer extends AbstractContainer {

    public static final MenuType<PaletteContainer> TYPE = new MenuType<>(PaletteContainer::new, FeatureFlagSet.of());
    private static final Identifier BACKGROUND = Identifier.parse("conquest:textures/gui/picker/slot.png");

    public static final int RADIUS = 65;
    private static final int EDGES = 6;
    private static final int PADDING = 40;
    private static final int ANGLE_OFFSET = -90;

    private int radialCount;
    private final Style centerStyle;
    private Style radialStyle;
    private final Style draggedStyle;
    private Container paletteInventory;

    private final Hotbar hotbar;

    private PaletteContainer(int id, Container inventory) {
        super(TYPE, id);
        this.radialCount = 0;
        this.hotbar = new Hotbar(inventory);
        this.paletteInventory = inventory;
        this.centerStyle = Style.center(BACKGROUND);
        this.draggedStyle = Style.center(BACKGROUND);
        this.radialStyle = Style.radial(0, BACKGROUND);
    }

    public PaletteContainer(Container inventory, Container palette) {
        super(TYPE, 0);
        this.radialCount = palette.getContainerSize() - 1;
        this.hotbar = new Hotbar(inventory);
        this.paletteInventory = palette;
        this.centerStyle = Style.center(BACKGROUND);
        this.draggedStyle = Style.center(BACKGROUND);
        this.radialStyle = Style.radial(radialCount, BACKGROUND);
    }

    public void updateStyle(PaletteSettings settings) {
        draggedStyle.highlightScale = settings.highlightScale;
        //draggedStyle.highlightColor = settings.highlightColor;
        //draggedStyle.highlightColor = settings.selectedColor;

        radialStyle.highlightScale = settings.highlightScale;
        //radialStyle.highlightColor = settings.highlightColor;
        //radialStyle.hoveredColor = settings.hoveredColor;

        centerStyle.highlightScale = settings.highlightScale;
        //centerStyle.highlightColor = settings.highlightColor;
        //centerStyle.hoveredColor = settings.hoveredColor;
    }

    public Style getDraggedStyle() {
        return draggedStyle;
    }

    /** Swaps the wheel's contents (entering or leaving a subgroup); the hotbar and the carried stack stay. */
    public void setPalette(Container palette, AbstractContainerScreen<?> screen) {
        this.paletteInventory = palette;
        this.radialCount = palette.getContainerSize() - 1;
        this.radialStyle = Style.radial(radialCount, BACKGROUND);
        init(screen);
    }

    /** The palette's subgroup structure, if this family has subgroups. */
    @Nullable
    public PaletteInventory getSubgroups() {
        return paletteInventory instanceof PaletteInventory inventory ? inventory : null;
    }

    /** True if the slot is a subgroup icon or the back slot of this wheel. */
    public boolean isNavigationSlot(@Nullable Slot slot) {
        PaletteInventory inventory = getSubgroups();
        return inventory != null && slot != null && slot.container == inventory && inventory.isNavigation(slot.getContainerSlot());
    }

    public void init(AbstractContainerScreen<?> screen) {
        int centerX = RADIUS+44;
        int centerY = RADIUS+44;

        slots.clear();

        // add the central slot first
        addSlot(new PaletteSlot(paletteInventory, centerStyle, Bounds.NONE, 0, centerX, centerY));

        Polygon polygon = new Polygon(EDGES, RADIUS, PADDING, PADDING);
        polygon.init(centerX, centerY);

        float spacing = 360F / radialCount;
        float halfSpacing = spacing / 2F;
        for (int slotIndex = 1; slotIndex < paletteInventory.getContainerSize(); slotIndex++) {
            int posIndex = slotIndex - 1;
            float angle = FloatMath.clampAngle((posIndex * spacing) + ANGLE_OFFSET);
            Point pos = polygon.getPosition(angle);
            Bounds bounds = polygon.getBounds(angle, halfSpacing);
            // add each radial slot
            addSlot(new PaletteSlot(paletteInventory, radialStyle, bounds, slotIndex, pos.x, pos.y));

            if (slotIndex >= paletteInventory.getContainerSize()) {
                throw new UnsupportedOperationException();
            }
        }

        // screens art translated to guiTop so need to calc the bottom relative to y=guiTop rather than y=0
        int screenBottom = screen.height - screen.topPos;
        int top = screenBottom - hotbar.getHeight();
        hotbar.addTo(this, centerX, top);
    }



    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= slots.size() - 9 && index < slots.size()) {
            Slot slot = slots.get(index);
            if (slot != null && slot.hasItem()) {
                slot.setByPlayer(ItemStack.EMPTY);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.container != paletteInventory;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != paletteInventory;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isCreative();
    }

    public Hotbar getHotbar() {
        return hotbar;
    }

    public Container getPaletteInventory() {
        return paletteInventory;
    }

    public void visitHotbar(Consumer<Slot> consumer) {
        for (int i = slots.size() - 9; i < slots.size(); i++) {
            consumer.accept(getSlot(i));
        }
    }

    public void visitCenter(Consumer<PaletteSlot> consumer) {
        PaletteSlot slot = (PaletteSlot) getSlot(0);
        consumer.accept(slot);
    }

    public void visitRadius(int mouseX, int mouseY, BiConsumer<PaletteSlot, Float> consumer) {
        final Slot closest = getClosestSlot(mouseX, mouseY, false);
        if (closest == null) {
            return;
        }

        final int index = (closest.index - 1);
        visitRadialSlot(index, 0, consumer);

        for (int i = 1, visited = 0; visited < radialCount; i++, visited += 2) {
            if (visited + 1 >= radialCount) {
                break;
            }

            visitRadialSlot(index - i, i, consumer);

            if (visited + 2 >= radialCount) {
                break;
            }

            visitRadialSlot(index + i, i, consumer);
        }
    }

    private void visitRadialSlot(int index, int relativeIndex, BiConsumer<PaletteSlot, Float> consumer) {
        int slotIndex = wrapSlotIndex(index);
        float depth = getRelativeDepth(relativeIndex);
        PaletteSlot slot = (PaletteSlot) getSlot(slotIndex + 1); // slot 0 == center slot so add 1
        consumer.accept(slot, depth);
    }

    private int wrapSlotIndex(int index) {
        if (index < 0) {
            return radialCount + index;
        } else if (index >= radialCount) {
            return index - radialCount;
        } else {
            return index;
        }
    }

    private float getRelativeDepth(float i) {
        if (i == 0F) {
            return 1F;
        }
        return 0F;
    }

    @Nullable
    public Slot getClosestSlot(int mouseX, int mouseY, boolean all) {
        Slot nearest = null;
        int dist2 = Integer.MAX_VALUE;
        for (Slot slot : slots) {
            if (!all) {
                // ignore centre slot
                if (slot.getContainerSlot() == 0) {
                    continue;
                }

                // ignore hotbar slots
                if (slot.container != paletteInventory) {
                    continue;
                }
            }

            int dx = slot.x + 8 - mouseX;
            int dy = slot.y + 8 - mouseY;
            int d2 = dx * dx + dy * dy;
            if (nearest == null || d2 < dist2) {
                nearest = slot;
                dist2 = d2;
            }
        }
        return nearest;
    }
}