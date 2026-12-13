package com.conquestrefabricated.core.item.family.subgroup;

import com.conquestrefabricated.core.item.family.Family;
import com.conquestrefabricated.core.item.family.FamilyRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Palette subgroups, loaded from the client resources {@code assets/<ns>/palette_subgroups/*.json}:
 * <pre>
 * {
 *   "title": "Diagonal beams",                       // shown in the wheel (or "translate": key, title = fallback)
 *   "types": ["com.example.Holder$*"],               // block classes (or superclasses); trailing * = prefix
 *   "blocks": ["conquest:some_block"],               // explicit block ids
 *   "id_patterns": ["conquest:.*_diagonal"],         // regexes on the full block id
 *   "priority": 0                                    // higher wins when a block matches several
 * }
 * </pre>
 * Subgroups apply to any palette family; a family keeps a subgroup only when at least two of its members
 * match and at least one member stays in the main wheel (see Palette).
 */
public final class PaletteSubgroups {

    private static final Logger LOG = LoggerFactory.getLogger("conquest/palette_subgroups");
    private static final String FOLDER = "palette_subgroups";

    private static volatile List<PaletteSubgroup> subgroups = List.of();
    private static final Map<Block, Optional<PaletteSubgroup>> CACHE = new IdentityHashMap<>();

    private PaletteSubgroups() {
    }

    public static synchronized Optional<PaletteSubgroup> find(Block block) {
        if (subgroups.isEmpty()) {
            return Optional.empty();
        }
        return CACHE.computeIfAbsent(block, PaletteSubgroups::resolve);
    }

    private static Optional<PaletteSubgroup> resolve(Block block) {
        for (PaletteSubgroup subgroup : subgroups) {
            if (subgroup.matches(block)) {
                return Optional.of(subgroup);
            }
        }
        return Optional.empty();
    }

    public static synchronized void load(ResourceManager manager) {
        CACHE.clear();
        // sorted by id so the result does not depend on pack listing order
        Map<Identifier, Resource> resources = new TreeMap<>(manager.listResources(FOLDER, id -> id.getPath().endsWith(".json")));
        List<PaletteSubgroup> loaded = new ArrayList<>();
        resources.forEach((file, resource) -> {
            try (InputStreamReader reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                String path = file.getPath();
                Identifier id = Identifier.fromNamespaceAndPath(file.getNamespace(),
                        path.substring(FOLDER.length() + 1, path.length() - ".json".length()));
                loaded.add(parse(id, json));
            } catch (Exception e) {
                LOG.error("Could not read palette subgroup {}", file, e);
            }
        });
        loaded.sort(Comparator.comparingInt(PaletteSubgroup::getPriority).reversed());
        subgroups = List.copyOf(loaded);
        report();
    }

    private static PaletteSubgroup parse(Identifier id, JsonObject json) {
        String fallback = json.has("title") ? json.get("title").getAsString() : id.getPath();
        Component title = json.has("translate")
                ? Component.translatableWithFallback(json.get("translate").getAsString(), fallback)
                : Component.literal(fallback);
        int priority = json.has("priority") ? json.get("priority").getAsInt() : 0;
        List<String> types = strings(json, "types");
        List<Identifier> blocks = strings(json, "blocks").stream().map(Identifier::parse).toList();
        List<Pattern> patterns = strings(json, "id_patterns").stream().map(Pattern::compile).toList();
        return new PaletteSubgroup(id, title, priority, types, blocks, patterns);
    }

    private static List<String> strings(JsonObject json, String key) {
        if (!json.has(key)) {
            return List.of();
        }
        JsonArray array = json.getAsJsonArray(key);
        List<String> list = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            list.add(element.getAsString());
        }
        return List.copyOf(list);
    }

    /** Logs, per subgroup, how many families it splits and how many blocks it takes out of their main wheels. */
    private static void report() {
        if (subgroups.isEmpty()) {
            return;
        }
        Map<PaletteSubgroup, int[]> counts = new IdentityHashMap<>();
        FamilyRegistry.BLOCKS.values().forEach(family -> count(family, counts));
        for (PaletteSubgroup subgroup : subgroups) {
            int[] c = counts.getOrDefault(subgroup, new int[3]);
            LOG.info("Palette subgroup {}: {} families, {} blocks (sizes {}-{})", subgroup, c[0], c[1],
                    c[0] == 0 ? 0 : c[2] & 0xFFFF, c[0] == 0 ? 0 : c[2] >>> 16);
        }
    }

    private static void count(Family<Block> family, Map<PaletteSubgroup, int[]> counts) {
        Map<PaletteSubgroup, Integer> inFamily = new IdentityHashMap<>();
        for (Block member : family.getMembers()) {
            find(member).ifPresent(s -> inFamily.merge(s, 1, Integer::sum));
        }
        inFamily.forEach((subgroup, n) -> {
            if (n < 2 || n >= family.size()) {
                return;
            }
            int[] c = counts.computeIfAbsent(subgroup, s -> new int[]{0, 0, 0xFFFF});
            c[0]++;
            c[1] += n;
            int min = Math.min(c[2] & 0xFFFF, n);
            int max = Math.max(c[2] >>> 16, n);
            c[2] = min | (max << 16);
        });
    }
}
