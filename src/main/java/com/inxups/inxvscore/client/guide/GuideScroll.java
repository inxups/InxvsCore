package com.inxups.inxvscore.client.guide;

import static com.inxups.inxvscore.client.gui.GuiRenderer.drawRoundedRect;

/** Row-aligned viewport. The whole track is clickable, with a wider hit target than the thumb. */
final class GuideScroll {
    private final int top, step;
    private int right, count, grab;
    int visible, offset;

    GuideScroll(int top, int step) {
        this.top = top;
        this.step = step;
    }

    void layout(int right, int bottom, int count) {
        this.right = right;
        this.count = count;
        visible = Math.max(1, (bottom - top) / step);
        moveTo(offset);
    }

    void moveTo(int row) {
        offset = Math.max(0, Math.min(count - visible, row));
    }

    int rowAt(int y) {
        if (y < top || y >= top + height()) return -1;
        int i = offset + (y - top) / step;
        return i < count ? i : -1;
    }

    int y(int index) { return top + (index - offset) * step; }
    private int height() { return visible * step; }
    private int thumb() { return Math.max(10, height() * visible / count); }
    private int travel() { return height() - thumb(); }
    private int position() { return top + Math.round((float) offset * travel() / (count - visible)); }

    boolean hit(int x, int y) {
        return count > visible && x >= right - 10 && x < right && y >= top && y < top + height();
    }

    void startDrag(int y) {
        grab = y - position();
        if (grab < 0 || grab >= thumb()) grab = thumb() / 2;
        drag(y);
    }

    void drag(int y) {
        moveTo(Math.round((float) (y - top - grab) * (count - visible) / travel()));
    }

    void draw(boolean active) {
        if (count <= visible) return;
        drawRoundedRect(right - 6, top, 3, height(), 1.5f, 0xFF32383C);
        drawRoundedRect(right - 6, position(), 3, thumb(), 1.5f, active ? 0xFF75D5BF : 0xFF677A7B);
    }
}
