package com.inxups.inxvscore.mixin.client;

import com.inxups.inxvscore.client.guide.ItemGuide;
import net.minecraft.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiScreen.class)
abstract class GuideInputMixin {
    // RIC screen callbacks cannot cancel input. Keep the underlying server container open.
    @Inject(method = "handleInput", at = @At("HEAD"), cancellable = true)
    private void inxvscore$guideInput(CallbackInfo ci) {
        if (ItemGuide.consumeInput((GuiScreen) (Object) this)) ci.cancel();
    }
}
