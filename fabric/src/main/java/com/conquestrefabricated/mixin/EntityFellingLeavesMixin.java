package com.conquestrefabricated.mixin;

import com.conquestrefabricated.content.treefelling.fabric.FellingLeafEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A burst of leaves where a felled tree's leaf block breaks; see {@link FellingLeafEffects}. */
@Mixin(Entity.class)
public abstract class EntityFellingLeavesMixin {

    @Inject(method = "onClientRemoval", at = @At("HEAD"))
    private void conquest$leafBurst(CallbackInfo ci) {
        if ((Object) this instanceof Display.BlockDisplay display) {
            FellingLeafEffects.removed(display);
        }
    }
}
