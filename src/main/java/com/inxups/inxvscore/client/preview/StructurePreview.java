package com.inxups.inxvscore.client.preview;

import com.inxups.inxvscore.client.blueprint.Blueprint;
import net.minecraft.AABBIntercept;
import net.minecraft.AxisAlignedBB;
import net.minecraft.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.lwjgl.opengl.GL11.*;

/** Mutable view of an immutable layout. Create one per open GUI or widget. */
public final class StructurePreview {
    private record Cell(StructureCell part, float y, AxisAlignedBB volume) {}

    private final PreviewViewport viewport = new PreviewViewport();
    private StructureLayout layout;
    private final List<Cell> cells = new ArrayList<>();
    private PreviewRenderer renderer;
    private Blueprint blueprint;
    private final BlockGeometry geometry = new BlockGeometry();
    private double modelDiameter, diameter;
    private float halfHeight;

    public StructurePreview(StructureLayout layout) {
        this.layout = Objects.requireNonNull(layout);
        show(layout.height(), false);
    }

    public StructurePreview(Blueprint blueprint) {
        this(blueprint.layout());
        this.blueprint = blueprint;
    }

    public Blueprint blueprint() { return blueprint; }
    public StructureLayout layout() { return layout; }
    public PreviewViewport viewport() { return viewport; }
    public boolean hasModel() { return renderer != null; }

    /** The callback receives the controller origin and may decline to draw by returning false. */
    public StructurePreview renderer(PreviewRenderer renderer) {
        this.renderer = Objects.requireNonNull(renderer);
        return this;
    }

    public StructurePreview modelDiameter(double diameter) {
        if (!(diameter > 0) || !Double.isFinite(diameter)) throw new IllegalArgumentException("Invalid diameter");
        modelDiameter = diameter;
        return this;
    }

    /** Show the bottom count layers. Rendering and picking share the same separated positions. */
    public void show(int count, boolean separated) {
        show(layout, count, separated);
    }

    void show(StructureLayout layout, int count, boolean separated) {
        if (count < 1 || count > layout.height()) throw new IllegalArgumentException("Invalid layer count");
        this.layout = layout;
        float step = separated ? 1.65F : 1;
        halfHeight = (1 + (count - 1) * step) / 2;
        diameter = Math.hypot(Math.hypot(layout.width(), layout.depth()), 2 * halfHeight);
        cells.clear();
        for (var part : layout.cells()) {
            if (part.y() >= count) continue;
            int x = part.x(), z = part.z();
            float y = part.y() * step;
            cells.add(new Cell(part, y, AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1)));
        }
        viewport.camera().resetZoom();
    }

    /** Returns true when a model was drawn, false when displaying the constituent blocks. */
    public boolean draw(boolean assembled) {
        boolean model = assembled && hasModel();
        return viewport.draw(model && modelDiameter > 0 ? modelDiameter : diameter, context -> {
            glTranslatef(-layout.width() * 0.5F, -halfHeight, -layout.depth() * 0.5F);
            boolean formed = model && drawModel(context);
            for (Cell cell : cells) {
                if (formed && !cell.part.visibleWhenAssembled()) continue;
                glPushMatrix();
                try {
                    glTranslatef(cell.part.x(), cell.y, cell.part.z());
                    geometry.draw(cell.part);
                } finally {
                    glPopMatrix();
                }
            }
            return formed;
        });
    }

    private boolean drawModel(PreviewRenderer.Context context) {
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushMatrix();
        try {
            glTranslatef(layout.anchorX(), layout.anchorY(), layout.anchorZ());
            return renderer.render(context);
        } finally {
            glMatrixMode(GL_MODELVIEW);
            glPopMatrix();
            glPopAttrib();
        }
    }

    /** Nearest visible grid cell in build mode, in the same local GUI coordinates as bounds(). */
    public StructureCell pick(int mouseX, int mouseY) {
        double cx = layout.width() * 0.5, cz = layout.depth() * 0.5;
        Vec3 near = viewport.unproject(mouseX, mouseY, diameter, cx, halfHeight, cz);
        if (near == null) return null;
        Vec3 far = viewport.unproject(mouseX, mouseY, -diameter, cx, halfHeight, cz);
        StructureCell hovered = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Cell cell : cells) {
            AABBIntercept hit = cell.volume.calculateIntercept(null, near, far);
            if (hit == null) continue;
            double distance = near.distanceTo(hit.position_hit);
            if (distance < closest) {
                closest = distance;
                hovered = cell.part;
            }
        }
        return hovered;
    }
}
