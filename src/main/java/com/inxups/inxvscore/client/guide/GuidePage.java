package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.font.GuiFont;
import com.inxups.inxvscore.client.gui.GuiRenderer;
import net.minecraft.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

import static com.inxups.inxvscore.client.gui.GuiRenderer.drawRoundedRect;
import static com.inxups.inxvscore.client.gui.GuiTheme.*;

final class GuidePage {
    private static final int ACCENT = 0x75D5BF;
    private static final int ROW = 13;
    private final GuiFont font = new GuiFont();
    private final GuideCatalog catalog;
    private final GuideScroll sidebar = new GuideScroll(32, 17);
    private final GuideScroll body = new GuideScroll(80, ROW);
    private final List<Line> lines = new ArrayList<>();
    private final String index = I18n.getString("inxvscore.guide.index");
    private final String close = I18n.getString("inxvscore.guide.close");
    private GuideScroll dragging;
    private GuideContent content;
    private int width, height, split, margin, textWidth;
    private int rows, lastX, lastY;
    private GuideContent.Preview captured;
    private final List<Panel> panels = new ArrayList<>();

    private record Panel(GuideContent.Preview preview, int row, int height) {}

    private record Line(int row, String text, int color) {}

    GuidePage(GuideCatalog catalog, GuiScreen screen) {
        this.catalog = catalog;
        resize(Minecraft.getMinecraft(), screen);
        select(catalog.selected);
    }

    private void resize(Minecraft mc, GuiScreen screen) {
        dragging = null;
        captured = null;
        width = screen.width;
        height = screen.height;
        font.init(mc);
        split = Math.max(108, Math.min(192, width / 3));
        margin = Math.max(12, Math.min(32, width / 28));
        textWidth = Math.max(1, width - split - 2 * margin - 4);
        sidebar.layout(split, height - 4, catalog.rows.size());
        int active = catalog.rows.indexOf(catalog.selected);
        if (active >= 0) sidebar.moveTo(active < sidebar.visible ? 0 : active - sidebar.visible / 2);
        if (content != null) reflow();
    }

    private void select(GuideCatalog.Row row) {
        catalog.selected = row;
        content = row.book().registration.provider().describe(row.stack().copy());
        body.moveTo(0);
        reflow();
    }

    private void reflow() {
        lines.clear();
        panels.clear();
        rows = 0;
        boolean afterText = false;
        for (var element : content.elements()) {
            if (afterText) rows++;
            if (element instanceof GuideContent.Preview preview) {
                int h = Math.max(1, preview.preferredHeight(font, textWidth, height - 120));
                int count = (h + 9 + ROW - 1) / ROW;
                panels.add(new Panel(preview, rows, count * ROW - 9));
                rows += count;
                afterText = false;
                continue;
            }
            var section = (GuideContent.Section) element;
            afterText = true;
            wrap(section.heading(), ACCENT);
            String row = "";
            for (String name : section.entries()) {
                String next = row.isEmpty() ? name : row + "  /  " + name;
                if (!row.isEmpty() && font.getStringWidth(next) > textWidth) {
                    wrap(row, TEXT_PRIMARY);
                    row = name;
                } else row = next;
            }
            wrap(row, TEXT_PRIMARY);
        }
        if (rows == 0) wrap(I18n.getString("inxvscore.guide.empty"), TEXT_MUTED);
        body.layout(width, height - 6, rows);
    }

    private void wrap(String text, int color) {
        GuideText.wrap(font, text, textWidth, line -> lines.add(new Line(rows++, line, color)));
    }

    void close() { font.close(); }

    void key(int key) {
        switch (key) {
            case Keyboard.KEY_DOWN -> body.moveTo(body.offset + 1);
            case Keyboard.KEY_UP -> body.moveTo(body.offset - 1);
            case Keyboard.KEY_NEXT -> body.moveTo(body.offset + body.visible);
            case Keyboard.KEY_PRIOR -> body.moveTo(body.offset - body.visible);
            case Keyboard.KEY_HOME -> body.moveTo(0);
            case Keyboard.KEY_END -> body.moveTo(Integer.MAX_VALUE);
        }
    }

    private boolean button(int x, int y, int right, String label) {
        return y >= 5 && y < 23 && x >= right - font.getStringWidth(label) - 14 && x < right;
    }

