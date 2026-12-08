package com.conquestrefabricated.core.block.properties;

import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class ModBlockProperties {
    public static final IntegerProperty TOGGLE_2 = IntegerProperty.create("toggle", 1, 2);
    public static final BooleanProperty OFFSET_TOGGLE = BooleanProperty.create("offset_toggle");
    public static final IntegerProperty LIGHT_0_3 = IntegerProperty.create("light", 0, 3);
    public static final EnumProperty<Half> TYPE_UPDOWN = EnumProperty.create("type", Half.class);
    public static final EnumProperty<Third> TYPE_UPMIDDLEDOWN = EnumProperty.create("type", Third.class);
    public static final BooleanProperty EXTENSION_TOGGLE = BooleanProperty.create("extension_toggle");
    public static final IntegerProperty LAYERS_4 = IntegerProperty.create("layer", 1, 4);
    public static final BooleanProperty GROWTH_DISABLED = BooleanProperty.create("growth_disabled");
    public static final BooleanProperty TOGGLE_BOOLEAN = BooleanProperty.create("toggle");
    /** Which end stubs a beam has: 1 none, 2 bottom, 3 top, 4 both. */
    public static final IntegerProperty EXTENSION_4 = IntegerProperty.create("extension", 1, 4);
    public static final IntegerProperty VARIANT_4 = IntegerProperty.create("variant", 1, 4);
    /** Eight horizontal directions: the four of {@code horizontal_facing} and the corners between them. */
    public static final EnumProperty<Facing8> FACING_8 = EnumProperty.create("facing", Facing8.class);
    public static final EnumProperty<Third> HALF_UPMIDDLEDOWN = EnumProperty.create("half", Third.class);
    public static final EnumProperty<DirectionalHalf> HALF_FRONTBACK = EnumProperty.create("half", DirectionalHalf.class);
    public static final EnumProperty<VerticalSegment> PART_VERTICAL = EnumProperty.create("part", VerticalSegment.class);
}
