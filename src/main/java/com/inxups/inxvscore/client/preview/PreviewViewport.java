package com.inxups.inxvscore.client.preview;

import net.minecraft.RenderHelper;
import net.minecraft.Vec3;
import org.lwjgl.BufferUtils;

import java.nio.DoubleBuffer;

import static org.lwjgl.opengl.GL11.*;

/** Clipped local GUI viewport. Shares the host's depth buffer and never clears the surrounding GUI. */
public final class PreviewViewport {
    private final PreviewCamera camera = new PreviewCamera();
    private final DoubleBuffer plane = BufferUtils.createDoubleBuffer(4);
    private int left, top, width, height;
    private float scale;

    public PreviewCamera camera() { return camera; }

    public void bounds(int left, int top, int width, int height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    public boolean contains(int x, int y) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    public void zoom(int x, int y) {
        if (contains(x, y)) camera.zoom(centerX() - x, centerY() - y);
    }

    private float centerX() { return left + width / 2F; }
    private float centerY() { return top + height / 2F; }

    Vec3 unproject(int x, int y, double z, double cx, double cy, double cz) {
        if (scale == 0 || !contains(x, y)) return null;
        return camera.unproject(x - centerX(), y - centerY(), scale, z, cx, cy, cz);
    }

    /** Draw a scene centered on (0,0,0). Diameter is in model units, not GUI pixels. */
    public boolean draw(double diameter, PreviewRenderer renderer) {
        if (!(diameter > 0) || !Double.isFinite(diameter)) throw new IllegalArgumentException("Invalid diameter");
        int size = Math.min(width, height) - 9;
        scale = size <= 0 ? 0 : size / (float) diameter * camera.magnification();
        if (scale == 0) return false;

        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glMatrixMode(GL_MODELVIEW);
        glPushMatrix();
        try {
            // Define the planes before rotating so they also work inside translated GUI widgets.
            clip(GL_CLIP_PLANE0, 1, 0, -left);
            clip(GL_CLIP_PLANE1, -1, 0, left + width);
            clip(GL_CLIP_PLANE2, 0, 1, -top);
            clip(GL_CLIP_PLANE3, 0, -1, top + height);
            glEnable(GL_DEPTH_TEST);
            glDepthFunc(GL_LEQUAL);
            glDepthMask(true);
            glEnable(GL_NORMALIZE);
            glEnable(GL_TEXTURE_2D);
            glDisable(GL_CULL_FACE);
            glColor4f(1, 1, 1, 1);
            glPushMatrix();
            try {
                glScalef(1, -1, 1);
                RenderHelper.enableStandardItemLighting();
            } finally {
                glPopMatrix();
            }
            camera.apply(centerX(), centerY(), scale);
            return renderer.render(new PreviewRenderer.Context(System.nanoTime() / 1_000_000_000.0));
        } finally {
            glMatrixMode(GL_MODELVIEW);
            glPopMatrix();
            glPopAttrib();
        }
    }

    private void clip(int index, double x, double y, double distance) {
        plane.clear();
        plane.put(x).put(y).put(0).put(distance).flip();
        glClipPlane(index, plane);
        glEnable(index);
    }
}