    /** Return true only for the explicit return button. Other clicks stay inside the guide. */
    boolean mouse(int x, int y, int button, boolean pressed, int wheel) {
        GuideScroll pane = x < split ? sidebar : body;
        if (button == 0 && !pressed) {
            dragging = null;
            captured = null;
        }
        if (captured != null) {
            captured.drag(x - lastX, y - lastY);
            lastX = x;
            lastY = y;
            return false;
        }
        if (dragging != null) {
            dragging.drag(y);
            return false;
        }
        if (wheel != 0) pane.moveTo(pane.offset - Integer.signum(wheel) * 3);
        if (!pressed) return false;
        int localX = x - split - margin;
        var panel = panelAt(localX, y);
        if (panel != null) {
            if (button == 0) captured = panel.preview();
            lastX = x;
            lastY = y;
            panel.preview().click(localX, y - body.y(panel.row()), button);
            return false;
        }
        if (button != 0) return false;
        if (button(x, y, width - 8, close)) return true;
        if (pane.hit(x, y)) {
            dragging = pane;
            pane.startDrag(y);
        } else if (button(x, y, split - 8, index)) {
            catalog.index();
            sidebar.layout(split, height - 4, catalog.rows.size());
            sidebar.moveTo(0);
        } else if (x >= 4 && x < split - 9 && sidebar.rowAt(y) >= 0) {
            int i = sidebar.rowAt(y);
            var row = catalog.rows.get(i);
            if (row.stack() != null) {
                if (row != catalog.selected) select(row);
            } else {
                int relative = i - sidebar.offset;
                int anchor = catalog.toggle(row);
                sidebar.layout(split, height - 4, catalog.rows.size());
                if (catalog.expanded(row)) relative = Math.min(relative, sidebar.visible / 3);
                sidebar.moveTo(anchor - relative);
            }
        }
        return false;
    }

    private String fit(String text, int limit) {
        return GuideText.fit(font, text, limit);
    }

