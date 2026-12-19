package com.inxups.inxvscore.client.preview;

import com.inxups.inxvscore.client.blueprint.Blueprint;
import com.inxups.inxvscore.client.blueprint.BlueprintManager;
import com.inxups.inxvscore.client.font.GuiFont;
import com.inxups.inxvscore.client.gui.GuiRenderer;
import com.inxups.inxvscore.client.gui.GuiTheme;
import com.inxups.inxvscore.client.guide.GuideContent;
import net.minecraft.I18n;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.Minecraft;

import java.util.List;

/** Guide controls for a single structure or a group of selectable variants. */
public final class GuideStructurePreview implements GuideContent.Preview {
    private final List<StructurePreview> variants;
    private final StructureViewer viewer;
    private int controlsX, controlsY;
    private String materialLabel = tr("alternate");
    private ModelPreview model;

    public GuideStructurePreview(StructureLayout layout) {
        this(List.of(new StructurePreview(layout)));
    }

    public GuideStructurePreview(Blueprint blueprint) {
        this(List.of(new StructurePreview(blueprint)));
    }

    public GuideStructurePreview(List<StructurePreview> variants) {
        this.variants = List.copyOf(variants);
        viewer = new StructureViewer(this.variants);
    }

    public GuideStructurePreview materialLabel(String label) {
        materialLabel = label;
        return this;
    }

    public GuideStructurePreview model(String path) {
        return renderer(new ModelPreview(path));
    }

    public GuideStructurePreview animation(String name) {
        if (model == null) throw new IllegalStateException("Call model(path) before animation(name)");
        model.animation(name);
        return this;
    }

    public GuideStructurePreview renderer(PreviewRenderer renderer) {
        model = renderer instanceof ModelPreview asset ? asset : null;
        for (var view : variants) view.renderer(renderer);
        return this;
    }

    private static String tr(String key) { return I18n.getString("inxvscore.preview." + key); }

    @Override
    public int minimumHeight() {
        return BlueprintManager.registered() && variants.stream().anyMatch(v -> v.blueprint() != null) ? 118 : 95;
    }

    private int projectY() {
        return viewer.materialCount() > 1 || variants.size() > 1 ? 92 : viewer.preview().layout().height() > 1 ? 71 : 50;
    }

    @Override
    public void draw(GuiFont font, int width, int height, int mouseX, int mouseY) {
        controlsX = width - 94;
        var preview = viewer.preview();
        var plan = preview.layout();
        boolean assembled = viewer.assembled();
        boolean hasMaterialChoices = viewer.materialCount() > 1;
        controlsY = (height - projectY() - (viewer.canProject() ? 18 : 0)) / 2;
        preview.viewport().bounds(2, 1, controlsX - 6, height - 15);
        boolean showingModel = viewer.draw();
        String caption = tr("camera");
        if (font.getStringWidth(caption) > controlsX - 6) caption = tr("rotate");
        if (!showingModel && preview.viewport().contains(mouseX, mouseY)) {
            var part = preview.pick(mouseX, mouseY);
            if (part != null) {
                var block = part.block();
                caption = Item.getItem(block) == null ? block.getLocalizedName()
                        : new ItemStack(block, 1, part.metadata()).getDisplayName();
            }
        }
        if (font.getStringWidth(caption) > controlsX - 6) {
            int end = caption.length();
            while (end > 0 && font.getStringWidth(caption.substring(0, end) + "...") > controlsX - 6) end--;
            caption = caption.substring(0, end) + "...";
        }
        centered(font, caption, controlsX / 2 - 2, height - 12, GuiTheme.TEXT_MUTED);

        GuiRenderer.drawRoundedRect(controlsX - 4, 8, 1, height - 16, 0, GuiTheme.DIVIDER);
        int x = mouseX - controlsX, y = mouseY - controlsY;
        button(font, x, y, 0, 0, preview.hasModel() ? 41 : 85, tr("build"), !assembled);
        if (preview.hasModel()) button(font, x, y, 44, 0, 41, tr("model"), assembled);
        centered(font, plan.width() + " × " + plan.depth() + " × " + plan.height(),
                controlsX + 42, controlsY + 23, 0x75D5BF);
        centered(font, tr("axes"), controlsX + 42, controlsY + 35, GuiTheme.TEXT_MUTED);
        if (plan.height() > 1) {
            button(font, x, y, 0, 50, 17, "-", false);
            button(font, x, y, 20, 50, 45, (assembled ? plan.height() : viewer.layers()) + " / " + plan.height(), !assembled && viewer.spread());
            button(font, x, y, 68, 50, 17, "+", false);
        }
        if (variants.size() > 1) {
            String label = hasMaterialChoices ? (viewer.variant() + 1) + " / " + variants.size() : tr("variant");
            button(font, x, y, 0, 71, hasMaterialChoices ? 41 : 85, label, false);
        }
        if (hasMaterialChoices) {
            boolean split = variants.size() > 1;
            String label = viewer.materialCount() > 2 ? (viewer.material() + 1) + " / " + viewer.materialCount()
                    : split ? tr("alternate") : materialLabel;
            button(font, x, y, split ? 44 : 0, 71, split ? 41 : 85, label, viewer.material() != 0);
        }
        if (viewer.canProject()) {
            boolean active = viewer.projecting();
            button(font, x, y, 0, projectY(), 85, tr(active ? "cancel" : "project"), active);
        }
    }

    private void button(GuiFont font, int mx, int my, int x, int y, int width, String label, boolean active) {
        boolean hover = mx >= x && mx < x + width && my >= y && my < y + 17;
        GuiRenderer.drawButton(Minecraft.getMinecraft(), controlsX + x, controlsY + y, width, 17, hover, active);
        centered(font, label, controlsX + x + width / 2, controlsY + y + 5,
                active ? 0x75D5BF : GuiTheme.TEXT_PRIMARY);
    }

    private static void centered(GuiFont font, String label, int x, int y, int color) {
        font.drawString(label, x - font.getStringWidth(label) / 2, y, color);
    }

    @Override
    public void click(int x, int y, int button) {
        if (viewer.click(x, y, button)) return;
        x -= controlsX;
        y -= controlsY;
        if (button != 0 || x < 0 || x >= 85) return;
        int height = viewer.preview().layout().height();
        if (viewer.canProject() && y >= projectY() && y < projectY() + 17) {
            viewer.toggleProjection();
        } else if (y >= 0 && y < 17 && (x < 41 || x >= 44)) {
            viewer.assembled(x >= 44);
        } else if (height > 1 && y >= 50 && y < 67) {
            if (x < 17) viewer.stepLayer(-1);
            else if (x >= 68) viewer.stepLayer(1);
            else if (x >= 20 && x < 65) viewer.toggleSpread();
        } else if (y >= 71 && y < 88) {
            if (variants.size() > 1 && (viewer.materialCount() == 1 || x < 41)) {
                viewer.select((viewer.variant() + 1) % variants.size());
            } else if (variants.size() == 1 || x >= 44) {
                viewer.nextMaterial();
            }
        }
    }

    @Override
    public void drag(int dx, int dy) {
        viewer.drag(dx, dy);
    }
}
