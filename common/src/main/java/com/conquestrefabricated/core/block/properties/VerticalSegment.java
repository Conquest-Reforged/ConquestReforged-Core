package com.conquestrefabricated.core.block.properties;

import net.minecraft.util.StringRepresentable;

/** A quarter of a block's height, top to bottom. */
public enum VerticalSegment implements StringRepresentable {
    TOP("top"), MIDDLE2("middle2"), MIDDLE1("middle1"), BOTTOM("bottom");

    private final String name;

    VerticalSegment(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
