package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.LegacyKeys;
import com.inxups.inxvscore.client.gui.GuiRenderer;
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.IScreenListener;
import moddedmite.rustedironcore.api.event.listener.ITooltipListener;
import moddedmite.rustedironcore.api.keybinding.KeybindingV1;
import net.minecraft.*;
import net.xiaoyu233.fml.api.INamespaced;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

public final class ItemGuide implements ITooltipListener, IScreenListener {
    @FunctionalInterface
    public interface Provider {
        GuideContent describe(ItemStack stack);
    }

    /** Screens with virtual slots can supply an item before the vanilla slot lookup. */
    @FunctionalInterface
    public interface Hover {
        ItemStack guideStack(int x, int y);
    }

    record Registration(String name, Function<ItemStack, String> category, Provider provider) {}

    private static final Map<String, Registration> PROVIDERS = new LinkedHashMap<>();

    private static final long HOLD_NS = 500_000_000L;
    private static KeybindingV1 binding;
    private static Hover emi;
    private static GuiScreen owner;
    private static int itemId, subtype;
    private static long start;
    private static boolean released = true;
    private static GuidePage page;

    private ItemGuide() {}

    /** Register on the client before the RIC keybinding event. Content is requested only on open. */
    public static void register(String namespace, Provider provider) {
        register(namespace, namespace, stack -> I18n.getString("inxvscore.guide.items"), provider);
    }

    /** Return a localized chapter name for each stack. Chapters are scoped to this namespace. */
    public static void register(String namespace, String modName, Function<ItemStack, String> category, Provider provider) {
        Objects.requireNonNull(namespace);
        var registration = new Registration(Objects.requireNonNull(modName),
                Objects.requireNonNull(category), Objects.requireNonNull(provider));
        if (PROVIDERS.putIfAbsent(namespace, registration) != null) {
            throw new IllegalStateException("Guide already registered for " + namespace);
        }
        if (PROVIDERS.size() != 1) return;

        var guide = new ItemGuide();
        Handlers.Tooltip.register(guide);
        Handlers.Screen.register(guide);
        Handlers.Keybinding.register(event -> {
            if (binding == null) {
                binding = new KeybindingV1("key.inxvscore.guide", Keyboard.KEY_G, KeybindingV1.Category.INVENTORY);
                LegacyKeys.restore(binding);
            }
            event.register(binding);
        });
    }

    public static void setEmiHover(Hover hover) { emi = hover; }

    public static String namespace(Item item) {
        if (item == null) return null;
        Object target = item instanceof ItemBlock block ? block.getBlock() : item;
        return target instanceof INamespaced named ? named.getNamespace() : null;
    }

    @Override
    public void onTooltipTail(ItemStack stack, List<String> lines, EntityPlayer player, boolean advanced, Slot slot) {
        if (page == null && binding != null && binding.keyCode != 0 && PROVIDERS.containsKey(namespace(stack.getItem()))) {
            lines.add("§7" + I18n.getStringParams("inxvscore.guide.hold", GameSettings.getKeyDisplayString(binding.keyCode)));
        }
    }

    @Override
    public void onClose(GuiScreen screen) {
        if (owner == screen) reset();
    }

    private static void reset() {
        if (page != null) page.close();
        page = null;
        owner = null;
    }

    private static boolean down() {
        int key = binding == null ? 0 : binding.keyCode;
        if (key < 0) return key >= -100 && key + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(key + 100);
        return key > 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key);
    }

    public static boolean consumeInput(GuiScreen screen) {
        if (page == null || owner != screen) return false;
        Minecraft mc = Minecraft.getMinecraft();
        boolean close = false;
        while (Mouse.next()) {
            if (close) continue;
            int x = Mouse.getEventX() * screen.width / mc.displayWidth;
            int y = screen.height - Mouse.getEventY() * screen.height / mc.displayHeight - 1;
            int button = Mouse.getEventButton();
            boolean pressed = Mouse.getEventButtonState();
            if (pressed && button > 0 && binding.keyCode == button - 100) close = true;
            else close = page.mouse(x, y, button, pressed, Mouse.getEventDWheel());
            // A preview action can close the container and release this page synchronously.
            if (page == null || mc.currentScreen != screen) {
                reset();
                return true;
            }
        }
        while (Keyboard.next()) {
            if (close || !Keyboard.getEventKeyState()) continue;
            int k = Keyboard.getEventKey();
            if (k == Keyboard.KEY_ESCAPE || (k == binding.keyCode && !Keyboard.isRepeatEvent())) close = true;
            else page.key(k);
        }
        if (close) {
            released = !down();
            reset();
        }
        return true;
    }

    private static ItemStack hovered(GuiScreen screen, int x, int y) {
        if (screen instanceof Hover source) {
            ItemStack icon = source.guideStack(x, y);
            if (icon != null) return icon;
        }
        if (screen instanceof GuiContainer container) {
            Slot slot = container.getSlotThatMouseIsOver(x, y);
            if (slot != null) return slot.getStack();
        }
        return emi == null ? null : emi.guideStack(x, y);
    }

    public static void draw() {
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen screen = mc.currentScreen;
        if (PROVIDERS.isEmpty()) return;
        if (owner != null && owner != screen) reset();
        if (screen == null || mc.thePlayer == null) return;
        boolean held = down();
        if (!held) released = true;
        if (page != null) {
            page.draw(mc, screen);
            return;
        }
        if (!held || !released || mc.thePlayer.inventory.getItemStack() != null) {
            owner = null;
            return;
        }
        int x = Mouse.getX() * screen.width / mc.displayWidth;
        int y = screen.height - Mouse.getY() * screen.height / mc.displayHeight - 1;
        update(screen, hovered(screen, x, y), x, y, System.nanoTime());
    }

    static void update(GuiScreen screen, ItemStack stack, int x, int y, long now) {
        if (stack == null || !PROVIDERS.containsKey(namespace(stack.getItem()))) {
            owner = null;
            return;
        }
        if (owner != screen || stack.itemID != itemId || stack.getItemSubtype() != subtype) {
            owner = screen;
            itemId = stack.itemID;
            subtype = stack.getItemSubtype();
            start = now;
        }
        long elapsed = now - start;
        if (elapsed >= HOLD_NS) {
            page = new GuidePage(new GuideCatalog(PROVIDERS, stack), screen);
            released = false;
            return;
        }
        int left = Math.max(2, Math.min(screen.width - 44, x - 21));
        int top = y > screen.height - 18 ? y - 10 : y + 10;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GuiRenderer.drawRoundedRect(left, top, 42, 4, 2, 0xEE15191C);
        GuiRenderer.drawRoundedRect(left + 1, top + 1, 40f * elapsed / HOLD_NS, 2, 1, 0xFF67CCB8);
        GL11.glPopAttrib();
    }
}
