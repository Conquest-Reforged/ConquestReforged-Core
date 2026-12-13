package com.conquestrefabricated.core.item.family.subgroup;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * A subgroup of a block palette: the members of a family that match it are folded into one icon in the
 * palette wheel and shown in a wheel of their own. Defined by {@code assets/<ns>/palette_subgroups/*.json}.
 * <p>
 * A block matches when its class (or a superclass) is named in {@code types} (a trailing {@code *} matches
 * a prefix, e.g. every nested class of one holder), its id is listed in {@code blocks}, or its id matches one
 * of the {@code id_patterns} regexes.
 */
public final class PaletteSubgroup {

    private final Identifier id;
    private final Component title;
    private final int priority;
    private final List<String> types;
    private final List<Identifier> blocks;
    private final List<Pattern> idPatterns;

    PaletteSubgroup(Identifier id, Component title, int priority, List<String> types, List<Identifier> blocks, List<Pattern> idPatterns) {
        this.id = id;
        this.title = title;
        this.priority = priority;
        this.types = types;
        this.blocks = blocks;
        this.idPatterns = idPatterns;
    }

    public Identifier getId() {
        return id;
    }

    public Component getTitle() {
        return title;
    }

    int getPriority() {
        return priority;
    }

    boolean matches(Block block) {
        Identifier key = BuiltInRegistries.BLOCK.getKey(block);
        if (blocks.contains(key)) {
            return true;
        }
        if (!idPatterns.isEmpty()) {
            String name = key.toString();
            for (Pattern pattern : idPatterns) {
                if (pattern.matcher(name).matches()) {
                    return true;
                }
            }
        }
        if (!types.isEmpty()) {
            for (Class<?> type = block.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                String name = type.getName();
                for (String wanted : types) {
                    if (wanted.endsWith("*") ? name.startsWith(wanted.substring(0, wanted.length() - 1)) : name.equals(wanted)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
