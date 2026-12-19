package com.inxups.inxvscore.client.font;

import com.inxups.inxvscore.InxvsCore;
import com.inxups.inxvscore.client.display.CoreDisplay;
import net.minecraft.FontRenderer;
import net.minecraft.Minecraft;
import net.minecraft.ScaledResolution;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** One alpha atlas per open screen. All GL calls run on the client render thread. */
public final class GuiFont implements AutoCloseable {
    private static final int CELL = 16;
    private static final int PADDING = 3;
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    private FontRenderer vanilla;
    private Graphics2D graphics;
    private FontMetrics latin;
    private FontMetrics cjk;
    private int[] pixels;
    private ByteBuffer alpha;
    private int grid;
    private int guiScale;
    private boolean pixelScaleAvailable;
    private int scale;
    private int texture;

    private record Glyph(int advance, float u, float v) {}

    // Load once per client. Derive sizes per screen without installing fonts in the JVM or OS.
    private static final class Fonts {
        static final Font INTER = load("inter-frozen-medium.otf");
        static final Font SOURCE_HAN = load("source-han-sans-cn-medium.otf");

        private static Font load(String file) {
            String path = "/assets/inxvscore/font/" + file;
            try (InputStream stream = GuiFont.class.getResourceAsStream(path)) {
                if (stream == null) throw new IOException("Missing font " + path);
                return Font.createFont(Font.TRUETYPE_FONT, stream);
            } catch (IOException | FontFormatException e) {
                InxvsCore.LOGGER.warn("Cannot load GUI font " + file, e);
                return new Font(Font.SANS_SERIF, Font.PLAIN, 1);
            }
        }
    }

    private FontMetrics metricsFor(char c) {
        return latin.getFont().canDisplay(c) ? latin : cjk;
    }

    /** Call when a screen opens or resizes. */
    public void init(Minecraft mc) {
        guiScale = new ScaledResolution(mc.gameSettings, mc.displayWidth, mc.displayHeight).getScaleFactor();
        init(mc.fontRenderer, CoreDisplay.pixels(guiScale));
    }

    /** A move between monitors can change the framebuffer scale without resizing the window. */
    public void refreshScale() {
        int next = CoreDisplay.pixels(guiScale);
        if (scale != clampScale(next) || pixelScaleAvailable != CoreDisplay.hasPixelScale()) {
            init(vanilla, next);
        }
    }

    private static int clampScale(int value) {
        return Math.max(1, Math.min(8, value));
    }

    private void init(FontRenderer vanilla, int pixelSize) {
        close();
        this.vanilla = vanilla;
        scale = clampScale(pixelSize);
        pixelScaleAvailable = CoreDisplay.hasPixelScale();
        if (!pixelScaleAvailable) return;
        // Limit the alpha atlas to 2048 pixels even on large Retina displays.
        grid = scale > 4 ? 16 : 32;
        int size = CELL * scale;
        try {
            BufferedImage tile = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            pixels = ((DataBufferInt) tile.getRaster().getDataBuffer()).getData();
            alpha = BufferUtils.createByteBuffer(pixels.length);
            graphics = tile.createGraphics();
            graphics.setBackground(new Color(0, true));
            graphics.setColor(Color.WHITE);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float fontSize = 8.0F * scale;
            latin = graphics.getFontMetrics(Fonts.INTER.deriveFont(fontSize));
            cjk = graphics.getFontMetrics(Fonts.SOURCE_HAN.deriveFont(fontSize));
        } catch (RuntimeException | LinkageError | java.awt.AWTError e) {
            close();
            InxvsCore.LOGGER.warn("GUI font unavailable, using Minecraft font", e);
        }
    }

    @Override
    public void close() {
        if (texture != 0) {
            GL11.glDeleteTextures(texture);
            texture = 0;
        }
        glyphs.clear();
        if (graphics != null) {
            graphics.dispose();
            graphics = null;
        }
        latin = null;
        cjk = null;
        pixels = null;
        alpha = null;
    }

