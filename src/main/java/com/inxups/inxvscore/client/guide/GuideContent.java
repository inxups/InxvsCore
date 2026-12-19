package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.font.GuiFont;

import java.util.ArrayList;
import java.util.List;

/** Localized content for one item. The guide handles layout, wrapping and scrolling. */
public final class GuideContent {
    interface Element {}

    /** Draw in local GUI coordinates. The page clips the preview and handles scrolling. */
    public interface Preview extends Element {
        default int minimumHeight() { return 95; }
        default int preferredHeight(GuiFont font, int width, int available) {
            return Math.max(minimumHeight(), Math.min(212, available - 9));
        }
        default List<String> tooltip(int x, int y) { return List.of(); }
        void draw(GuiFont font, int width, int height, int mouseX, int mouseY);
        default void click(int x, int y, int button) {}
        default void drag(int dx, int dy) {}
    }

    record Section(String heading, List<String> entries) implements Element {}

    private final String label;
    private final List<Element> elements = new ArrayList<>();

    public GuideContent(String label) {
        this.label = label;
    }

    public void section(String heading, String body) {
        list(heading, List.of(body));
    }

    public void list(String heading, List<String> entries) {
        if (!entries.isEmpty()) elements.add(new Section(heading, List.copyOf(entries)));
    }

    public void preview(Preview preview) { elements.add(java.util.Objects.requireNonNull(preview)); }
    public void recipe(GuideRecipePreview recipe) { preview(recipe); }

    String label() { return label; }
    List<Element> elements() { return elements; }
}
