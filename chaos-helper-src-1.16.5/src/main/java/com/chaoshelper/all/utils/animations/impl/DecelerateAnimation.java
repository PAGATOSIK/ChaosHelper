package com.chaoshelper.all.utils.animations.impl;


import com.chaoshelper.all.utils.animations.OldAnimation;
import com.chaoshelper.all.utils.animations.Direction;

public class DecelerateAnimation extends OldAnimation {

    public DecelerateAnimation(int ms, double endPoint) {
        super(ms, endPoint);
    }

    public DecelerateAnimation(int ms, double endPoint, Direction direction) {
        super(ms, endPoint, direction);
    }

    protected double getEquation(double x) {
        double x1 = x / duration;
        return 1 - ((x1 - 1) * (x1 - 1));
    }
}
