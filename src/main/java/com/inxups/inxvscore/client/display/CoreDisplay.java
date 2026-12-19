package com.inxups.inxvscore.client.display;

import com.inxups.inxvscore.InxvsCore;
import org.lwjgl.LWJGLException;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;

import java.awt.GraphicsEnvironment;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Display and mouse coordinates stay logical. Only operations on the drawable use pixels. */
public final class CoreDisplay {
    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("inxvscore.display", "true"));
    private static final MethodHandle PIXEL_SCALE = ENABLED ? findPixelScale() : null;
    private static final String UNDECORATED = "org.lwjgl.opengl.Window.undecorated";
    private static boolean borderless;
    private static String previousDecoration;
    private static boolean desktopWindow;
    private static boolean requestArmRetina;
    private static boolean drawableScaleValid = true;
    private static float scale = 1.0F;
    private static boolean pixelScaleAvailable;
    private static boolean logged;

    private CoreDisplay() {}

    private static MethodHandle findPixelScale() {
        try {
            return MethodHandles.publicLookup().findStatic(Display.class, "getPixelScaleFactor",
                    MethodType.methodType(float.class));
        } catch (NoSuchMethodException | IllegalAccessException | SecurityException e) {
            return null; // Original 1.6.4 LWJGL 2.9.1
        }
    }

    public static void beforeWindow() {
        if (!ENABLED) return;
        String os = System.getProperty("os.name", "");
        boolean hidpi = Boolean.parseBoolean(System.getProperty("inxvscore.hidpi",
                System.getProperty("mate.hidpi", "true")));
        boolean mac = os.startsWith("Mac") && PIXEL_SCALE != null && hidpi;
        if (mac) {
            System.getProperties().putIfAbsent("org.lwjgl.opengl.Display.enableHighDPI", "true");
        } else if (os.startsWith("Windows") && hidpi) {
            // Have the JDK request DPI awareness before LWJGL creates its HWND. On Windows
            // the client rect and mouse are already in the same pixels as the drawable.
            System.getProperties().putIfAbsent("sun.java2d.dpiaware", "true");
            try {
                GraphicsEnvironment.getLocalGraphicsEnvironment();
            } catch (RuntimeException | LinkageError | java.awt.AWTError e) {
                InxvsCore.LOGGER.warn("Could not initialize Windows display DPI awareness", e);
            }
        }
        // LWJGL 2 reports 1x for exclusive fullscreen on macOS, even on Retina.
        // Windows and Linux already use framebuffer pixels and keep native fullscreen by default.
        boolean preferDesktop = mac && Boolean.getBoolean("org.lwjgl.opengl.Display.enableHighDPI");
        String arch = System.getProperty("os.arch", "");
        requestArmRetina = preferDesktop && ("aarch64".equalsIgnoreCase(arch) || "arm64".equalsIgnoreCase(arch));
        borderless = Boolean.parseBoolean(System.getProperty("inxvscore.borderless",
                System.getProperty("mate.borderless", Boolean.toString(preferDesktop))));
    }

    public static void afterWindow() {
        if (!ENABLED) return;
        drawableScaleValid = !requestArmRetina || Display.isFullscreen() || Display.getParent() != null
                || MacRetina.enable();
        if (!drawableScaleValid) InxvsCore.LOGGER.warn("Retina surface unavailable, using 1x viewport");
        logged = false;
        refresh();
    }

    public static boolean useBorderless() {
        return borderless && Display.getParent() == null;
    }

    public static boolean isDesktopWindow() {
        return desktopWindow;
    }

    public static void enterDesktopWindow() throws LWJGLException {
        if (desktopWindow) return;
        DisplayMode desktop = Display.getDesktopDisplayMode();
        previousDecoration = System.setProperty(UNDECORATED, "true");
        desktopWindow = true;
        try {
            // A freshly constructed mode is windowed, even when it fills the desktop.
            Display.setDisplayMode(new DisplayMode(desktop.getWidth(), desktop.getHeight()));
        } catch (LWJGLException | RuntimeException e) {
            leaveDesktopWindow();
            throw e;
        }
    }

    public static void leaveDesktopWindow() {
        if (!desktopWindow) return;
        if (previousDecoration == null) System.clearProperty(UNDECORATED);
        else System.setProperty(UNDECORATED, previousDecoration);
        desktopWindow = false;
    }

    public static void refresh() {
        if (!ENABLED) return;
        float next = 1.0F;
        boolean available = false;
        if (PIXEL_SCALE != null) {
            try {
                float value = (float) PIXEL_SCALE.invokeExact();
                if (Float.isFinite(value) && value >= 1.0F) {
                    available = true;
                    if (drawableScaleValid) next = value;
                }
            } catch (Throwable e) {
                if (e instanceof Error error && !(error instanceof LinkageError)) throw error;
                if (!logged) InxvsCore.LOGGER.warn("Cannot read LWJGL pixel scale", e);
            }
        }
        if (!logged || scale != next || pixelScaleAvailable != available) {
            pixelScaleAvailable = available;
            scale = next;
            logged = true;
            InxvsCore.LOGGER.info("InxvsCore drawable scale {}, window {}x{}, framebuffer {}x{}, GUI font {}, mode {}", scale,
                    Display.getWidth(), Display.getHeight(), pixels(Display.getWidth()), pixels(Display.getHeight()),
                    available ? "bundled" : "Minecraft", desktopWindow ? "borderless" : Display.isFullscreen() ? "fullscreen" : "windowed");
        }
    }

    // A valid 1x result is common on Windows. A missing or broken API also falls back
    // to 1x for the viewport, but must keep the original Minecraft font.
    public static boolean hasPixelScale() {
        return pixelScaleAvailable;
    }

    public static float scale() {
        return scale;
    }

    public static int pixels(int logical) {
        return Math.round(logical * scale);
    }
}
