package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.Client;
import com.chaoshelper.MinecraftHolder;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.api.render.system.TextureUse;
import com.chaoshelper.all.utils.other.Lang;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;

import java.awt.Color;

/**
 * Target HUD: head, name and health bar of the entity under the crosshair.
 * Smoothly fades/slides out as soon as the target leaves the camera view.
 */
public class TargetHudElement extends HudElement {
    private static final float HEAD = 22, PAD = 7, R = 6, TEXT = 7f;
    private static final float BAR_W = 72, BAR_H = 4;

    private LivingEntity lastTarget;

    public TargetHudElement() {
        super("TargetHud", 8, 120);
        width = 110;
        height = 40;
    }

    @Override
    protected void draw(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        width = height = 0;
        if (mc.player == null) { lastTarget = null; return; }

        LivingEntity target = mc.targetedEntity instanceof LivingEntity l ? l : null;
        if (target != null) lastTarget = target;

        boolean want = target != null || previewMode || mc.currentScreen instanceof ChatScreen;
        float vis = approachVis(want);
        if (vis < 0.02f) { lastTarget = null; return; }

        LivingEntity shown = target != null ? target : lastTarget;
        if (shown == null) shown = mc.player;

        float slide = (1f - vis) * 8f;
        float x = drag.x, y = drag.y - slide;

        // measure
        String name = shown.getName().getString();
        float nameW = tw(name, TEXT);
        float hp = shown.getHealth(), maxHp = Math.max(1f, shown.getMaxHealth());
        String hpText = String.format("%.1f/%.0f", hp, maxHp);
        float contentW = HEAD + 6 + Math.max(nameW, BAR_W + tw(hpText, TEXT) + 4);
        float w = PAD + contentW + PAD;
        float h = PAD + HEAD + PAD;
        width = w;
        height = h;

        float a = vis;
        drawPanel(x, y, w, h, R, a);

        float ix = x + PAD, iy = y + PAD;
        drawHead(shown, ix, iy, HEAD, a);

        float tx = ix + HEAD + 6;
        float ty = iy + 1;
        drawText(name, tx, ty, withAlpha(COL_TEXT, a), TEXT);

        // hp bar under name
        float by = iy + HEAD - BAR_H - 1;
        float ratio = Math.min(1f, hp / maxHp);
        ClientRendererFacade.rect(tx, by, BAR_W, BAR_H, BAR_H / 2f, argb(withAlpha(COL_BORDER, a * 0.9f)));
        int hpColor = ratio > 0.5f ? COL_GREEN : (ratio > 0.25f ? COL_ACCENT : COL_RED);
        ClientRendererFacade.rect(tx, by, Math.max(BAR_H, BAR_W * ratio), BAR_H, BAR_H / 2f, argb(withAlpha(hpColor, a)));
        drawText(hpText, tx + BAR_W + 4, by + BAR_H / 2f - TEXT / 2f, withAlpha(COL_TEXT_DIM, a), TEXT - 0.5f);
    }

    private void drawHead(LivingEntity entity, float x, float y, float size, float alpha) {
        Color c = argb(withAlpha(0xFFFFFFFF, alpha));
        ClientRendererFacade.rect(x, y, size, size, 4, argb(withAlpha(0xFF333333, alpha)));
        if (entity instanceof AbstractClientPlayerEntity player) {
            try {
                Identifier skinId = player.getSkinTextures().texture();
                Client.RENDERER.texture(skinId, x, y, size, size, 1f,
                        new Vector4f(0.125f, 0.125f, 0.25f, 0.25f), new Vector4f(3),
                        c, c, c, c);
                Client.RENDERER.texture(skinId, x, y, size, size, 1f,
                        new Vector4f(0.625f, 0.125f, 0.75f, 0.25f), new Vector4f(3),
                        c, c, c, c);
            } catch (Throwable ignored) {
            }
        }
    }
}
