package com.inxups.inxvscore.client.preview;

import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import net.minecraft.Minecraft;
import net.minecraft.RenderBlocks;
import net.minecraft.TextureMap;

import static org.lwjgl.opengl.GL11.*;

/** Draw one grid cell at its lower corner, in both GUI and world projections. */
public final class BlockGeometry {
    private RenderBlocks vanilla;

    public void draw(StructureCell part) {
        var block = part.block();
        glPushMatrix();
        try {
            glColor4f(1, 1, 1, 1);
            if (JsonBlockModelManager.INSTANCE.renderBlockAsItemGeometry(block, part.metadata(), 1)) return;
            // Vanilla's item renderer centers the block around the origin, unlike RIC geometry.
            if (vanilla == null) vanilla = new RenderBlocks();
            Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            glTranslatef(0.5F, 0.5F, 0.5F);
            vanilla.renderBlockAsItem(block, part.metadata(), 1);
        } finally {
            glPopMatrix();
        }
    }
}
