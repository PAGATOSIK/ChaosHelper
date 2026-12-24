package com.chaoshelper.api.render;

import com.chaoshelper.Client;
import com.chaoshelper.all.utils.math.MathUtility;

/** Scoped transform for draggable HUD widgets / resizable GUI panels, including deferred item rendering. */
public final class UiTransform implements AutoCloseable {
    private static float scaleX = 1, scaleY = 1, anchorX, anchorY;
    private final net.minecraft.client.gui.DrawContext context;
    public static float x(float value) { return anchorX + (value-anchorX)*scaleX; }
    public static float y(float value) { return anchorY + (value-anchorY)*scaleY; }
    public static float sizeX(float value) { return value*scaleX; }
    public static float sizeY(float value) { return value*scaleY; }
    /** @deprecated use {@link #sizeX}/{@link #sizeY} for non-uniform transforms. */
    public static float size(float value) { return value*scaleX; }

    public UiTransform(float x, float y, float amount) {
        this(x, y, amount, amount);
    }

    public UiTransform(float x, float y, float amountX, float amountY) {
        anchorX=x; anchorY=y; scaleX=amountX; scaleY=amountY;
        var stack=Client.RENDERER.getStack();
        stack.push();
        stack.translate(MathUtility.scaledX(x),MathUtility.scaledY(y),0);
        stack.scale(amountX,amountY,1);
        stack.translate(-MathUtility.scaledX(x),-MathUtility.scaledY(y),0);
        context=Client.RENDERER.getDrawContext();
        if(context!=null) {
            var matrices=context.getMatrices();
            matrices.pushMatrix(); matrices.translate(x,y); matrices.scale(amountX,amountY); matrices.translate(-x,-y);
        }
    }

    public static Runnable capture(Runnable task) {
        float sx=scaleX, sy=scaleY, x=anchorX, y=anchorY;
        if(sx==1 && sy==1) return task;
        var context=Client.RENDERER.getDrawContext();
        return () -> {
            if(context==null) {task.run();return;}
            var matrices=context.getMatrices();
            matrices.pushMatrix(); matrices.translate(x,y); matrices.scale(sx,sy); matrices.translate(-x,-y);
            try {task.run();} finally {matrices.popMatrix();}
        };
    }

    @Override public void close() {
        if(context!=null) context.getMatrices().popMatrix();
        Client.RENDERER.getStack().pop();
        scaleX=scaleY=1;anchorX=anchorY=0;
    }
}