    void draw(Minecraft mc, GuiScreen screen) {
        if (width != screen.width || height != screen.height) resize(mc, screen);
        font.refreshScale();
        int mx = Mouse.getX() * width / mc.displayWidth;
        int my = height - Mouse.getY() * height / mc.displayHeight - 1;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            // This opaque page owns the whole screen. Discard depth from the container and EMI.
            GL11.glDepthMask(true);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            drawRoundedRect(0, 0, width, height, 0, 0xFF191C20);
            drawRoundedRect(0, 0, split, height, 0, 0xFF121519);
            drawRoundedRect(split, 0, 1, height, 0, 0xFF30353A);
            GuiRenderer.drawDivider(mc, 0, 28, width);
            font.drawString(fit(content.label(), split - font.getStringWidth(index) - 38), 10, 10, TEXT_BRIGHT);
            drawButton(mc, split - 8, index, mx, my);
            drawButton(mc, width - 8, close, mx, my);
            drawSidebar(mc, mx, my);
            drawArticle(mc, mx, my);
            sidebar.draw(dragging == sidebar || sidebar.hit(mx, my));
            body.draw(dragging == body || body.hit(mx, my));
            int localX = mx - split - margin;
            var hover = panelAt(localX, my);
            if (hover != null && captured == null && dragging == null) {
                drawTooltip(mc, hover.preview().tooltip(localX, my - body.y(hover.row())), mx, my);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawButton(Minecraft mc, int right, String label, int mx, int my) {
        int left = right - font.getStringWidth(label) - 14;
        boolean hover = button(mx, my, right, label);
        GuiRenderer.drawButton(mc, left, 5, right - left, 18, hover, false);
        font.drawString(label, left + 7, 10, hover ? ACCENT : TEXT_PRIMARY);
    }

    private void drawSidebar(Minecraft mc, int mx, int my) {
        int hover = mx >= 4 && mx < split - 9 ? sidebar.rowAt(my) : -1;
        int end = Math.min(catalog.rows.size(), sidebar.offset + sidebar.visible);
        for (int i = sidebar.offset; i < end; i++) {
            var row = catalog.rows.get(i);
            int y = sidebar.y(i);
            boolean active = row == catalog.selected;
            if (active || hover == i) {
                drawRoundedRect(5, y, split - 15, 17, 3, active ? 0xFF20423F : 0xFF282E34);
                if (active) drawRoundedRect(5, y + 3, 2, 11, 1, 0xFF75D5BF);
            }
            if (row.stack() != null) {
                GuideItemSlot.drawIcon(mc, row.stack(), 21, y + 3, 0.75f);
                font.drawString(fit(row.name(), split - 51), 37, y + 5, active ? ACCENT : TEXT_PRIMARY);
            } else {
                boolean mod = row.chapter() == null;
                int x = mod ? 10 : 17;
                boolean current = mod ? row.book() == catalog.selected.book() : row.chapter() == catalog.selected.chapter();
                int color = current ? ACCENT : mod ? TEXT_BRIGHT : TEXT_MUTED;
                drawRoundedRect(x, y + 8, 6, 1, 0, 0xFF000000 | color);
                if (!catalog.expanded(row)) drawRoundedRect(x + 2.5f, y + 5.5f, 1, 6, 0, 0xFF000000 | color);
                int right = split - 14;
                if (!mod) {
                    String count = String.valueOf(row.chapter().items.size());
                    right -= font.getStringWidth(count);
                    font.drawString(count, right, y + 5, TEXT_MUTED);
                    right -= 5;
                }
                font.drawString(fit(row.name(), right - x - 10), x + 10, y + 5, color);
            }
        }
    }

    private void drawArticle(Minecraft mc, int mx, int my) {
        var row = catalog.selected;
        int x = split + margin;
        String path = row.book().registration.name() + "   /   " + row.chapter().name;
        font.drawString(fit(path, width - x - font.getStringWidth(close) - 30), x, 10, TEXT_MUTED);
        drawRoundedRect(x, 36, 30, 30, 5, 0xFF2B3237);
        GuideItemSlot.drawIcon(mc, row.stack(), x + 3, 39, 1.5f);
        float scale = font.getStringWidth(row.name()) * 1.5f <= textWidth - 38 ? 1.5f : 1;
        GL11.glPushMatrix();
        GL11.glTranslatef(x + 38, 51 - 4 * scale, 0);
        GL11.glScalef(scale, scale, 1);
        font.drawString(fit(row.name(), textWidth - 38), 0, 0, TEXT_BRIGHT);
        GL11.glPopMatrix();
        GuiRenderer.drawDivider(mc, x, 73, textWidth);
        int end = body.offset + body.visible;
        for (var panel : panels) {
            if (panel.row() >= end) break;
            if (body.y(panel.row()) + panel.height() > body.y(body.offset)) drawPreview(mc, panel, x, mx, my);
        }
        for (var line : lines) {
            if (line.row >= end) break;
            if (line.row >= body.offset) font.drawString(line.text, x, body.y(line.row), line.color);
        }
    }

    private Panel panelAt(int x, int y) {
        if (x < 0 || x >= textWidth || body.rowAt(y) < 0) return null;
        for (var panel : panels) {
            int localY = y - body.y(panel.row());
            if (localY >= 0 && localY < panel.height()) return panel;
        }
        return null;
    }

    private void drawPreview(Minecraft mc, Panel panel, int x, int mx, int my) {
        int y = body.y(panel.row());
        int top = Math.max(y, body.y(body.offset));
        int bottom = Math.min(y + panel.height(), body.y(body.offset + body.visible));
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GuiRenderer.beginScissor(mc, x, top, textWidth, bottom - top);
            GL11.glTranslatef(x, y, 0);
            drawRoundedRect(0, 0, textWidth, panel.height(), 5, 0xFF222A30);
            panel.preview().draw(font, textWidth, panel.height(), mx - x, my - y);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawTooltip(Minecraft mc, List<String> text, int mx, int my) {
        if (text.isEmpty()) return;
        int count = Math.min(text.size(), (height - 14) / 11);
        int w = Math.min(width - 16, text.stream().limit(count).mapToInt(font::getStringWidth).max().orElse(0));
        int h = count * 11 - 2;
        int x = mx + w + 20 <= width ? mx + 12 : Math.max(8, mx - w - 12);
        int y = Math.max(7, Math.min(height - h - 7, my - 12));
        GuiRenderer.drawTooltipBox(mc, x - 4, y - 4, w + 8, h + 8, 300);
        for (int i = 0; i < count; i++) {
            font.drawStringWithShadow(fit(text.get(i), w), x, y + i * 11, TEXT_PRIMARY);
        }
    }
}
