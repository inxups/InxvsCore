package com.inxups.inxvscore.client.blueprint;

import com.inxups.inxvscore.client.preview.BlockGeometry;
import com.inxups.inxvscore.client.preview.StructureLayout;
import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.StructureRotation;
import net.minecraft.EntityLivingBase;
import net.minecraft.Minecraft;
import net.minecraft.World;
import org.lwjgl.opengl.GL11;

public final class BlueprintRenderer {
    private static final BlockGeometry GEOMETRY = new BlockGeometry();

    private BlueprintRenderer() {
    }

    public static void render(float partialTicks) {
        if (BlueprintManager.active() == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.renderViewEntity == null) {
            return;
        }
        World world = mc.theWorld;
        if (!BlueprintManager.visible(world)) {
            return;
        }

        Blueprint blueprint = BlueprintManager.active();

        EntityLivingBase view = mc.renderViewEntity;
        double camX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
        double camY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks;
        double camZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;

        var anchor = BlueprintManager.anchor();
        StructureRotation rotation = BlueprintManager.rotation();
        int visLayer = BlueprintManager.effectiveVisibleLayer();
        var scan = BlueprintManager.scan;

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(-camX, -camY, -camZ);
            GL11.glDisable(GL11.GL_FOG);

            if (!BlueprintManager.isFormed()) renderMissingModels(blueprint, scan, rotation, visLayer);
            renderOverlayGuides(blueprint, scan, world, visLayer, partialTicks);
            if (!BlueprintManager.isLocked()) renderFootprintOutline(blueprint.layout(), anchor, rotation);
        } finally {
            GL11.glLineWidth(1.0F);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void renderMissingModels(Blueprint blueprint, BlueprintScan scan,
                                            StructureRotation rotation, int visLayer) {
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        float rotYaw = switch (rotation) {
            case NONE -> 0.0F;
            case CLOCKWISE_90 -> -90.0F;
            case CLOCKWISE_180 -> 180.0F;
            case COUNTERCLOCKWISE_90 -> 90.0F;
        };

        for (var target : scan.targets) {
            if (target.occupied() || !target.visible(visLayer)) continue;
            var cell = target.cell();
            var wp = target.pos();
            float scale = blueprint.isAnchor(cell) || target == scan.hovered ? 0.62F : 0.56F;
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(wp.x() + 0.5, wp.y() + 0.5, wp.z() + 0.5);
                GL11.glRotatef(rotYaw, 0.0F, 1.0F, 0.0F);
                GL11.glScalef(scale, scale, scale);
                GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
                blueprint.rules().transform(cell);
                GEOMETRY.draw(cell);
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    private static void renderOverlayGuides(Blueprint blueprint, BlueprintScan scan, World world,
                                            int visLayer, float partialTicks) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);

        float pulse = 0.5F + 0.5F * (float) Math.sin((world.getTotalWorldTime() + partialTicks) * 0.25D);

        if (!BlueprintManager.isFormed()) {
            for (var target : scan.targets) {
                if (!target.visible(visLayer)) continue;
                var cell = target.cell();
                var wp = target.pos();
                int wx = wp.x(), wy = wp.y(), wz = wp.z();
                boolean isHovered = target == scan.hovered;
                if (target.occupied()) {
                    drawFilledBox(wx - 0.015, wy - 0.015, wz - 0.015,
                            wx + 1.015, wy + 1.015, wz + 1.015,
                            1.0F, 0.22F, 0.22F, 0.20F + 0.12F * pulse);
                    GL11.glLineWidth(isHovered ? 3.2F : 2.4F);
                    drawWireBox(wx - 0.015, wy - 0.015, wz - 0.015,
                            wx + 1.015, wy + 1.015, wz + 1.015,
                            1.0F, 0.28F, 0.28F, 0.96F);
                    continue;
                }

                float r;
                float g;
                float b;
                float fillAlpha;
                float edgeAlpha;
                if (blueprint.isAnchor(cell)) {
                    r = 1.0F;
                    g = 0.82F;
                    b = 0.28F;
                    fillAlpha = 0.20F;
                    edgeAlpha = 0.90F;
                } else if (blueprint.rules().highlight(cell)) {
                    r = 0.30F;
                    g = 0.96F;
                    b = 0.78F;
                    fillAlpha = 0.15F;
                    edgeAlpha = 0.80F;
                } else {
                    r = 0.26F;
                    g = 0.84F;
                    b = 0.94F;
                    fillAlpha = 0.14F;
                    edgeAlpha = 0.76F;
                }

                if (isHovered) {
                    fillAlpha += 0.08F;
                    edgeAlpha = 0.98F;
                    GL11.glLineWidth(2.6F);
                } else {
                    GL11.glLineWidth(1.4F);
                }

                drawFilledBox(wx + 0.02, wy + 0.02, wz + 0.02,
                        wx + 0.98, wy + 0.98, wz + 0.98,
                        r, g, b, fillAlpha);
                drawWireBox(wx + 0.02, wy + 0.02, wz + 0.02,
                        wx + 0.98, wy + 0.98, wz + 0.98,
                        r, g, b, edgeAlpha);
            }
        }

        for (var marker : scan.markers) {
            var wp = marker.pos();
            int px = wp.x(), py = wp.y(), pz = wp.z();
            boolean placed = marker.placed();
            float r = placed ? 0.28F : 0.30F;
            float g = placed ? 0.92F : 0.82F;
            float b = placed ? 0.52F : 0.96F;
            drawFilledBox(px + 0.08, py + 0.01, pz + 0.08,
                    px + 0.92, py + 0.07, pz + 0.92,
                    r, g, b, placed ? 0.22F : 0.14F);
            GL11.glLineWidth(1.5F);
            drawWireBox(px + 0.08, py + 0.01, pz + 0.08,
                    px + 0.92, py + 0.07, pz + 0.92,
                    r, g, b, placed ? 0.85F : 0.70F);
        }
    }

    private static void renderFootprintOutline(StructureLayout blueprint, BlockPos anchor, StructureRotation rotation) {
        int minLX = -blueprint.anchorX();
        int maxLX = blueprint.width() - 1 - blueprint.anchorX();
        int minLZ = -blueprint.anchorZ();
        int maxLZ = blueprint.depth() - 1 - blueprint.anchorZ();
        int baseLY = -blueprint.anchorY();

        BlockPos c1 = BlueprintScan.position(anchor, rotation, minLX, baseLY, minLZ);
        BlockPos c2 = BlueprintScan.position(anchor, rotation, maxLX, baseLY, maxLZ);
        int minX = Math.min(c1.x(), c2.x());
        int maxX = Math.max(c1.x(), c2.x()) + 1;
        int minZ = Math.min(c1.z(), c2.z());
        int maxZ = Math.max(c1.z(), c2.z()) + 1;
        double y = anchor.y() + baseLY + 0.025D;

        GL11.glLineWidth(1.6F);
        GL11.glColor4f(0.75F, 0.96F, 1.0F, 0.72F);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glVertex3d(minX, y, minZ);
        GL11.glVertex3d(maxX, y, minZ);
        GL11.glVertex3d(maxX, y, maxZ);
        GL11.glVertex3d(minX, y, maxZ);
        GL11.glEnd();
    }

    private static void drawFilledBox(double x0, double y0, double z0,
                                      double x1, double y1, double z1,
                                      float r, float g, float b, float a) {
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_QUADS);
        // Bottom (-Y)
        GL11.glVertex3d(x0, y0, z0);
        GL11.glVertex3d(x1, y0, z0);
        GL11.glVertex3d(x1, y0, z1);
        GL11.glVertex3d(x0, y0, z1);
        // Top (+Y)
        GL11.glVertex3d(x0, y1, z0);
        GL11.glVertex3d(x0, y1, z1);
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x1, y1, z0);
        // North (-Z)
        GL11.glVertex3d(x0, y0, z0);
        GL11.glVertex3d(x0, y1, z0);
        GL11.glVertex3d(x1, y1, z0);
        GL11.glVertex3d(x1, y0, z0);
        // South (+Z)
        GL11.glVertex3d(x0, y0, z1);
        GL11.glVertex3d(x1, y0, z1);
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x0, y1, z1);
        // West (-X)
        GL11.glVertex3d(x0, y0, z0);
        GL11.glVertex3d(x0, y0, z1);
        GL11.glVertex3d(x0, y1, z1);
        GL11.glVertex3d(x0, y1, z0);
        // East (+X)
        GL11.glVertex3d(x1, y0, z0);
        GL11.glVertex3d(x1, y1, z0);
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x1, y0, z1);
        GL11.glEnd();
    }

    private static void drawWireBox(double x0, double y0, double z0,
                                    double x1, double y1, double z1,
                                    float r, float g, float b, float a) {
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_LINES);
        // Bottom loop
        line(x0, y0, z0, x1, y0, z0);
        line(x1, y0, z0, x1, y0, z1);
        line(x1, y0, z1, x0, y0, z1);
        line(x0, y0, z1, x0, y0, z0);
        // Top loop
        line(x0, y1, z0, x1, y1, z0);
        line(x1, y1, z0, x1, y1, z1);
        line(x1, y1, z1, x0, y1, z1);
        line(x0, y1, z1, x0, y1, z0);
        // Verticals
        line(x0, y0, z0, x0, y1, z0);
        line(x1, y0, z0, x1, y1, z0);
        line(x1, y0, z1, x1, y1, z1);
        line(x0, y0, z1, x0, y1, z1);
        GL11.glEnd();
    }

    private static void line(double x0, double y0, double z0, double x1, double y1, double z1) {
        GL11.glVertex3d(x0, y0, z0);
        GL11.glVertex3d(x1, y1, z1);
    }
}
