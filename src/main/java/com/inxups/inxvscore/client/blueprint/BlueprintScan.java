package com.inxups.inxvscore.client.blueprint;

import com.inxups.inxvscore.client.preview.StructureCell;
import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.StructureRotation;
import net.minecraft.Block;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.RaycastCollision;
import net.minecraft.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One scan per client tick, shared by the HUD and both world rendering passes. */
final class BlueprintScan {
    record Material(Block block, int metadata) {
        String name() {
            return Item.getItem(block) == null ? block.getLocalizedName()
                    : new ItemStack(block, 1, metadata).getDisplayName();
        }
    }

    // Only an obstructed clearance has no cell.
    record Target(BlockPos pos, StructureCell cell, int layer, boolean occupied) {
        boolean visible(int selected) {
            return selected < 0 || (occupied ? layer <= selected : layer == selected);
        }
    }

    record Marker(BlockPos pos, boolean placed) {}

    final List<Target> targets = new ArrayList<>();
    final List<Marker> markers = new ArrayList<>();
    final Map<Material, Integer> missing = new LinkedHashMap<>();
    int placed, wrong, blockedAir, firstIncomplete;
    Blueprint.Status status;
    Target hovered;
    boolean complete;

    static BlockPos position(BlockPos anchor, StructureRotation rotation, int x, int y, int z) {
        BlockPos delta = rotation.rotate(x, y, z);
        return new BlockPos(anchor.x() + delta.x(), anchor.y() + delta.y(), anchor.z() + delta.z());
    }

    static boolean loaded(World world, BlockPos pos) {
        return pos.y() >= 0 && pos.y() < 256 && world.blockExists(pos.x(), pos.y(), pos.z());
    }

    private static int blockId(World world, BlockPos pos) {
        return loaded(world, pos) ? world.getBlockId(pos.x(), pos.y(), pos.z()) : -1;
    }

    void update(Blueprint plan, World world, BlockPos anchor, StructureRotation rotation, int material) {
        targets.clear();
        markers.clear();
        missing.clear();
        hovered = null;
        placed = wrong = blockedAir = 0;
        var layout = plan.materials().get(material).layout();
        var rules = plan.rules();
        var inspector = rules.inspector();
        firstIncomplete = layout.height();
        for (var cell : layout.cells()) {
            BlockPos pos = position(anchor, rotation, cell.x() - layout.anchorX(),
                    cell.y() - layout.anchorY(), cell.z() - layout.anchorZ());
            int id = blockId(world, pos);
            int metadata = id > 0 ? world.getBlockMetadata(pos.x(), pos.y(), pos.z()) : 0;
            if (id > 0 && rules.matches(cell, id, metadata)) {
                placed++;
                if (inspector != null) inspector.matched(cell, Block.blocksList[id], metadata);
                continue;
            }
            firstIncomplete = Math.min(firstIncomplete, cell.y());
            missing.merge(new Material(cell.block(), cell.metadata()), 1, Integer::sum);
            if (id > 0) wrong++;
            if (id >= 0) targets.add(new Target(pos, cell, cell.y(), id > 0));
        }
        for (var offset : plan.clearance()) {
            var pos = position(anchor, rotation, offset.x(), offset.y(), offset.z());
            int id = blockId(world, pos);
            if (id == 0) continue;
            int layer = Math.max(0, Math.min(layout.height() - 1, offset.y() + layout.anchorY()));
            firstIncomplete = Math.min(firstIncomplete, layer);
            if (id > 0) {
                blockedAir++;
                targets.add(new Target(pos, null, layer, true));
            }
        }
        status = inspector == null ? null : inspector.finish((offset, expected) -> {
            var pos = position(anchor, rotation, offset.x(), offset.y(), offset.z());
            int id = blockId(world, pos);
            if (id < 0) return false;
            boolean matched = id == expected.blockID;
            markers.add(new Marker(pos, matched));
            return matched;
        });
        complete = firstIncomplete == layout.height();
        if (complete) firstIncomplete--;
    }

    void pick(RaycastCollision hit, int layer) {
        if (hit == null || !hit.isBlock()) return;
        for (var target : targets) {
            if (!target.visible(layer)) continue;
            var p = target.pos();
            if (target.occupied()) {
                if (p.x() == hit.block_hit_x && p.y() == hit.block_hit_y && p.z() == hit.block_hit_z) {
                    hovered = target;
                    return;
                }
            } else if (p.x() == hit.neighbor_block_x && p.y() == hit.neighbor_block_y && p.z() == hit.neighbor_block_z) {
                hovered = target;
            }
        }
    }
}
