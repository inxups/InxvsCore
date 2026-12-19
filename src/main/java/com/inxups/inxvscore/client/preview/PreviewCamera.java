package com.inxups.inxvscore.client.preview;

import net.minecraft.Vec3;

import static org.lwjgl.opengl.GL11.*;

/** Orthographic camera. Rotation and picking use the same yaw and pitch. */
public final class PreviewCamera {
    private float yaw = 145, pitch = 28;
    private float offsetX, offsetY;
    private boolean zoomed;

    public void angles(float yaw, float pitch) {
        this.yaw = yaw % 360;
        this.pitch = Math.max(-90, Math.min(90, pitch));
    }

    public void rotate(int dx, int dy) {
        angles(yaw + dx * 2, pitch + dy * 2);
    }

    public void resetZoom() {
        zoomed = false;
        offsetX = offsetY = 0;
    }

    void zoom(float dx, float dy) {
        if (zoomed) resetZoom();
        else {
            zoomed = true;
            offsetX = dx;
            offsetY = dy;
        }
    }

    void apply(float centerX, float centerY, float scale) {
        glTranslatef(centerX + offsetX, centerY + offsetY, 180);
        glScalef(scale, -scale, scale);
        glRotatef(pitch, 1, 0, 0);
        glRotatef(yaw, 0, 1, 0);
    }

    float magnification() { return zoomed ? 2 : 1; }

    Vec3 unproject(float dx, float dy, float scale, double z, double cx, double cy, double cz) {
        double x = (dx - offsetX) / scale, y = (offsetY - dy) / scale;
        double p = Math.toRadians(pitch), a = Math.toRadians(yaw);
        double tiltedZ = Math.cos(p) * z - Math.sin(p) * y;
        return Vec3.createVectorHelper(Math.cos(a) * x - Math.sin(a) * tiltedZ + cx,
                Math.cos(p) * y + Math.sin(p) * z + cy,
                Math.sin(a) * x + Math.cos(a) * tiltedZ + cz);
    }
}