    // Preserve Minecraft formatting and avoid splitting complex scripts into isolated glyphs.
    private boolean supports(String text) {
        if (latin == null || text == null || text.length() > grid * grid) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' || Character.isISOControl(c) || Character.isSurrogate(c)
                    || Character.getType(c) == Character.NON_SPACING_MARK) {
                return false;
            }
            if (!glyphs.containsKey(c)) {
                switch (Character.UnicodeScript.of(c)) {
                    case LATIN, HAN, COMMON, HIRAGANA, KATAKANA, HANGUL, CYRILLIC, GREEK -> {
                        if (!latin.getFont().canDisplay(c) && !cjk.getFont().canDisplay(c)) return false;
                    }
                    default -> { return false; }
                }
            }
        }
        return true;
    }

    public int getStringWidth(String text) {
        if (!supports(text)) return vanilla.getStringWidth(text);
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            Glyph glyph = glyphs.get(c);
            width += glyph != null ? glyph.advance : metricsFor(c).charWidth(c);
        }
        return Math.round(width / (float) scale);
    }

    public void drawString(String text, int x, int y, int color) {
        draw(text, x, y, color, false);
    }

    public void drawStringWithShadow(String text, int x, int y, int color) {
        draw(text, x, y, color, true);
    }

    private void draw(String text, int x, int y, int color, boolean shadow) {
        if (!supports(text)) {
            vanilla.drawString(text, x, y, color, shadow);
            return;
        }
        if (text.isEmpty()) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            bindAtlas();
            // Reserve enough slots for the entire line before emitting its quads.
            if (glyphs.size() + text.length() > grid * grid) glyphs.clear();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (!glyphs.containsKey(c)) upload(c);
            }
            if (shadow) {
                float shift = Math.round(0.5F * scale) / (float) scale;
                render(text, x + shift, y + shift, 0, 0.55F);
            }
            render(text, x, y, color, 1.0F);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void bindAtlas() {
        if (texture != 0) {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            return;
        }
        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        // Each atlas texel already contains antialiased coverage for one framebuffer pixel.
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        int size = grid * CELL * scale;
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_ALPHA, size, size, 0,
                GL11.GL_ALPHA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
    }

    private void upload(char c) {
        int size = CELL * scale;
        FontMetrics metrics = metricsFor(c);
        graphics.setFont(metrics.getFont());
        graphics.clearRect(0, 0, size, size);
        graphics.drawString(String.valueOf(c), PADDING * scale, (PADDING + 7) * scale);
        alpha.clear();
        for (int pixel : pixels) {
            int coverage = pixel >>> 24;
            // Tighten soft edges without thresholding thin strokes at the smallest GUI scale.
            if (scale > 1 && coverage != 0 && coverage != 255) {
                float a = coverage / 255.0F;
                float smooth = a * a * (3.0F - 2.0F * a);
                coverage = Math.round(255.0F * (0.4F * a + 0.6F * smooth));
            }
            alpha.put((byte) coverage);
        }
        alpha.flip();
        int col = glyphs.size() % grid;
        int row = glyphs.size() / grid;
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, col * size, row * size, size, size,
                GL11.GL_ALPHA, GL11.GL_UNSIGNED_BYTE, alpha);
        glyphs.put(c, new Glyph(metrics.charWidth(c), col / (float) grid, row / (float) grid));
    }

    private void render(String text, float x, float y, int color, float opacity) {
        GL11.glColor4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, opacity);
        float step = 1.0F / grid;
        float top = y - PADDING;
        int offset = 0;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < text.length(); i++) {
            Glyph glyph = glyphs.get(text.charAt(i));
            float left = x - PADDING + offset / (float) scale;
            GL11.glTexCoord2f(glyph.u, glyph.v);
            GL11.glVertex2f(left, top);
            GL11.glTexCoord2f(glyph.u, glyph.v + step);
            GL11.glVertex2f(left, top + CELL);
            GL11.glTexCoord2f(glyph.u + step, glyph.v + step);
            GL11.glVertex2f(left + CELL, top + CELL);
            GL11.glTexCoord2f(glyph.u + step, glyph.v);
            GL11.glVertex2f(left + CELL, top);
            offset += glyph.advance;
        }
        GL11.glEnd();
    }
}
