package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.font.GuiFont;
import com.inxups.inxvscore.client.gui.GuiRenderer;
import com.inxups.inxvscore.client.gui.GuiTheme;
import net.minecraft.*;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Read-only 16px icon. Custom painters can display fluids without a dependency on a fluid API. */
public final class GuideItemSlot {
    @FunctionalInterface
    public interface Painter {
        void draw(Minecraft mc, int x, int y);
    }

    private static final RenderItem ICON = new RenderItem();
    private final ItemStack stack;
    private final Painter painter;
    private final List<String> hints;
    private final boolean wildcard;

    public GuideItemSlot(ItemStack source) {
        stack = Objects.requireNonNull(source).copy();
        wildcard = stack.getItemSubtype() == Short.MAX_VALUE || stack.getItemSubtype() < 0;
        if (wildcard) stack.setItemSubtype(0);
        painter = null;
        hints = List.of();
    }

    public GuideItemSlot(Painter painter, List<String> tooltip) {
        this.painter = Objects.requireNonNull(painter);
        hints = List.copyOf(tooltip);
        stack = null;
        wildcard = false;
    }

    public List<String> tooltip() {
        if (stack == null) return hints;
        var mc = Minecraft.getMinecraft();
        var result = new ArrayList<String>();
        if (mc.thePlayer != null) {
            for (Object line : stack.getTooltip(mc.thePlayer, false, null)) result.add(String.valueOf(line));
        }
        if (result.isEmpty()) result.add(stack.getDisplayName());
        if (wildcard) result.add(I18n.getString("inxvscore.recipe.any"));
        return result;
    }

    public void draw(GuiFont font, int x, int y, boolean output, boolean hover) {
        var mc = Minecraft.getMinecraft();
        GuiRenderer.drawSlot(mc, x, y, output, output ? 0x9975D5BF : GuiTheme.SLOT_BORDER);
        if (stack != null) {
            drawIcon(mc, stack, x, y, 1);
            if (stack.stackSize > 1) {
                String amount = Integer.toString(stack.stackSize);
                font.drawStringWithShadow(amount, x + 17 - font.getStringWidth(amount), y + 9, 0xFFFFFF);
            }
        } else painter.draw(mc, x, y);
        if (hover) GuiRenderer.drawRoundedRect(x, y, 16, 16, 2, GuiTheme.SLOT_HOVER);
    }

    static void drawIcon(Minecraft mc, ItemStack stack, int x, int y, float scale) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glColor4f(1, 1, 1, 1);
            RenderHelper.enableGUIStandardItemLighting();
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glTranslatef(x, y, 0);
            GL11.glScalef(scale, scale, 1);
            ICON.zLevel = 400;
            ICON.renderItemAndEffectIntoGUI(mc.fontRenderer, mc.getTextureManager(), stack, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }
}
