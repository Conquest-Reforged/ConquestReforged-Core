package com.conquestrefabricated.core.block.properties;

import net.minecraft.util.StringRepresentable;

/** Front or back half of a block, along its facing. */
public enum DirectionalHalf implements StringRepresentable {
    FRONT("front"), BACK("back");

    private final String name;

    DirectionalHalf(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
