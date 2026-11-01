package com.conquestrefabricated.mixin;

import com.conquestrefabricated.content.treefelling.fabric.FellingLeafEffects;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves shaken off a felled tree as it falls; see {@link FellingLeafEffects}. */
@Mixin(Display.class)
public abstract class DisplayFellingLeavesMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void conquest$shedLeaves(CallbackInfo ci) {
        if ((Object) this instanceof Display.BlockDisplay display && display.level().isClientSide()) {
            FellingLeafEffects.tick(display);
        }
    }
}
