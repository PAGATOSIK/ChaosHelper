package com.chaoshelper.mixin.render;

import com.chaoshelper.Client;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Draws the ChaosHelper icon after the nickname of every detected
 * ChaosHelper user in the tab list. The name Text drawn for each row is the
 * exact object returned by {@link PlayerListHud#getPlayerName}, so an
 * identity map links the drawn text back to its PlayerListEntry.
 */
@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {

    private static final Map<Text, PlayerListEntry> NAME_ENTRIES = new IdentityHashMap<>();
    private static final int ICON_SIZE = 8;

    @Inject(method = "render", at = @At("HEAD"))
    private void chaosHelper$clearNameMap(DrawContext context, int width,
                                          Scoreboard scoreboard, ScoreboardObjective objective,
                                          CallbackInfo ci) {
        NAME_ENTRIES.clear();
    }

    @Inject(method = "getPlayerName", at = @At("RETURN"))
    private void chaosHelper$captureName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        Text name = cir.getReturnValue();
        if (name != null) {
            NAME_ENTRIES.put(name, entry);
        }
    }

    @Redirect(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"))
    private void chaosHelper$drawTagIcon(DrawContext context, TextRenderer textRenderer,
                                         Text text, int x, int y, int color) {
        context.drawTextWithShadow(textRenderer, text, x, y, color);

        PlayerListEntry entry = NAME_ENTRIES.get(text);
        if (entry == null || !Client.isChaosUser(entry)) return;

        int iconX = x + textRenderer.getWidth(text) + 2;
        // u/v/w/h are texture pixels; region 80x80 sampled into an 8x8 quad
        context.drawTexture(RenderPipelines.GUI_TEXTURED, Client.chaosIcon(Client.isChaosStaff(entry)),
                iconX, y, 0f, 0f, ICON_SIZE, ICON_SIZE, 80, 80, 80, 80);
    }
}
