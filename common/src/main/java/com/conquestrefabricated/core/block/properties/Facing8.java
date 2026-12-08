package com.conquestrefabricated.core.block.properties;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

/**
 * Compass directions in clockwise order from north (Architects' rotation 0-7). The names match
 * {@code Direction}'s and WorldEdit's, so tools that rotate or flip "facing" can read them.
 */
public enum Facing8 implements StringRepresentable {
    NORTH("north"), NORTHEAST("northeast"), EAST("east"), SOUTHEAST("southeast"),
    SOUTH("south"), SOUTHWEST("southwest"), WEST("west"), NORTHWEST("northwest");

    private static final Facing8[] VALUES = values();

    private final String name;

    Facing8(String name) {
        this.name = name;
    }

    /** The direction for a player's yaw: the one they face away from, as for {@code facing} blocks. */
    public static Facing8 fromYaw(float yaw) {
        // yaw 0 looks south, so it gives north
        return VALUES[Math.round(yaw / 45.0F) & 7];
    }

    public boolean isCorner() {
        return (ordinal() & 1) == 1;
    }

    public Facing8 rotate(Rotation rotation) {
        int quarter = switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> 2;
            case CLOCKWISE_180 -> 4;
            case COUNTERCLOCKWISE_90 -> 6;
        };
        return VALUES[(ordinal() + quarter) & 7];
    }

    /** LEFT_RIGHT swaps north and south, FRONT_BACK swaps east and west, as for {@code Direction}. */
    public Facing8 mirror(Mirror mirror) {
        return switch (mirror) {
            case NONE -> this;
            case LEFT_RIGHT -> VALUES[(4 - ordinal()) & 7];
            case FRONT_BACK -> VALUES[(8 - ordinal()) & 7];
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
