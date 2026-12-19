package com.inxups.inxvscore.client.blueprint;

import com.inxups.inxvscore.client.preview.StructureCell;
import com.inxups.inxvscore.client.preview.StructureLayout;
import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.StructureRotation;
import net.minecraft.Block;
import net.minecraft.ResourceLocation;
import net.minecraft.World;

import java.util.List;
import java.util.Objects;

/** Each material choice supplies a resolved layout in the same coordinate system. */
public record Blueprint(ResourceLocation id, String title, List<Material> materials, Rules rules,
                        List<BlockPos> clearance) {
    public record Material(String label, StructureLayout layout) {
        public Material {
            Objects.requireNonNull(label);
            if (layout.cells().isEmpty()) throw new IllegalArgumentException("Blueprint has no blocks");
        }
    }

    public record Status(String text, boolean valid) {}

    public Blueprint(ResourceLocation id, String title, StructureLayout layout) {
        this(id, title, List.of(new Material("", layout)), new Rules() {}, List.of());
    }

    public Blueprint {
        Objects.requireNonNull(id);
        Objects.requireNonNull(title);
        Objects.requireNonNull(rules);
        materials = List.copyOf(materials);
        clearance = List.copyOf(clearance);
        if (materials.isEmpty()) throw new IllegalArgumentException("Missing material layout");
        var base = materials.get(0).layout();
        for (var material : materials) {
            var layout = material.layout();
            if (layout.width() != base.width() || layout.height() != base.height() || layout.depth() != base.depth()
                    || layout.anchorX() != base.anchorX() || layout.anchorY() != base.anchorY()
                    || layout.anchorZ() != base.anchorZ()) {
                throw new IllegalArgumentException("Material layouts must share dimensions and anchor");
            }
        }
    }

    public StructureLayout layout() { return materials.get(0).layout(); }

    /** Optional per-scan accumulator. Only loaded, matching cells are reported. */
    public interface Inspector {
        default void matched(StructureCell cell, Block actual, int metadata) {}
        Status finish(Markers markers);
    }

    @FunctionalInterface
    public interface Markers {
        /** Draw a marker relative to the anchor and report whether the expected block is present. */
        boolean check(BlockPos offset, Block expected);
    }

    public boolean isAnchor(StructureCell cell) {
        return cell.x() == layout().anchorX() && cell.y() == layout().anchorY() && cell.z() == layout().anchorZ();
    }

    /** Optional machine-specific behavior. Never change world state from a projection. */
    public interface Rules {
        default boolean rotatable() { return true; }
        default StructureRotation snappedRotation(int metadata, StructureRotation aimed) { return aimed; }

        default boolean matches(StructureCell cell, int id, int metadata) {
            return id == cell.block().blockID && metadata == cell.metadata();
        }

        /** Called while locked with a loaded anchor. The default requires all blocks and clearances. */
        default boolean formed(World world, BlockPos anchor, boolean complete) { return complete; }

        default Inspector inspector() { return null; }
        default boolean highlight(StructureCell cell) { return false; }
        default String placementSuffix(StructureCell cell) { return ""; }

        /** Apply a local transform before drawing the block geometry. */
        default void transform(StructureCell cell) {}
    }
}
