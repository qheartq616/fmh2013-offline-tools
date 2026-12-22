package com.sigames.fmh2013;

final class Viewport {
    int left, top, width, height, sourceWidth, sourceHeight;

    void fit(int viewWidth, int viewHeight, int frameWidth, int frameHeight) {
        sourceWidth = frameWidth;
        sourceHeight = frameHeight;
        double scale = Math.min((double) viewWidth / frameWidth, (double) viewHeight / frameHeight);
        width = (int) Math.round(frameWidth * scale);
        height = (int) Math.round(frameHeight * scale);
        left = (viewWidth - width) / 2;
        top = (viewHeight - height) / 2;
    }

    boolean contains(float horizontal, float vertical) {
        return horizontal >= left && horizontal < left + width && vertical >= top && vertical < top + height;
    }

    int horizontal(float position) {
        return Math.max(0, Math.min(sourceWidth - 1, (int) ((position - left) * sourceWidth / width)));
    }

    int vertical(float position) {
        return Math.max(0, Math.min(sourceHeight - 1, (int) ((position - top) * sourceHeight / height)));
    }
}
