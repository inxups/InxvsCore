package com.inxups.inxvscore.client.blueprint;

import com.inxups.inxvscore.client.gui.GuiRenderer;
import com.inxups.inxvscore.client.gui.GuiTheme;
import moddedmite.rustedironcore.api.keybinding.KeybindingV1;
import net.minecraft.FontRenderer;
import net.minecraft.GameSettings;
import net.minecraft.I18n;
import net.minecraft.Minecraft;
import net.minecraft.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

final class BlueprintHud {
    private static final int MARGIN = 8;
    private static final int PAD_X = 8;
    private static final int PAD_Y = 7;

    private static final int STATUS_FORMED = 0x52D88A;
    private static final int STATUS_LOCKED = 0x4CD6C8;
    private static final int STATUS_SNAPPED = 0x68E3B5;
    private static final int STATUS_AIMING = 0xF2BA54;

    private static final int HINT_PLACE = 0x5CE1E6;
    private static final int HINT_ERROR = 0xFF6B6B;

    private BlueprintHud() {
    }

    static void render() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!BlueprintManager.visible(mc.theWorld) || mc.thePlayer == null
                || mc.currentScreen != null || !Minecraft.isGuiEnabled()) return;
        Blueprint blueprint = BlueprintManager.active();
        var scan = BlueprintManager.scan;
        FontRenderer fr = mc.fontRenderer;
        ScaledResolution sr = new ScaledResolution(mc.gameSettings, mc.displayWidth, mc.displayHeight);

        String title = blueprint.title();
        String statusText;
        int statusColor;
        if (BlueprintManager.isFormed()) {
            statusText = I18n.getString("inxvscore.blueprint.status.formed");
            statusColor = STATUS_FORMED;
        } else if (BlueprintManager.isLocked()) {
            statusText = I18n.getString("inxvscore.blueprint.status.locked");
            statusColor = STATUS_LOCKED;
        } else if (BlueprintManager.isSnappedToController()) {
            statusText = I18n.getString("inxvscore.blueprint.status.snapped");
            statusColor = STATUS_SNAPPED;
        } else {
            statusText = I18n.getString("inxvscore.blueprint.status.aiming");
            statusColor = STATUS_AIMING;
        }

        int total = Math.max(1, BlueprintManager.totalParts());
        int placed = Math.min(total, BlueprintManager.placedParts());
        int pct = (placed * 100) / total;
        int issues = BlueprintManager.wrongParts() + BlueprintManager.blockedAir();

        String progressText = I18n.getStringParams("inxvscore.blueprint.progress", placed, total, pct);
        String issuesText = issues > 0 ? I18n.getStringParams("inxvscore.blueprint.issues", issues) : "";

        int visLayer = BlueprintManager.effectiveVisibleLayer();
        String layerText = switch (BlueprintManager.layerMode()) {
            case ALL -> I18n.getStringParams("inxvscore.blueprint.layer.all", blueprint.layout().height());
            case AUTO -> I18n.getStringParams("inxvscore.blueprint.layer.auto", visLayer + 1, blueprint.layout().height());
            case SINGLE -> I18n.getStringParams("inxvscore.blueprint.layer.single", visLayer + 1, blueprint.layout().height());
        };
        if (BlueprintManager.hasMaterialChoices()) {
            String label = blueprint.materials().get(BlueprintManager.materialIndex()).label();
            if (!label.isEmpty()) layerText += " · " + label;
        }

        String detail = scan.status == null ? null : scan.status.text();
        int detailColor = scan.status != null && scan.status.valid() ? STATUS_FORMED : STATUS_AIMING;
        String hintText = null;
        int hintColor = HINT_PLACE;
        var hovered = scan.hovered;
        if (hovered != null) {
            var cell = hovered.cell();
            if (cell == null) {
                hintText = I18n.getString("inxvscore.blueprint.hint.clear_air");
                hintColor = HINT_ERROR;
            } else {
                String name = new BlueprintScan.Material(cell.block(), cell.metadata()).name();
                if (hovered.occupied()) {
                    hintText = I18n.getStringParams("inxvscore.blueprint.hint.replace", name);
                    hintColor = HINT_ERROR;
                } else {
                    hintText = I18n.getStringParams("inxvscore.blueprint.hint.place",
                            name + blueprint.rules().placementSuffix(cell));
                }
            }
        }

        var missing = scan.missing;
        if (hintText == null && !missing.isEmpty() && !BlueprintManager.isFormed()) {
            int index = (mc.thePlayer.ticksExisted / 40) % missing.size();
            var entry = missing.entrySet().stream().skip(index).findFirst().orElseThrow();
            hintText = I18n.getStringParams("inxvscore.blueprint.missing", index + 1, missing.size(),
                    entry.getKey().name(), entry.getValue());
        }
        String kLock = keyLabel(BlueprintManager.keyLock);
        String kRot = keyLabel(BlueprintManager.keyRotate);
        String kUp = keyLabel(BlueprintManager.keyLayerUp);
        String kDown = keyLabel(BlueprintManager.keyLayerDown);
        String keys1 = I18n.getStringParams("inxvscore.blueprint.keys.line1", kLock, kRot, kDown, kUp);
        String keys2 = BlueprintManager.hasMaterialChoices()
                ? I18n.getStringParams("inxvscore.blueprint.keys.line2_material", kLock, kRot)
                : I18n.getStringParams("inxvscore.blueprint.keys.line2_clear", kLock, kUp);

        int maxW = Math.max(126, fr.getStringWidth(title) + 10 + fr.getStringWidth(statusText));
        maxW = Math.max(maxW, fr.getStringWidth(progressText) + (issues > 0 ? 8 + fr.getStringWidth(issuesText) : 0));
        maxW = Math.max(maxW, fr.getStringWidth(layerText));
        if (detail != null) {
            maxW = Math.max(maxW, fr.getStringWidth(detail));
        }
        if (hintText != null) {
            maxW = Math.max(maxW, fr.getStringWidth(hintText));
        }
        maxW = Math.max(maxW, fr.getStringWidth(keys1));
        maxW = Math.max(maxW, fr.getStringWidth(keys2));

        int panelW = Math.min(sr.getScaledWidth() - MARGIN * 2, maxW + PAD_X * 2);
        int panelH = PAD_Y * 2 + 12 + 11 + 7 + 11
                + (detail != null ? 11 : 0)
                + (hintText != null ? 11 : 0)
                + 5 + 10 + 10;

        int x = sr.getScaledWidth() - panelW - MARGIN;
        int y = MARGIN;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);

            GuiRenderer.drawPanel(mc, x, y, panelW, panelH);

            int curY = y + PAD_Y;
            int innerX = x + PAD_X;
            int innerW = panelW - PAD_X * 2;

            // Header
            int available = innerW - fr.getStringWidth(statusText) - 10;
            if (fr.getStringWidth(title) > available) {
                title = fr.trimStringToWidth(title, Math.max(0, available - fr.getStringWidth("..."))) + "...";
            }
            fr.drawStringWithShadow(title, innerX, curY, GuiTheme.TEXT_BRIGHT);
            fr.drawStringWithShadow(statusText, x + panelW - PAD_X - fr.getStringWidth(statusText), curY, statusColor);
            curY += 12;

            // Progress text + error badge
            fr.drawStringWithShadow(progressText, innerX, curY, GuiTheme.TEXT_PRIMARY);
            if (issues > 0) {
                fr.drawStringWithShadow(issuesText, x + panelW - PAD_X - fr.getStringWidth(issuesText),
                        curY, HINT_ERROR);
            }
            curY += 10;

            // Progress bar
            float ratio = Math.max(0.0F, Math.min(1.0F, placed / (float) total));
            int barColor = issues > 0 ? 0xFFF2BA54
                    : (placed >= total ? 0xFF52D88A : GuiTheme.ENERGY_FILL);
            GuiRenderer.drawRoundedRect(innerX, curY, innerW, 4.0F, 2.0F, GuiTheme.TRACK_BG);
            if (ratio > 0.0F) {
                float fillW = Math.max(3.0F, innerW * ratio);
                GuiRenderer.drawRoundedRect(innerX, curY, fillW, 4.0F, 2.0F, barColor);
            }
            curY += 7;

            // Layer + frame info
            fr.drawStringWithShadow(layerText, innerX, curY, GuiTheme.TEXT_PRIMARY);
            curY += 11;

            // Optional structure-specific status
            if (detail != null) {
                fr.drawStringWithShadow(detail, innerX, curY, detailColor);
                curY += 11;
            }

            // Crosshair block hint
            if (hintText != null) {
                fr.drawStringWithShadow(hintText, innerX, curY, hintColor);
                curY += 11;
            }

            // Divider & keybinding footer
            GuiRenderer.drawDivider(mc, innerX, curY + 1.0F, innerW);
            curY += 5;
            fr.drawStringWithShadow(keys1, innerX, curY, GuiTheme.TEXT_MUTED);
            curY += 10;
            fr.drawStringWithShadow(keys2, innerX, curY, GuiTheme.TEXT_MUTED);
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static String keyLabel(KeybindingV1 key) {
        if (key == null) return "?";
        return switch (key.getKey()) {
            case Keyboard.KEY_LBRACKET -> "[";
            case Keyboard.KEY_RBRACKET -> "]";
            default -> GameSettings.getKeyDisplayString(key.getKey());
        };
    }
}
