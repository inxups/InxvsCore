package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.font.GuiFont;
import com.inxups.inxvscore.client.gui.GuiRenderer;
import com.inxups.inxvscore.client.gui.GuiTheme;
import net.minecraft.Minecraft;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** A local pager. Changing the recipe never changes the article's scroll position. */
public final class GuideRecipePreview implements GuideContent.Preview {
    private final List<GuideLayout> pages;
    private final List<List<String>> captions = new ArrayList<>();
    private int index, width, left, top, previous;
    private float scale;
    private boolean titleClipped;

    public GuideRecipePreview(List<GuideLayout> pages) {
        this.pages = List.copyOf(pages);
        if (pages.isEmpty()) throw new IllegalArgumentException("Missing recipes");
    }

    public static GuideLayout.Builder builder() { return GuideLayout.builder(); }
    public int page() { return index; }
    public int size() { return pages.size(); }

    private float scale(GuideLayout layout, int width) {
        return Math.min(1f, Math.max(1, width - 16) / (float) layout.width);
    }

    private int header(GuideLayout layout) {
        return size() > 1 || !layout.title.isEmpty() ? 28 : 9;
    }

    @Override
    public int preferredHeight(GuiFont font, int width, int available) {
        this.width = width;
        captions.clear();
        previous = width - 50 - font.getStringWidth(size() + " / " + size());
        int height = 0;
        for (var layout : pages) {
            var lines = new ArrayList<String>();
            for (String note : layout.notes) {
                GuideText.wrap(font, note, width - 16, lines::add);
            }
            captions.add(lines);
            int diagram = (int) Math.ceil(layout.height * scale(layout, width));
            height = Math.max(height, header(layout) + diagram + 10 + lines.size() * 12);
        }
        return height;
    }

    @Override
    public void draw(GuiFont font, int width, int height, int mx, int my) {
        if (this.width != width || captions.isEmpty()) preferredHeight(font, width, height);
        var layout = pages.get(index);
        int titleWidth = width - 16;
        if (size() > 1) {
            String count = (index + 1) + " / " + size();
            titleWidth = previous - 12;
            button(font, previous, "<", mx, my);
            button(font, width - 23, ">", mx, my);
            int center = (previous + 17 + width - 23) / 2;
            font.drawString(count, center - font.getStringWidth(count) / 2, 8, GuiTheme.TEXT_PRIMARY);
        }
        String title = GuideText.fit(font, layout.title, titleWidth);
        titleClipped = !title.equals(layout.title);
        font.drawString(title, 8, 8, 0x75D5BF);
        scale = scale(layout, width);
        left = Math.round((width - layout.width * scale) / 2);
        var notes = captions.get(index);
        int diagram = Math.round(layout.height * scale);
        top = header(layout) + Math.max(0, (height - header(layout) - diagram - notes.size() * 12 - 9) / 2);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(left, top, 0);
            GL11.glScalef(scale, scale, 1);
            layout.draw(font, local(mx, left), local(my, top));
        } finally {
            GL11.glPopMatrix();
        }
        int y = top + diagram + 7;
        for (var note : notes) {
            font.drawString(note, (width - font.getStringWidth(note)) / 2, y, GuiTheme.TEXT_MUTED);
            y += 12;
        }
    }

    private int local(int value, int offset) { return (int) Math.floor((value - offset) / scale); }

    @Override
    public List<String> tooltip(int x, int y) {
        if (scale <= 0) return List.of();
        if (titleClipped && y >= 4 && y < 21 && x >= 8 && x < (size() > 1 ? previous - 4 : width - 8)) {
            return List.of(pages.get(index).title);
        }
        return pages.get(index).tooltip(local(x, left), local(y, top));
    }

    private static boolean hit(int x, int mx, int my) {
        return mx >= x && mx < x + 17 && my >= 4 && my < 21;
    }

    private void button(GuiFont font, int x, String label, int mx, int my) {
        GuiRenderer.drawButton(Minecraft.getMinecraft(), x, 4, 17, 17, hit(x, mx, my), false);
        font.drawString(label, x + (17 - font.getStringWidth(label)) / 2, 8, GuiTheme.TEXT_PRIMARY);
    }

    @Override
    public void click(int x, int y, int button) {
        if (button != 0 || size() == 1) return;
        if (hit(width - 23, x, y)) index = (index + 1) % size();
        else if (hit(previous, x, y)) index = Math.floorMod(index - 1, size());
    }
}
