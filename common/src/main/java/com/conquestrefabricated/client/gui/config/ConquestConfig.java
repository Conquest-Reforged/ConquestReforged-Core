package com.conquestrefabricated.client.gui.config;

import com.google.gson.*;
import dev.architectury.injectables.annotations.ExpectPlatform;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectBidirectionalIterator;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Collections;
import java.util.Map;

public class ConquestConfig {
    public static final Logger LOGGER = LoggerFactory.getLogger("Conquest Config");
    protected static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static ConquestConfig INSTANCE = init();
    static {
        INSTANCE.load();
    }

    protected final File file;
    protected final Object2ObjectLinkedOpenHashMap<String, Option<?>> optionMap = new Object2ObjectLinkedOpenHashMap<>();
    protected final Map<String, Option<?>> optionMapView = Collections.unmodifiableMap(optionMap);

    public final Option.BooleanOption plantSlowness = addOption(new Option.BooleanOption("plant_slowness", true));
    public final Option.BooleanOption plantBreaking = addOption(new Option.BooleanOption("plant_breaking", true));
    public final Option.BooleanOption passThroughLeaves = addOption(new Option.BooleanOption("pass_through_leaves", true));
    /** Sea water, salt pans and boiling kettles. Off leaves the blocks inert and sea water unscoopable. */
    public final Option.BooleanOption saltProduction = addOption(new Option.BooleanOption("salt_production", true));
    /** Food going off: perishable stacks age in inventories, containers and on the ground. */
    public final Option.BooleanOption spoilage = addOption(new Option.BooleanOption("spoilage", true));
    /** Chopping the foot of a tree with an axe brings the whole tree down. */
    public final Option.BooleanOption treeFelling = addOption(new Option.BooleanOption("tree_felling", true));
    /** Game days a potted seedling takes to grow into a sapling, in ordinary soil (rich soil is quicker, poor slower). */
    public final Option.DoubleOption seedlingDays = addOption(new Option.DoubleOption("seedling_days", 14.0));
    /** Game days a small pot of ordinary soil stays watered (a large pot holds twice as much). */
    public final Option.DoubleOption seedlingWaterDays = addOption(new Option.DoubleOption("seedling_water_days", 3.0));
    /** Game days from planting a sapling to its first tree. */
    public final Option.DoubleOption saplingDays = addOption(new Option.DoubleOption("sapling_days", 7.0));
    /** Game days from each tree stage to the next (small to medium, medium to large...). */
    public final Option.DoubleOption treeStageDays = addOption(new Option.DoubleOption("tree_stage_days", 14.0));
    public final Option.BooleanOption ignore_intro = addOption(new Option.BooleanOption("ignore_intro", false));
    public final Option.BooleanOption ignore_dependencies = addOption(new Option.BooleanOption("ignore_dependencies", false));
    public final Option.BooleanOption using_modpack = addOption(new Option.BooleanOption("using_modpack", false));

    public ConquestConfig(File file) {
        this.file = file;
    }

    @ExpectPlatform
    public static ConquestConfig init() {
        throw new AssertionError("This method should be replaced by platform implementations!");
    }

    public void load() {
        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                fromJson(JsonParser.parseReader(reader));
            } catch (Exception e) {
                LOGGER.error("Could not load config from file '" + file.getAbsolutePath() + "'", e);
            }
        }
        save();
    }

    public void save() {
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(toJson(), writer);
        } catch (Exception e) {
            LOGGER.error("Could not save config to file '" + file.getAbsolutePath() + "'", e);
        }
    }

    protected void fromJson(JsonElement json) throws JsonParseException {
        if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            ObjectBidirectionalIterator<Object2ObjectMap.Entry<String, Option<?>>> iterator = optionMap.object2ObjectEntrySet().fastIterator();
            while (iterator.hasNext()) {
                Object2ObjectMap.Entry<String, Option<?>> entry = iterator.next();
                JsonElement element = object.get(entry.getKey());
                if (element != null) {
                    try {
                        entry.getValue().fromJson(element);
                    } catch (JsonParseException e) {
                        LOGGER.error("Could not read option '" + entry.getKey() + "'", e);
                    }
                }
            }
        } else {
            throw new JsonParseException("Json must be an object");
        }
    }

    protected JsonElement toJson() {
        JsonObject object = new JsonObject();
        ObjectBidirectionalIterator<Object2ObjectMap.Entry<String, Option<?>>> iterator = optionMap.object2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            Object2ObjectMap.Entry<String, Option<?>> entry = iterator.next();
            object.add(entry.getKey(), entry.getValue().toJson());
        }
        return object;
    }

    protected <T extends Option<?>> T addOption(T option) {
        Option<?> old = optionMap.put(option.getKey(), option);
        if (old != null) {
            LOGGER.warn("Option with key '" + old.getKey() + "' was overridden");
        }
        return option;
    }

    @Nullable
    public Option<?> getOption(String key) {
        return optionMap.get(key);
    }

    public Map<String, Option<?>> getOptionMapView() {
        return optionMapView;
    }
}
