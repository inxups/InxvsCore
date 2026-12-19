package com.inxups.inxvscore.client.blueprint;

import com.inxups.inxvscore.InxvsCore;
import com.inxups.inxvscore.client.LegacyKeys;
import com.inxups.inxvscore.client.preview.StructureCell;
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.ITickListener;
import moddedmite.rustedironcore.api.keybinding.KeybindingV1;
import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.StructureRotation;
import net.minecraft.EnumFace;
import net.minecraft.MathHelper;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;
import net.minecraft.World;
import org.lwjgl.input.Keyboard;

/** One active client projection shared by all guide, EMI and custom GUI entry points. */
public final class BlueprintManager implements ITickListener {
    public enum LayerMode { ALL, AUTO, SINGLE }

    private static boolean registered;
    static KeybindingV1 keyLock, keyRotate, keyLayerUp, keyLayerDown;
    private static Blueprint active;
    private static StructureCell controller;
    private static boolean locked, snapped;
    private static int material;
    private static BlockPos anchor;
    private static int dimension;
    private static StructureRotation rotation = StructureRotation.NONE;
    private static int manualRotationSteps;
    private static LayerMode layerMode = LayerMode.ALL;
    private static int selectedLayer, formedTicks;
    static BlueprintScan scan;

    private BlueprintManager() {}

    public static void register() {
        if (registered) return;
        registered = true;
        Handlers.Keybinding.register(event -> {
            if (keyLock == null) {
                var category = event.registerCategory(new ResourceLocation(InxvsCore.MOD_ID, "blueprint"));
                keyLock = new KeybindingV1("key.inxvscore.blueprint.lock", Keyboard.KEY_V, category);
                keyRotate = new KeybindingV1("key.inxvscore.blueprint.rotate", Keyboard.KEY_H, category);
                keyLayerUp = new KeybindingV1("key.inxvscore.blueprint.layer_up", Keyboard.KEY_RBRACKET, category);
                keyLayerDown = new KeybindingV1("key.inxvscore.blueprint.layer_down", Keyboard.KEY_LBRACKET, category);
                LegacyKeys.restore(keyLock, keyRotate, keyLayerUp, keyLayerDown);
            }
            event.register(keyLock);
            event.register(keyRotate);
            event.register(keyLayerUp);
            event.register(keyLayerDown);
        });
        Handlers.Tick.register(new BlueprintManager());
    }

    public static boolean isActive(ResourceLocation id) { return active != null && active.id().equals(id); }
    public static Blueprint active() { return active; }
    public static boolean isLocked() { return locked; }
    public static boolean isSnappedToController() { return snapped; }
    public static boolean isFormed() { return formedTicks > 0; }
    public static int materialIndex() { return material; }
    public static boolean hasMaterialChoices() { return active != null && active.materials().size() > 1; }
    public static boolean registered() { return registered; }
    public static BlockPos anchor() { return anchor; }
    public static StructureRotation rotation() { return rotation; }
    public static LayerMode layerMode() { return layerMode; }
    public static int totalParts() { return active == null ? 0 : active.materials().get(material).layout().cells().size(); }
    public static int placedParts() { return scan == null ? 0 : isFormed() ? totalParts() : scan.placed; }
    public static int wrongParts() { return scan == null || isFormed() ? 0 : scan.wrong; }
    public static int blockedAir() { return scan == null || isFormed() ? 0 : scan.blockedAir; }

    static boolean visible(World world) {
        return anchor != null && world != null && dimension == world.provider.dimensionId;
    }

    public static int effectiveVisibleLayer() {
        return switch (layerMode) {
            case ALL -> -1;
            case AUTO -> scan.firstIncomplete;
            case SINGLE -> selectedLayer;
        };
    }

    public static void activate(Blueprint blueprint) { activate(blueprint, 0); }

    public static void activate(Blueprint blueprint, int index) {
        if (!registered) throw new IllegalStateException("Register blueprints during client initialization");
        java.util.Objects.checkIndex(index, blueprint.materials().size());
        clear();
        active = blueprint;
        selectMaterial(index);
        scan = new BlueprintScan();
    }

    private static void selectMaterial(int index) {
        material = index;
        var layout = active.materials().get(index).layout();
        controller = layout.cells().stream().filter(active::isAnchor).findFirst().orElse(null);
        formedTicks = 0;
    }

    public static void clear() {
        active = null;
        controller = null;
        scan = null;
        anchor = null;
        locked = snapped = false;
        material = 0;
        manualRotationSteps = selectedLayer = formedTicks = 0;
        rotation = StructureRotation.NONE;
        layerMode = LayerMode.ALL;
    }

