package com.inxups.inxvscore.mixin.client;

import com.inxups.inxvscore.client.display.CoreDisplay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.EntityRenderer;
import net.minecraft.GuiAchievement;
import net.minecraft.GuiEnchantment;
import net.minecraft.GuiMainMenu;
import net.minecraft.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Minecraft.class, EntityRenderer.class, GuiAchievement.class, GuiEnchantment.class, GuiMainMenu.class})
abstract class ViewportMixin {
    @WrapOperation(method = {"startGame", "loadScreen", "updateCameraAndRender", "renderWorld",
            "updateAchievementWindowScale", "drawGuiContainerBackgroundLayer", "renderSkybox"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glViewport(IIII)V"), remap = false)
    private void inxvscore$drawableViewport(int x, int y, int width, int height, Operation<Void> original) {
        // The panorama is copied into a fixed 256x256 texture before restoring the window viewport.
        if ((Object) this instanceof GuiMainMenu && width == 256 && height == 256) {
            original.call(x, y, width, height);
            return;
        }
        CoreDisplay.refresh();
        original.call(CoreDisplay.pixels(x), CoreDisplay.pixels(y),
                CoreDisplay.pixels(width), CoreDisplay.pixels(height));
    }
}
