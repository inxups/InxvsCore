package com.inxups.inxvscore.client.preview;

/** Render on the client thread. Return false to fall back to the structure's blocks. */
@FunctionalInterface
public interface PreviewRenderer {
    /** Monotonic animation time in seconds, shared by all parts in this draw call. */
    record Context(double time) {}

    boolean render(Context context);
}
