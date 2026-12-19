package com.inxups.inxvscore.mixin.client;

import com.inxups.inxvscore.client.display.CoreDisplay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.Minecraft;
import org.lwjgl.LWJGLException;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;

@Mixin(Minecraft.class)
abstract class DisplayMixin {
    @Shadow public int displayWidth;
    @Shadow public int displayHeight;
    @Shadow private int tempDisplayWidth;
    @Shadow private int tempDisplayHeight;
    @Shadow private boolean fullscreen;

    @Inject(method = "startGame", at = @At("HEAD"))
    private void inxvscore$prepareWindow(CallbackInfo ci) {
        CoreDisplay.beforeWindow();
    }

    @Inject(method = "startGame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/OpenGlHelper;initializeTextures()V"))
    private void inxvscore$initialSurface(CallbackInfo ci) {
        CoreDisplay.afterWindow();
    }

    @Inject(method = "toggleFullscreen", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/Display;setVSyncEnabled(Z)V"))
    private void inxvscore$recreatedSurface(CallbackInfo ci) {
        CoreDisplay.afterWindow();
    }

    // RIC has no hook before LWJGL creates/recreates its window. Keep Minecraft's
    // fullscreen flag for F11 and GUI sizing, but never switch the desktop mode.
    @WrapOperation(method = {"startGame", "toggleFullscreen"}, at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/Display;setFullscreen(Z)V"))
    private void inxvscore$fullscreen(boolean enabled, Operation<Void> original) throws LWJGLException {
        if (enabled && CoreDisplay.useBorderless()) CoreDisplay.enterDesktopWindow();
        else original.call(enabled);
    }

    @Inject(method = "toggleFullscreen", at = @At("HEAD"))
    private void inxvscore$prepareToggle(CallbackInfo ci) {
        if (fullscreen) {
            // LWJGL reads the decoration property during setDisplayMode, before setFullscreen.
            CoreDisplay.leaveDesktopWindow();
        } else if (CoreDisplay.useBorderless()) {
            tempDisplayWidth = Display.getWidth();
            tempDisplayHeight = Display.getHeight();
        }
    }

    @Inject(method = "updateDisplayMode", at = @At("HEAD"), cancellable = true)
    private void inxvscore$desktopMode(CallbackInfo ci) throws LWJGLException {
        if (!CoreDisplay.useBorderless()) return;
        CoreDisplay.enterDesktopWindow();
        displayWidth = Display.getDisplayMode().getWidth();
        displayHeight = Display.getDisplayMode().getHeight();
        ci.cancel();
    }

    @WrapOperation(method = "runGameLoop", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/Minecraft;toggleFullscreen()V"))
    private void inxvscore$leaveExclusiveOnFocusLoss(Minecraft client, Operation<Void> original) {
        if (!CoreDisplay.isDesktopWindow()) original.call(client);
    }

    @WrapOperation(method = {"screenshotListener", "takeScreenshot"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/ScreenShotHelper;saveScreenshot(Ljava/io/File;II)Ljava/lang/String;"))
    private String inxvscore$captureDrawable(File directory, int width, int height, Operation<String> original) {
        return original.call(directory, CoreDisplay.pixels(width), CoreDisplay.pixels(height));
    }
}
