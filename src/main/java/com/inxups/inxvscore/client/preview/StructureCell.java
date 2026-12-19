package com.inxups.inxvscore.client.preview;

import net.minecraft.Block;

import java.util.Objects;

/** Absolute grid coordinates, with (0,0,0) at the bottom corner. */
public record StructureCell(int x, int y, int z, char symbol, Block block, int metadata,
                            boolean visibleWhenAssembled) {
    public StructureCell {
        Objects.requireNonNull(block, "block");
    }
}
