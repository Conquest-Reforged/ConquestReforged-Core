package com.conquestrefabricated.content.treefarming;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * What a potted seedling is and how far it has got: the {@code conquest:seedling} component.
 *
 * <p>Growth is worked out from the game clock rather than ticked: {@link #growth} and {@link #water} are as they
 * were at {@link #since}, and {@link #at} brings them up to any later time. A seedling grows while it has water
 * and stands still once dry, so it ages the same in a chest, an unloaded chunk or a player's hand, and the client
 * can show the same numbers in a tooltip without the server rewriting the stack. {@code since} is -1 until the
 * first time the seedling is seen in a world - crafting has no clock - and a newly potted seedling starts dry.</p>
 *
 * <p>Pot and soil are kept as items (the pot comes back when the sapling is planted), the {@code sapling} is the
 * block planted, and {@code species} is the name Conquest of Arborea grows it as. {@code days} and
 * {@code waterDays} are fixed when it is potted, from the config, the soil and the pot.</p>
 *
 * @param days      game days of watered growth from seed to sapling
 * @param waterDays game days a full pot of water lasts
 * @param growth    0 to 1, at {@code since}
 * @param water     0 to 1, at {@code since}
 */
public record Seedling(String species, Holder<Block> sapling, Holder<Item> pot, Holder<Item> soil,
                       float days, float waterDays, float growth, float water, long since) {

    private static final Codec<Holder<Block>> BLOCK = net.minecraft.core.registries.BuiltInRegistries.BLOCK.holderByNameCodec();
    private static final Codec<Holder<Item>> ITEM = net.minecraft.core.registries.BuiltInRegistries.ITEM.holderByNameCodec();

    public static final Codec<Seedling> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("species").forGetter(Seedling::species),
            BLOCK.fieldOf("sapling").forGetter(Seedling::sapling),
            ITEM.fieldOf("pot").forGetter(Seedling::pot),
            ITEM.fieldOf("soil").forGetter(Seedling::soil),
            Codec.FLOAT.fieldOf("days").forGetter(Seedling::days),
            Codec.FLOAT.fieldOf("water_days").forGetter(Seedling::waterDays),
            Codec.FLOAT.optionalFieldOf("growth", 0.0F).forGetter(Seedling::growth),
            Codec.FLOAT.optionalFieldOf("water", 0.0F).forGetter(Seedling::water),
            Codec.LONG.optionalFieldOf("since", -1L).forGetter(Seedling::since)
    ).apply(i, Seedling::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Seedling> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Seedling::species,
            ByteBufCodecs.holderRegistry(Registries.BLOCK), Seedling::sapling,
            ByteBufCodecs.holderRegistry(Registries.ITEM), Seedling::pot,
            ByteBufCodecs.holderRegistry(Registries.ITEM), Seedling::soil,
            ByteBufCodecs.FLOAT, Seedling::days,
            ByteBufCodecs.FLOAT, Seedling::waterDays,
            ByteBufCodecs.FLOAT, Seedling::growth,
            ByteBufCodecs.FLOAT, Seedling::water,
            ByteBufCodecs.VAR_LONG, Seedling::since,
            Seedling::new);

    /** A seed just potted: dry, not grown at all, and not yet on any clock. */
    public static Seedling potted(String species, Holder<Block> sapling, ItemStack pot, ItemStack soil) {
        float days = (float) (TreeFarming.seedlingDays() / TreeFarming.soilGrowth(soil));
        float waterDays = (float) (TreeFarming.waterDays() * TreeFarming.potWater(pot) * TreeFarming.soilWater(soil));
        return new Seedling(species, sapling, pot.typeHolder(), soil.typeHolder(), days, waterDays, 0.0F, 0.0F, -1L);
    }

    public boolean started() {
        return since >= 0;
    }

    /** This seedling as it is at {@code now}. Before it is started, or with no clock, it is as it was. */
    public Seedling at(long now) {
        if (now < 0) {
            return this;
        }
        if (!started()) {
            return withSince(now);
        }
        double elapsed = Math.max(0L, now - since) / (double) TreeFarming.DAY;
        double wet = Math.min(elapsed, water * waterDays);
        float grown = (float) Math.min(1.0, growth + wet / days);
        float left = (float) Math.max(0.0, water - elapsed / waterDays);
        return new Seedling(species, sapling, pot, soil, days, waterDays, grown, left, now);
    }

    /** As it is at {@code now}, with the pot topped up. */
    public Seedling watered(long now) {
        Seedling current = at(now);
        return new Seedling(species, sapling, pot, soil, days, waterDays, current.growth, 1.0F, current.since);
    }

    public boolean grown() {
        return growth >= 1.0F;
    }

    /** Game days of watered growth still to come. */
    public double daysLeft() {
        return Math.max(0.0, (1.0 - growth) * days);
    }

    /** Game days until the pot is dry. */
    public double daysOfWater() {
        return water * waterDays;
    }

    /** Growth as a whole percentage, never showing 100 until it is done. */
    public int growthPercent() {
        return grown() ? 100 : Math.min(99, Mth.floor(growth * 100.0F));
    }

    private Seedling withSince(long now) {
        return new Seedling(species, sapling, pot, soil, days, waterDays, growth, water, now);
    }
}
