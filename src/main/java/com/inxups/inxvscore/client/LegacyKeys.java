package com.inxups.inxvscore.client;

import com.inxups.inxvscore.InxvsCore;
import moddedmite.rustedironcore.api.keybinding.KeybindingV1;
import net.minecraft.Minecraft;

import java.io.IOException;
import java.nio.file.Files;

/** Seed old bindings before GameSettings.loadOptions applies the current names. */
public final class LegacyKeys {
    private LegacyKeys() {}

    public static void restore(KeybindingV1... keys) {
        var mc = Minecraft.getMinecraft();
        if (mc == null || mc.mcDataDir == null) return;
        var file = mc.mcDataDir.toPath().resolve("options.txt");
        if (!Files.isRegularFile(file)) return;
        try (var lines = Files.lines(file)) {
            lines.filter(line -> line.startsWith("key_key.mate.")).forEach(line -> {
                for (var key : keys) {
                    String prefix = "key_" + key.getName().replace("key.inxvscore.", "key.mate.") + ":";
                    if (!line.startsWith(prefix)) continue;
                    try {
                        key.setKey(Integer.parseInt(line.substring(prefix.length())));
                    } catch (NumberFormatException ignored) {
                        // Leave an invalid entry at its default.
                    }
                }
            });
        } catch (IOException | java.io.UncheckedIOException e) {
            InxvsCore.LOGGER.warn("Cannot import legacy key bindings", e);
        }
    }
}
