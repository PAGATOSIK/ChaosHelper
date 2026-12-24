package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.Client;
import com.chaoshelper.MinecraftHolder;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.events.list.EventHudRender;
import com.chaoshelper.api.render.system.sys2d.CRenderSystem;
import com.chaoshelper.all.main.module.modules.impl.misc.Interface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * HUD manager — Helix-style: owns all on-screen widgets.
 * Elements render through {@link Client#RENDERER} (OVERLAY layer, flushed at
 * swapBuffers) and are dragged from ChatScreen mouse events.
 *
 * Chat-open controls per element:
 *  - hover      → highlight + resize handles (+ hint under watermark)
 *  - LMB        → primary action or drag-move
 *  - RMB        → drag-move
 *  - MMB        → hide/show element
 *  - Ctrl+wheel → resize
 */
public class Hud {
    private final List<HudElement> elements = new ArrayList<>();
    private boolean dragWasActive = false;

    public Hud() {
        register(new CheckElement(), new ReportListElement(),
                new WatermarkElement(), new CordElement(), new BpsElement(),
                new PotionElement(), new TargetHudElement());
    }

    public void register(HudElement... elements) {
        for (HudElement e : elements) this.elements.add(e);
        loadPositions();
    }

    public HudElement getElement(String name) {
        for (HudElement e : elements) {
            if (e.name.equalsIgnoreCase(name)) return e;
        }
        return null;
    }

    public void onEvent(EventHudRender event) {
        render(event);
    }

    public void render(EventHudRender event) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        // HUD module gates everything (Helix Interface behaviour)
        if (Interface.INSTANCE == null || !Interface.INSTANCE.isEnabled()) return;
        // Don't draw over GUI screens — chat stays interactive for dragging.
        if (mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen)) return;
        if (Client.RENDERER == null) return;

        CRenderSystem system = Client.RENDERER.getCrenderSystem();
        system.disableScissor();
        system.layer(CRenderSystem.RenderLayer.OVERLAY);

        var win = mc.getWindow();
        int mouseX = (int) (mc.mouse.getX() * win.getScaledWidth() / win.getFramebufferWidth());
        int mouseY = (int) (mc.mouse.getY() * win.getScaledHeight() / win.getFramebufferHeight());

        boolean chatOpen = mc.currentScreen instanceof ChatScreen;
        for (HudElement element : elements) {
            element.previewMode = chatOpen;
            if (!element.enabled) {
                if (chatOpen) element.renderDisabled(mouseX, mouseY);
                continue;
            }
            element.render(mouseX, mouseY);
        }

        // mouseReleased is an Element interface default — no Screen/ChatScreen
        // method to inject into. Poll the mouse button instead: when LMB is
        // released, end any active drag and persist positions.
        boolean anyDragging = false;
        for (HudElement element : elements) {
            if (element.isDragging()) { anyDragging = true; break; }
        }
        if (anyDragging) {
            boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(),
                    GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS
                    || GLFW.glfwGetMouseButton(mc.getWindow().getHandle(),
                    GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
            if (!down) release(0);
        }
    }

    public boolean click(int mouseX, int mouseY, int button) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (Interface.INSTANCE == null || !Interface.INSTANCE.isEnabled()) return false;
        if (mc.currentScreen == null || !(mc.currentScreen instanceof ChatScreen)) return false;
        boolean consumed = false;
        for (int i = elements.size() - 1; i >= 0; i--) {
            HudElement element = elements.get(i);
            if (!element.enabled) {
                // hidden elements can only be re-enabled via MMB
                if (button == 2 && element.middleClick(mouseX, mouseY)) {
                    consumed = true;
                    dragWasActive = true;
                }
                continue;
            }
            boolean hit = false;
            if (button == 2) {
                hit = element.middleClick(mouseX, mouseY);
            } else {
                hit = element.click(mouseX, mouseY, button);
            }
            if (hit) {
                consumed = true;
                dragWasActive = true;
                break;
            }
        }
        if (consumed) savePositions();
        return consumed;
    }

    /** Mouse wheel over HUD elements — chat only. Returns true if consumed. */
    public boolean scroll(double mouseX, double mouseY, double vertical) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (Interface.INSTANCE == null || !Interface.INSTANCE.isEnabled()) return false;
        if (!(mc.currentScreen instanceof ChatScreen)) return false;

        // Ctrl+wheel = resize the hovered element
        long handle = mc.getWindow().getHandle();
        boolean ctrl = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
        if (ctrl) {
            for (int i = elements.size() - 1; i >= 0; i--) {
                HudElement element = elements.get(i);
                if (!element.enabled || !element.hovered) continue;
                if (element.resize(vertical)) savePositions();
                return true;
            }
            return false;
        }

        for (int i = elements.size() - 1; i >= 0; i--) {
            HudElement element = elements.get(i);
            if (!element.enabled) continue;
            if (element.scroll(mouseX, mouseY, vertical)) return true;
        }
        return false;
    }

    public void release(int button) {
        boolean was = dragWasActive;
        dragWasActive = false;
        for (HudElement element : elements) {
            if (element.isDragging()) {
                element.release(button);
                was = true;
            }
        }
        if (was) savePositions();
    }

    /** Reset every element's scale to 1 and persist. */
    public void resetScales() {
        for (HudElement e : elements) {
            e.scaleX = 1f;
            e.scaleY = 1f;
        }
        savePositions();
    }

    public void savePositions() {
        StringBuilder sb = new StringBuilder();
        for (HudElement e : elements) e.save(sb);
        Configs.hudLayout = sb.toString();
        Configs.save();
    }

    private void loadPositions() {
        if (Configs.hudLayout == null || Configs.hudLayout.isEmpty()) {
            // migrate legacy single-widget position
            HudElement check = getElement("AutoBanCheck");
            if (check != null && Configs.hudX >= 0 && Configs.hudY >= 0) {
                check.drag.x = Configs.hudX;
                check.drag.y = Configs.hudY;
            }
            return;
        }
        for (String entry : Configs.hudLayout.split(";")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            HudElement e = getElement(entry.substring(0, eq));
            if (e != null) e.load(entry.substring(eq + 1));
        }
    }
}
