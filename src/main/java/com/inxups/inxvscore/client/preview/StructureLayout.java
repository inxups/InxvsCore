package com.inxups.inxvscore.client.preview;

import net.minecraft.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Immutable structure. An assembled renderer draws at the anchor block's local origin. */
public record StructureLayout(int width, int height, int depth, int anchorX, int anchorY, int anchorZ,
                              List<StructureCell> cells) {
    public StructureLayout {
        cells = List.copyOf(cells);
        if (anchorX < 0 || anchorX >= width || anchorY < 0 || anchorY >= height || anchorZ < 0 || anchorZ >= depth) {
            throw new IllegalArgumentException("Anchor outside structure");
        }
        for (var cell : cells) {
            if (cell.x() < 0 || cell.x() >= width || cell.y() < 0 || cell.y() >= height
                    || cell.z() < 0 || cell.z() >= depth) {
                throw new IllegalArgumentException("Cell outside structure: " + cell);
            }
        }
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private record Material(Block block, int metadata) {}
        private final List<List<String>> layers = new ArrayList<>();
        private final Map<Character, Material> materials = new HashMap<>();
        private Character controller;

        /** Bottom to top. Each row runs along +X, each successive row along +Z. Spaces are empty. */
        public Builder layer(String... rows) {
            if (rows.length == 0 || rows[0].isEmpty()) throw new IllegalArgumentException("Empty layer");
            if (!layers.isEmpty() && rows.length != layers.get(0).size()) {
                throw new IllegalArgumentException("Layers must have the same depth");
            }
            int width = layers.isEmpty() ? rows[0].length() : layers.get(0).get(0).length();
            for (String row : rows) {
                if (row.length() != width) throw new IllegalArgumentException("Rows must have the same width");
            }
            layers.add(List.of(rows));
            return this;
        }

        public Builder block(char symbol, Block block) { return block(symbol, block, 0); }

        public Builder block(char symbol, Block block, int metadata) {
            if (symbol == ' ' || materials.putIfAbsent(symbol, new Material(Objects.requireNonNull(block), metadata)) != null) {
                throw new IllegalArgumentException("Reserved or duplicate symbol: " + symbol);
            }
            return this;
        }

        public Builder controller(char symbol, Block block) {
            if (controller != null) throw new IllegalArgumentException("Only one controller is allowed");
            block(symbol, block);
            controller = symbol;
            return this;
        }

        public StructureLayout build() {
            if (layers.isEmpty()) throw new IllegalArgumentException("Missing layers");
            var cells = new ArrayList<StructureCell>();
            StructureCell anchor = null;
            int width = layers.get(0).get(0).length(), depth = layers.get(0).size();
            for (int y = 0; y < layers.size(); y++) {
                for (int z = 0; z < depth; z++) {
                    String row = layers.get(y).get(z);
                    for (int x = 0; x < width; x++) {
                        char symbol = row.charAt(x);
                        if (symbol == ' ') continue;
                        Material material = materials.get(symbol);
                        if (material == null) throw new IllegalArgumentException("Unmapped symbol: " + symbol);
                        var cell = new StructureCell(x, y, z, symbol, material.block(), material.metadata(), false);
                        cells.add(cell);
                        if (controller != null && symbol == controller) {
                            if (anchor != null) throw new IllegalArgumentException("Repeated controller");
                            anchor = cell;
                        }
                    }
                }
            }
            if (controller != null && anchor == null) throw new IllegalArgumentException("Missing controller");
            return new StructureLayout(width, layers.size(), depth, anchor == null ? 0 : anchor.x(),
                    anchor == null ? 0 : anchor.y(), anchor == null ? 0 : anchor.z(), cells);
        }
    }
}
