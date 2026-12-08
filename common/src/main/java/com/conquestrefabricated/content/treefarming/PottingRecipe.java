package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.core.Namespaces;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * A seed, a pot and some soil crafted into a potted seedling ({@code conquest:potting}). It is a shapeless
 * recipe - so it shows in the recipe book like any other - that also says which {@code species} the seed grows
 * into and which {@code sapling} block it is planted as, and fills in the result's {@link Seedling} from the pot
 * and soil actually used:
 *
 * <pre>{@code
 * { "type": "conquest:potting", "species": "oak", "sapling": "conquest:oak_sapling",
 *   "ingredients": ["conquest:acorn", "#conquest:seedling_pots", "#conquest:seedling_soils"],
 *   "result": { "id": "conquest:potted_seedling" } }
 * }</pre>
 */
public class PottingRecipe extends ShapelessRecipe {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "potting");

    private static final Codec<Holder<Block>> BLOCK = BuiltInRegistries.BLOCK.holderByNameCodec();

    public static final MapCodec<PottingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
            Codec.STRING.fieldOf("species").forGetter(PottingRecipe::species),
            BLOCK.fieldOf("sapling").forGetter(PottingRecipe::sapling),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.template),
            Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients)
    ).apply(i, PottingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PottingRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
            ByteBufCodecs.STRING_UTF8, PottingRecipe::species,
            ByteBufCodecs.holderRegistry(Registries.BLOCK), PottingRecipe::sapling,
            ItemStackTemplate.STREAM_CODEC, recipe -> recipe.template,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), recipe -> recipe.ingredients,
            PottingRecipe::new);

    public static final RecipeSerializer<PottingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final String species;
    private final Holder<Block> sapling;
    private final ItemStackTemplate template;
    private final List<Ingredient> ingredients;

    public PottingRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, String species, Holder<Block> sapling,
                         ItemStackTemplate result, List<Ingredient> ingredients) {
        super(commonInfo, bookInfo, result, ingredients);
        this.species = species;
        this.sapling = sapling;
        this.template = result;
        this.ingredients = ingredients;
    }

    public String species() {
        return species;
    }

    /** The potting recipe for {@code species}, or null if none grows it. */
    public static @org.jetbrains.annotations.Nullable PottingRecipe forSpecies(net.minecraft.server.MinecraftServer server, String species) {
        for (net.minecraft.world.item.crafting.RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            if (holder.value() instanceof PottingRecipe potting && potting.species.equals(species)) {
                return potting;
            }
        }
        return null;
    }

    /** Every species a potting recipe grows. */
    public static java.util.stream.Stream<String> species(net.minecraft.server.MinecraftServer server) {
        return server.getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value() instanceof PottingRecipe)
                .map(holder -> ((PottingRecipe) holder.value()).species)
                .distinct()
                .sorted();
    }

    public Holder<Block> sapling() {
        return sapling;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack result = super.assemble(input);
        ItemStack pot = ItemStack.EMPTY, soil = ItemStack.EMPTY;
        for (ItemStack stack : input.items()) {
            if (pot.isEmpty() && stack.is(TreeFarming.POTS)) {
                pot = stack;
            } else if (soil.isEmpty() && stack.is(TreeFarming.SOILS)) {
                soil = stack;
            }
        }
        if (!result.isEmpty() && !pot.isEmpty() && !soil.isEmpty()) {
            result.set(TreeFarmingComponents.SEEDLING, Seedling.potted(species, sapling, pot, soil));
        }
        return result;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer) SERIALIZER;
    }
}