    @Override
    public void onRenderTick(float partialTick) {
        if (active != null) BlueprintHud.render();
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (active == null || mc.currentScreen != null) {
            drain(keyLock);
            drain(keyRotate);
            drain(keyLayerUp);
            drain(keyLayerDown);
        }
        if (active == null) return;
        World world = mc.theWorld;
        if (world == null || mc.thePlayer == null || (anchor != null && !visible(world))) {
            clear();
            return;
        }
        if (anchor == null) updateAim(mc);
        if (mc.currentScreen == null) handleKeybindings(mc);
        if (active == null) return;
        if (!locked) updateAim(mc);
        scan.update(active, world, anchor, rotation, material);
        if (locked && BlueprintScan.loaded(world, anchor) && active.rules().formed(world, anchor, scan.complete)) {
            formedTicks++;
            if (formedTicks == 1 && mc.sndManager != null) mc.sndManager.playSoundFX("random.orb", 0.6F, 1.1F);
            if (formedTicks >= 25) clear();
        } else {
            formedTicks = 0;
            scan.pick(mc.objectMouseOver, effectiveVisibleLayer());
        }
    }

    private static void drain(KeybindingV1 key) {
        if (key == null) return;
        while (key.consumeClick()) {
            // Discard stale clicks while inactive or inside a GUI screen.
        }
    }

    private static void handleKeybindings(Minecraft mc) {
        boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)
                || mc.thePlayer.isSneaking();
        if (keyLock != null && keyLock.consumeClick()) {
            playClick(mc);
            if (shift) {
                clear();
                return;
            }
            locked = !locked;
            if (!locked) layerMode = LayerMode.ALL;
            else if (active.layout().height() > 1 && layerMode == LayerMode.ALL) layerMode = LayerMode.AUTO;
        }
        if (keyRotate != null && keyRotate.consumeClick()) {
            if (shift && hasMaterialChoices()) selectMaterial((material + 1) % active.materials().size());
            else if (active.rules().rotatable()) {
                if (locked) rotation = rotation.then(StructureRotation.CLOCKWISE_90);
                else manualRotationSteps = (manualRotationSteps + 1) & 3;
            }
            playClick(mc);
        }
        if (keyLayerUp != null && keyLayerUp.consumeClick()) changeLayer(mc, 1, shift);
        if (keyLayerDown != null && keyLayerDown.consumeClick()) changeLayer(mc, -1, shift);
    }

    private static void changeLayer(Minecraft mc, int delta, boolean shift) {
        if (shift) {
            if (layerMode == LayerMode.SINGLE) layerMode = delta > 0 ? LayerMode.AUTO : LayerMode.ALL;
            else layerMode = layerMode == LayerMode.AUTO ? LayerMode.ALL : LayerMode.AUTO;
        } else {
            selectedLayer = layerMode == LayerMode.SINGLE
                    ? Math.floorMod(selectedLayer + delta, active.layout().height()) : scan.firstIncomplete;
            layerMode = LayerMode.SINGLE;
        }
        playClick(mc);
    }

    private static void playClick(Minecraft mc) {
        if (mc.sndManager != null) mc.sndManager.playSoundFX("random.click", 1.0F, 1.0F);
    }

    private static void updateAim(Minecraft mc) {
        dimension = mc.theWorld.provider.dimensionId;
        snapped = false;
        rotation = StructureRotation.NONE;
        if (active.rules().rotatable()) {
            EnumFace facing = EnumFace.valueOf(mc.thePlayer.getDirectionFromYaw().name()).getOpposite();
            rotation = StructureRotation.fromHorizontalFace(facing).then(StructureRotation.values()[manualRotationSteps]);
        }
        int base = active.layout().anchorY();
        var hit = mc.objectMouseOver;
        if (hit != null && hit.isBlock()) {
            int x = hit.block_hit_x, y = hit.block_hit_y, z = hit.block_hit_z;
            if (controller != null && mc.theWorld.getBlockId(x, y, z) == controller.block().blockID) {
                anchor = new BlockPos(x, y, z);
                snapped = true;
                rotation = active.rules().snappedRotation(mc.theWorld.getBlockMetadata(x, y, z), rotation);
            } else {
                anchor = new BlockPos(hit.neighbor_block_x, hit.neighbor_block_y + base, hit.neighbor_block_z);
            }
        } else {
            var look = mc.thePlayer.getLookVec();
            anchor = new BlockPos(MathHelper.floor_double(mc.thePlayer.posX + look.xCoord * 5),
                    MathHelper.floor_double(mc.thePlayer.posY + 1.5 + look.yCoord * 5) + base,
                    MathHelper.floor_double(mc.thePlayer.posZ + look.zCoord * 5));
        }
    }
}
