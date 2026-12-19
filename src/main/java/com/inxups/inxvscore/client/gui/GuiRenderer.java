package com.inxups.inxvscore.client.gui;

import com.inxups.inxvscore.client.display.CoreDisplay;
import net.minecraft.Minecraft;
import net.minecraft.ScaledResolution;
import org.lwjgl.opengl.GL11;

public final class GuiRenderer {
    private static final int CORNER_SEGMENTS = 10;
    private static final double HALF_PI = Math.PI * 0.5D;

    private static final float[] FLAME_POINTS = {
            0.50F, 0.08F,
            0.59F, 0.22F,
            0.70F, 0.38F,
            0.78F, 0.54F,
            0.80F, 0.68F,
            0.74F, 0.81F,
            0.63F, 0.90F,
            0.50F, 0.94F,
            0.37F, 0.90F,
            0.26F, 0.81F,
            0.20F, 0.68F,
            0.22F, 0.54F,
            0.30F, 0.38F,
            0.41F, 0.22F
    };

    private GuiRenderer() {
    }

    public static float getHairline(Minecraft mc) {
        if (mc == null || mc.gameSettings == null) {
            return 0.5F;
        }
        ScaledResolution sr = new ScaledResolution(mc.gameSettings, mc.displayWidth, mc.displayHeight);
        return Math.max(0.5F, 1.0F / Math.max(1, sr.getScaleFactor()));
    }

    public static void drawRoundedRect(float x, float y, float w, float h, float r, int argb) {
        if (w <= 0.0F || h <= 0.0F || ((argb >>> 24) & 0xFF) == 0) {
            return;
        }
        float radius = Math.max(0.0F, Math.min(r, Math.min(w, h) * 0.5F));
        beginDraw(argb);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(x + w * 0.5F, y + h * 0.5F);
        emitCornerFan(x + w - radius, y + radius, radius, -HALF_PI, 0.0D);
        emitCornerFan(x + w - radius, y + h - radius, radius, 0.0D, HALF_PI);
        emitCornerFan(x + radius, y + h - radius, radius, HALF_PI, Math.PI);
        emitCornerFan(x + radius, y + radius, radius, Math.PI, Math.PI + HALF_PI);
        GL11.glVertex2f(x + w - radius, y);
        GL11.glEnd();
        endDraw();
    }

    public static void drawRoundedRectOutline(float x, float y, float w, float h, float r, float thickness, int argb) {
        if (w <= 0.0F || h <= 0.0F || thickness <= 0.0F || ((argb >>> 24) & 0xFF) == 0) {
            return;
        }
        float t = Math.min(thickness, Math.min(w, h) * 0.5F);
        float outerR = Math.max(0.0F, Math.min(r, Math.min(w, h) * 0.5F));
        float innerW = Math.max(0.0F, w - t * 2.0F);
        float innerH = Math.max(0.0F, h - t * 2.0F);
        float innerR = Math.max(0.0F, Math.min(outerR - t, Math.min(innerW, innerH) * 0.5F));

        float ix = x + t;
        float iy = y + t;

        beginDraw(argb);
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        emitCornerRing(x + w - outerR, y + outerR, outerR, ix + innerW - innerR, iy + innerR, innerR, -HALF_PI, 0.0D);
        emitCornerRing(x + w - outerR, y + h - outerR, outerR, ix + innerW - innerR, iy + innerH - innerR, innerR, 0.0D, HALF_PI);
        emitCornerRing(x + outerR, y + h - outerR, outerR, ix + innerR, iy + innerH - innerR, innerR, HALF_PI, Math.PI);
        emitCornerRing(x + outerR, y + outerR, outerR, ix + innerR, iy + innerR, innerR, Math.PI, Math.PI + HALF_PI);
        GL11.glVertex2f(x + w - outerR, y);
        GL11.glVertex2f(ix + innerW - innerR, iy);
        GL11.glEnd();
        endDraw();
    }

    public static void drawPanel(Minecraft mc, float x, float y, float w, float h) {
        drawRoundedRect(x - 1.0F, y + 1.0F, w + 2.0F, h + 1.5F, GuiTheme.PANEL_RADIUS + 1.0F,
                GuiTheme.PANEL_SHADOW);
        drawRoundedRect(x, y, w, h, GuiTheme.PANEL_RADIUS, GuiTheme.PANEL_BG);
        drawRoundedRectOutline(x, y, w, h, GuiTheme.PANEL_RADIUS, getHairline(mc), GuiTheme.PANEL_BORDER);
    }

    public static void drawDivider(Minecraft mc, float x, float y, float w) {
        drawRoundedRect(x, y, w, getHairline(mc), 0.0F, GuiTheme.DIVIDER);
    }

    public static void drawSlot(Minecraft mc, int itemX, int itemY, boolean emphasized, int borderArgb) {
        float x = emphasized ? itemX - 3.0F : itemX - 1.0F;
        float y = emphasized ? itemY - 3.0F : itemY - 1.0F;
        float size = emphasized ? 22.0F : 18.0F;
        float radius = emphasized ? GuiTheme.SLOT_RADIUS + 0.5F : GuiTheme.SLOT_RADIUS;
        drawRoundedRect(x, y, size, size, radius, GuiTheme.SLOT_BG);
        drawRoundedRectOutline(x, y, size, size, radius, getHairline(mc), borderArgb);
    }

