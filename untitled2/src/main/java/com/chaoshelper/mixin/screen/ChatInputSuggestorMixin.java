package com.chaoshelper.mixin.screen;

import com.chaoshelper.all.main.module.modules.impl.moderation.AutoBan;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;

@Mixin(ChatInputSuggestor.class)
public abstract class ChatInputSuggestorMixin {

    @Inject(method = "refresh", at = @At("HEAD"), cancellable = true)
    private void chaosHelper$starSuggestions(CallbackInfo ci) {
        TextFieldWidget field = getField(TextFieldWidget.class, "textField", "field_21599");
        if (field == null) return;

        String text = field.getText();
        if (text == null || text.isEmpty() || text.charAt(0) != '*') {
            return;
        }

        MinecraftClient mc = getField(MinecraftClient.class, "client", "field_21597");
        if (mc == null) mc = MinecraftClient.getInstance();

        int cursor = field.getCursor();
        CompletableFuture<Suggestions> future = AutoBan.buildStarSuggestions(text, cursor);
        setField("pendingSuggestions", "field_21611", future);

        MinecraftClient finalMc = mc;
        future.thenRun(() -> {
            if (finalMc != null) {
                finalMc.execute(() -> invokeShow(false));
            }
        });
        ci.cancel();
    }

    @SuppressWarnings("unchecked")
    private <T> T getField(Class<T> type, String named, String intermediary) {
        try {
            for (String name : new String[]{named, intermediary}) {
                try {
                    Field f = ChatInputSuggestor.class.getDeclaredField(name);
                    f.setAccessible(true);
                    Object v = f.get(this);
                    if (v != null && type.isInstance(v)) return type.cast(v);
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void setField(String named, String intermediary, Object value) {
        try {
            for (String name : new String[]{named, intermediary}) {
                try {
                    Field f = ChatInputSuggestor.class.getDeclaredField(name);
                    f.setAccessible(true);
                    f.set(this, value);
                    return;
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void invokeShow(boolean narrate) {
        try {
            for (String name : new String[]{"show", "method_23920"}) {
                try {
                    Method m = ChatInputSuggestor.class.getDeclaredMethod(name, boolean.class);
                    m.setAccessible(true);
                    m.invoke(this, narrate);
                    return;
                } catch (NoSuchMethodException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
