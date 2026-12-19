package com.inxups.inxvscore.client.gui;

import com.inxups.inxvscore.client.font.GuiFont;
import net.minecraft.GuiScreen;

/** Non-container screens draw their content before the standard buttons. */
public abstract class CoreGuiScreen extends GuiScreen {
    protected final GuiFont guiFont = new GuiFont();

    @Override
    public void initGui() {
        super.initGui();
        guiFont.init(mc);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        guiFont.refreshScale();
        drawContent(mouseX, mouseY, partialTicks);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    protected abstract void drawContent(int mouseX, int mouseY, float partialTicks);

    @Override
    public void onGuiClosed() {
        guiFont.close();
        super.onGuiClosed();
    }
}
