package com.inxups.inxvscore.client.preview;

import com.inxups.inxvscore.client.blueprint.Blueprint;
import com.inxups.inxvscore.client.blueprint.BlueprintManager;
import net.minecraft.Minecraft;

import java.util.List;

/** Per-widget controls shared by guides and recipe screens. All indices are zero-based except layer counts. */
public final class StructureViewer {
    private final List<StructurePreview> variants;
    private int variant, material, layers;
    private boolean assembled, spread, rotating;

    public StructureViewer(List<StructurePreview> variants) {
        this.variants = List.copyOf(variants);
        if (variants.isEmpty()) throw new IllegalArgumentException("Missing preview");
        int initial = variants.size() / 2;
        for (int i = 0; i < variants.size(); i++) {
            var plan = variants.get(i).blueprint();
            if (plan != null && BlueprintManager.isActive(plan.id())) {
                initial = i;
                break;
            }
        }
        select(initial);
    }

    public StructurePreview preview() { return variants.get(variant); }
    public int variant() { return variant; }
    public int variantCount() { return variants.size(); }
    public int material() { return material; }
    public int materialCount() {
        var plan = preview().blueprint();
        return plan == null ? 1 : plan.materials().size();
    }

    public int layers() { return layers; }
    public boolean assembled() { return assembled; }
    public boolean spread() { return spread; }
    public boolean rotating() { return rotating; }

    public void select(int index) {
        var view = variants.get(index);
        variant = index;
        material = projecting() && BlueprintManager.materialIndex() < materialCount()
                ? BlueprintManager.materialIndex() : 0;
        assembled = assembled && view.hasModel();
        layers = view.layout().height();
        refresh();
    }

    public void assembled(boolean enabled) {
        assembled = enabled && preview().hasModel();
        refresh();
    }

    public void layers(int count) {
        layers = Math.max(1, Math.min(count, preview().layout().height()));
        assembled(false);
    }

    public void stepLayer(int delta) {
        layers((assembled ? preview().layout().height() : layers) + delta);
    }

    public void toggleSpread() {
        if (assembled) layers = preview().layout().height();
        spread = !spread;
        assembled(false);
    }

    public void nextMaterial() {
        if (materialCount() == 1) return;
        material = (material + 1) % materialCount();
        assembled(false);
    }

    private void refresh() {
        rotating = false;
        var view = preview();
        var plan = view.blueprint();
        var layout = plan == null ? view.layout() : plan.materials().get(material).layout();
        view.show(layout, assembled ? layout.height() : layers, !assembled && spread);
    }

    public boolean draw() { return preview().draw(assembled); }

    public boolean click(int x, int y, int button) {
        var viewport = preview().viewport();
        rotating = button == 0 && viewport.contains(x, y);
        if (button == 1 && viewport.contains(x, y)) {
            viewport.zoom(x, y);
            return true;
        }
        return rotating;
    }

    public void drag(int dx, int dy) {
        if (rotating) preview().viewport().camera().rotate(dx, dy);
    }

    public void release() { rotating = false; }

    public boolean canProject() {
        return BlueprintManager.registered() && preview().blueprint() != null;
    }

    public boolean projecting() {
        return canProject() && BlueprintManager.isActive(preview().blueprint().id());
    }

    public void toggleProjection() { toggleProjection(null); }

    /** A custom title lets recipe screens include machine-specific details in the HUD. */
    public void toggleProjection(String title) {
        if (!canProject()) return;
        if (projecting()) {
            BlueprintManager.clear();
            return;
        }
        var plan = preview().blueprint();
        if (title != null) plan = new Blueprint(plan.id(), title, plan.materials(), plan.rules(), plan.clearance());
        BlueprintManager.activate(plan, material);
        Minecraft.getMinecraft().displayGuiScreen(null);
    }
}
