package com.inxups.inxvscore.mixin.client;

import com.inxups.inxvscore.client.blueprint.BlueprintRenderer;
import net.minecraft.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class BlueprintWorldRenderMixin {
    @Inject(
            method = "renderWorld",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/EntityRenderer;renderRainSnow(F)V")
    )
    private void inxvscore$renderBlueprintWorld(float partialTicks, long finishTimeNano, CallbackInfo ci) {
        BlueprintRenderer.render(partialTicks);
    }
}
