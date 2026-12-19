package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.font.GuiFont;
import com.inxups.inxvscore.client.gui.GuiRenderer;
import com.inxups.inxvscore.client.gui.GuiTheme;
import net.minecraft.ItemStack;
import net.minecraft.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** One immutable recipe diagram. Coordinates refer to icon origins, excluding slot borders. */
public final class GuideLayout {
    private record Slot(int x, int y, GuideItemSlot icon, boolean output) {
        boolean contains(int mx, int my) {
            return mx >= x - 1 && mx < x + 17 && my >= y - 1 && my < y + 17;
        }
    }
    private record Symbol(int x, int y, boolean flame) {}

    final String title;
    final List<String> notes;
    final int width, height;
    private final List<Slot> slots;
    private final List<Symbol> symbols;

    private GuideLayout(Builder b) {
        title = b.title;
        notes = List.copyOf(b.notes);
        slots = List.copyOf(b.slots);
        symbols = List.copyOf(b.symbols);
        width = b.width;
        height = b.height;
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final List<Slot> slots = new ArrayList<>();
        private final List<Symbol> symbols = new ArrayList<>();
        private final List<String> notes = new ArrayList<>();
        private String title = "";
        private int width, height;

        public Builder title(String title) { this.title = Objects.requireNonNull(title); return this; }
        public Builder note(String text) { if (!text.isBlank()) notes.add(text); return this; }
        public Builder input(int x, int y, ItemStack stack) { return input(x, y, new GuideItemSlot(stack)); }
        public Builder output(int x, int y, ItemStack stack) { return output(x, y, new GuideItemSlot(stack)); }
        public Builder input(int x, int y, GuideItemSlot icon) { return slot(x, y, Objects.requireNonNull(icon), false); }
        public Builder output(int x, int y, GuideItemSlot icon) { return slot(x, y, Objects.requireNonNull(icon), true); }
        public Builder empty(int x, int y) { return slot(x, y, null, false); }

        private Builder slot(int x, int y, GuideItemSlot icon, boolean output) {
            include(x, y, 16);
            slots.add(new Slot(x, y, icon, output));
            return this;
        }

        public Builder arrow(int x, int y) {
            include(x, y, 20);
            symbols.add(new Symbol(x, y, false));
            return this;
        }

        public Builder flame(int x, int y) {
            include(x, y, 16);
            symbols.add(new Symbol(x, y, true));
            return this;
        }

        private void include(int x, int y, int w) {
            if (x < 0 || y < 0) throw new IllegalArgumentException("Negative recipe coordinates");
            width = Math.max(width, x + w);
            height = Math.max(height, y + 16);
        }

        public GuideLayout layout() {
            if (slots.isEmpty()) throw new IllegalStateException("Recipe requires a slot");
            return new GuideLayout(this);
        }

        public GuideRecipePreview build() { return new GuideRecipePreview(List.of(layout())); }
    }

    void draw(GuiFont font, int mx, int my) {
        var mc = Minecraft.getMinecraft();
        for (var symbol : symbols) {
            if (symbol.flame) GuiRenderer.drawFlame(mc, symbol.x, symbol.y, 16, 1);
            else GuiRenderer.drawProgressArrow(mc, symbol.x, symbol.y, 20, 16, 1);
        }
        for (var slot : slots) {
            if (slot.icon == null) GuiRenderer.drawSlot(mc, slot.x, slot.y, false, GuiTheme.SLOT_BORDER);
            else slot.icon.draw(font, slot.x, slot.y, slot.output, slot.contains(mx, my));
        }
    }

    List<String> tooltip(int x, int y) {
        for (var slot : slots) {
            if (slot.icon != null && slot.contains(x, y)) return slot.icon.tooltip();
        }
        return List.of();
    }
}