    public static void drawFlame(Minecraft mc, float x, float y, float size, float fillRatio) {
        drawFlame(mc, x, y, size, fillRatio, GuiTheme.FLAME_FILL);
    }

    public static void drawFlame(Minecraft mc, float x, float y, float size, float fillRatio, int fillArgb) {
        if (size <= 0.0F) {
            return;
        }
        drawFlameShape(x, y, size, GuiTheme.TRACK_BG);
        float ratio = clamp01(fillRatio);
        if (ratio == 1) {
            drawFlameShape(x, y, size, fillArgb);
        } else if (ratio > 0.001F) {
            float fillHeight = size * ratio;
            beginScissor(mc, x, y + size - fillHeight, size, fillHeight);
            drawFlameShape(x, y, size, fillArgb);
            endScissor();
        }
    }

    public static void drawProgressArrow(Minecraft mc, float x, float y, float w, float h, float progress) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        drawArrowShape(x, y, w, h, GuiTheme.TRACK_BG);
        float ratio = clamp01(progress);
        if (ratio == 1) {
            drawArrowShape(x, y, w, h, GuiTheme.ARROW_FILL);
        } else if (ratio > 0.001F) {
            beginScissor(mc, x, y, w * ratio, h);
            drawArrowShape(x, y, w, h, GuiTheme.ARROW_FILL);
            endScissor();
        }
    }

    public static void drawProgressBar(Minecraft mc, float x, float y, float w, float h, float progress, int fillArgb) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        float radius = Math.min(2.5F, h * 0.5F);
        drawRoundedRect(x, y, w, h, radius, GuiTheme.TRACK_BG);
        float ratio = clamp01(progress);
        if (ratio == 1) {
            drawArrowShape(x, y, w, h, GuiTheme.ARROW_FILL);
        } else if (ratio > 0.001F) {
            beginScissor(mc, x, y, w * ratio, h);
            drawRoundedRect(x, y, w, h, radius, fillArgb);
            endScissor();
        }
    }

    public static void drawEnergyBar(Minecraft mc, float x, float y, float w, float h, float ratio) {
        if (w <= 2.0F || h <= 2.0F) {
            return;
        }
        float radius = Math.min(2.5F, w * 0.35F);
        float hairline = getHairline(mc);
        drawRoundedRect(x, y, w, h, radius, GuiTheme.SLOT_BG);

        float clamped = clamp01(ratio);
        if (clamped > 0.001F) {
            float innerH = h - 2.0F;
            float fillH = innerH * clamped;
            float innerRadius = Math.max(0.5F, radius - 0.5F);
            beginScissor(mc, x + 1.0F, y + 1.0F + innerH - fillH, w - 2.0F, fillH);
            drawRoundedRect(x + 1.0F, y + 1.0F, w - 2.0F, innerH, innerRadius, GuiTheme.ENERGY_FILL);
            endScissor();
        }

        float tickX = x + 2.0F;
        float tickW = Math.max(1.0F, w - 4.0F);
        drawRoundedRect(tickX, y + h * 0.25F, tickW, hairline, 0.0F, GuiTheme.ENERGY_TICK);
        drawRoundedRect(tickX, y + h * 0.50F, tickW, hairline, 0.0F, GuiTheme.ENERGY_TICK);
        drawRoundedRect(tickX, y + h * 0.75F, tickW, hairline, 0.0F, GuiTheme.ENERGY_TICK);
        drawRoundedRectOutline(x, y, w, h, radius, hairline, GuiTheme.ENERGY_BORDER);
    }

    @FunctionalInterface
    public interface FluidPainter<T> {
        /** Paint the full tank. The renderer clips it to the filled region. */
        void draw(Minecraft mc, T fluid, float x, float y, float width, float height);
    }

    public static <T> void drawFluidBar(Minecraft mc, float x, float y, float w, float h,
                                        float ratio, T fluid, FluidPainter<T> painter) {
        if (w <= 2.0F || h <= 2.0F) {
            return;
        }
        float radius = Math.min(2.5F, w * 0.35F);
        float hairline = getHairline(mc);
        drawRoundedRect(x, y, w, h, radius, GuiTheme.SLOT_BG);

        float clamped = clamp01(ratio);
        if (fluid != null && clamped > 0.001F) {
            float innerH = h - 2.0F;
            float fillH = innerH * clamped;
            beginScissor(mc, x + 1, y + 1 + innerH - fillH, w - 2, fillH);
            try {
                painter.draw(mc, fluid, x + 1, y + 1, w - 2, innerH);
            } finally {
                endScissor();
            }
        }

        float tickX = x + 2.0F;
        float tickW = Math.max(1.0F, w - 4.0F);
        drawRoundedRect(tickX, y + h * 0.25F, tickW, hairline, 0.0F, GuiTheme.ENERGY_TICK);
        drawRoundedRect(tickX, y + h * 0.50F, tickW, hairline, 0.0F, GuiTheme.ENERGY_TICK);
        drawRoundedRect(tickX, y + h * 0.75F, tickW, hairline, 0.0F, GuiTheme.ENERGY_TICK);
        drawRoundedRectOutline(x, y, w, h, radius, hairline, GuiTheme.ENERGY_BORDER);
    }

    public static void drawButton(Minecraft mc, float x, float y, float w, float h, boolean hovered, boolean active) {
        int bg = active ? GuiTheme.BUTTON_ACTIVE_BG
                : (hovered ? GuiTheme.BUTTON_HOVER_BG : GuiTheme.BUTTON_BG);
        drawRoundedRect(x, y, w, h, GuiTheme.BUTTON_RADIUS, bg);
        drawRoundedRectOutline(x, y, w, h, GuiTheme.BUTTON_RADIUS, getHairline(mc), GuiTheme.BUTTON_BORDER);
    }

    public static void drawTooltipBox(Minecraft mc, float x, float y, float w, float h, float zLevel) {
        GL11.glPushMatrix();
        GL11.glTranslatef(0.0F, 0.0F, zLevel);
        drawRoundedRect(x - 0.5F, y + 0.75F, w + 1.0F, h + 1.0F, GuiTheme.TOOLTIP_RADIUS + 0.5F,
                GuiTheme.PANEL_SHADOW);
        drawRoundedRect(x, y, w, h, GuiTheme.TOOLTIP_RADIUS, GuiTheme.TOOLTIP_BG);
        drawRoundedRectOutline(x, y, w, h, GuiTheme.TOOLTIP_RADIUS, getHairline(mc), GuiTheme.TOOLTIP_BORDER);
        GL11.glPopMatrix();
    }

    private static void drawFlameShape(float x, float y, float size, int argb) {
        beginDraw(argb);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(x + 0.50F * size, y + 0.62F * size);
        for (int i = 0; i < FLAME_POINTS.length; i += 2) {
            GL11.glVertex2f(x + FLAME_POINTS[i] * size, y + FLAME_POINTS[i + 1] * size);
        }
        GL11.glVertex2f(x + FLAME_POINTS[0] * size, y + FLAME_POINTS[1] * size);
        GL11.glEnd();
        endDraw();
    }

    private static void drawArrowShape(float x, float y, float w, float h, int argb) {
        float splitX = x + w * 0.58F;
        beginDraw(argb);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x, y + h * 0.33F);
        GL11.glVertex2f(x, y + h * 0.67F);
        GL11.glVertex2f(splitX, y + h * 0.67F);
        GL11.glVertex2f(splitX, y + h * 0.33F);
        GL11.glEnd();

        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2f(splitX, y + h * 0.08F);
        GL11.glVertex2f(splitX, y + h * 0.92F);
        GL11.glVertex2f(x + w, y + h * 0.50F);
        GL11.glEnd();
        endDraw();
    }

    private static void emitCornerFan(float cx, float cy, float radius, double startAngle, double endAngle) {
        for (int i = 0; i <= CORNER_SEGMENTS; i++) {
            double angle = startAngle + (endAngle - startAngle) * i / CORNER_SEGMENTS;
            GL11.glVertex2f(cx + (float) Math.cos(angle) * radius, cy + (float) Math.sin(angle) * radius);
        }
    }

    private static void emitCornerRing(float ox, float oy, float outerR,
                                       float ix, float iy, float innerR,
                                       double startAngle, double endAngle) {
        for (int i = 0; i <= CORNER_SEGMENTS; i++) {
            double angle = startAngle + (endAngle - startAngle) * i / CORNER_SEGMENTS;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            GL11.glVertex2f(ox + cos * outerR, oy + sin * outerR);
            GL11.glVertex2f(ix + cos * innerR, iy + sin * innerR);
        }
    }

    /** Clip to a screen-space rectangle until the caller restores GL_SCISSOR_BIT. */
    public static void beginScissor(Minecraft mc, float screenX, float screenY, float w, float h) {
        if (mc == null || mc.gameSettings == null) {
            return;
        }
        ScaledResolution sr = new ScaledResolution(mc.gameSettings, mc.displayWidth, mc.displayHeight);
        float scale = Math.max(1, sr.getScaleFactor()) * CoreDisplay.scale();
        int framebufferHeight = CoreDisplay.pixels(mc.displayHeight);
        int sx = Math.max(0, (int) Math.floor(screenX * scale));
        int sy = Math.max(0, framebufferHeight - (int) Math.ceil((screenY + h) * scale));
        int sw = Math.max(0, (int) Math.ceil((screenX + w) * scale) - sx);
        int sh = Math.max(0, framebufferHeight - (int) Math.floor(screenY * scale) - sy);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(sx, sy, sw, sh);
    }

    private static void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    private static void beginDraw(int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255.0F;
        float r = ((argb >>> 16) & 0xFF) / 255.0F;
        float g = ((argb >>> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glColor4f(r, g, b, a);
    }

    private static void endDraw() {
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
