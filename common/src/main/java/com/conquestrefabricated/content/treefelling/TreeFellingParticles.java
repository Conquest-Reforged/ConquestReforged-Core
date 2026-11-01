package com.conquestrefabricated.content.treefelling;

import com.conquestrefabricated.core.Namespaces;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Particles of tree felling. */
public final class TreeFellingParticles {

    /** A puff of dust thrown up where a trunk lands, tinted the colour of the ground it came off. */
    public static final ParticleType<ColorParticleOption> DUST = new ParticleType<>(false) {
        @Override
        public MapCodec<ColorParticleOption> codec() {
            return ColorParticleOption.codec(this);
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
            return ColorParticleOption.streamCodec(this);
        }
    };

    private TreeFellingParticles() {
    }

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(Namespaces.DEFAULT, "felling_dust"), DUST);
    }
}
