package com.inxups.inxvscore.client.preview;

import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchExpressionEvaluator;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;

import java.io.IOException;
import java.util.Objects;

/** Uses RIC's resource cache. Missing animations use the bind pose. */
public final class ModelPreview implements PreviewRenderer {
    private final Identifier id;
    private BlockbenchAppearance appearance = BlockbenchAppearance.DEFAULT;
    private String animation;
    private double started = Double.NaN;
    private boolean missing;

    public ModelPreview(String path) { this(new Identifier(path)); }

    public ModelPreview(Identifier id) { this.id = Objects.requireNonNull(id); }

    public ModelPreview animation(String name) {
        animation = name;
        started = Double.NaN;
        return this;
    }

    public ModelPreview appearance(BlockbenchAppearance appearance) {
        this.appearance = Objects.requireNonNull(appearance);
        return this;
    }

    @Override
    public boolean render(Context context) {
        if (missing) return false;
        BlockbenchModel model;
        try {
            model = BlockbenchModels.INSTANCE.load(id);
        } catch (IOException e) {
            missing = true;
            return false;
        }
        if (Double.isNaN(started)) started = context.time();
        BlockbenchPose pose = animation != null && model.animations().containsKey(animation)
                ? BlockbenchPose.evaluate(model, animation, context.time() - started, BlockbenchExpressionEvaluator.NUMBERS)
                : model.bindPose();
        BlockbenchModelRenderer.render(model, pose, BlockbenchModels.INSTANCE.textures(model),
                JsonModelRenderType.CUTOUT, 0xF000F0, index -> 0xFFFFFF, appearance);
        return true;
    }
}
