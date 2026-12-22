package com.sigames.fmh2013;

import android.graphics.*;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;

public final class GameScreen implements View.OnTouchListener {
    public interface Input {
        void mappedTouch(int action, int horizontal, int vertical);
    }

    private final Input input;
    private final View view;
    private final Viewport area = new Viewport();
    private final Rect bounds = new Rect();
    private final Paint paint = new Paint();
    private Bitmap lastFrame;
    private int pointer = -1;
    private int displayWidth, displayHeight;
    private int generation;
    private boolean shaderEnabled = Build.VERSION.SDK_INT >= 33;

    public GameScreen(View view, Input input) {
        this.view = view;
        this.input = input;
        view.setOnTouchListener(this);
    }

    public void draw(Canvas canvas, Bitmap frame) {
        int width = view.getWidth();
        int height = view.getHeight();
        if (width <= 0 || height <= 0) return;
        if (width != displayWidth || height != displayHeight || frame != lastFrame) {
            displayWidth = width;
            displayHeight = height;
            lastFrame = frame;
            area.fit(width, height, frame.getWidth(), frame.getHeight());
            bounds.set(area.left, area.top, area.left + area.width, area.top + area.height);
            paint.setShader(null);
            boolean integerScale = area.width % frame.getWidth() == 0 && area.height % frame.getHeight() == 0;
            paint.setFilterBitmap(!integerScale);
            if (shaderEnabled && canvas.isHardwareAccelerated() && area.width > frame.getWidth() && !integerScale) {
                try {
                    paint.setShader(SharpScale.create(frame, area));
                    generation = frame.getGenerationId();
                } catch (RuntimeException | LinkageError unsupported) {
                    shaderEnabled = false;
                }
            }
        }
        canvas.drawColor(Color.BLACK);
        if (paint.getShader() != null && generation != frame.getGenerationId()) {
            SharpScale.update(paint.getShader(), frame);
            generation = frame.getGenerationId();
        }
        if (paint.getShader() != null && canvas.isHardwareAccelerated()) {
            canvas.drawRect(bounds, paint);
        } else {
            canvas.drawBitmap(frame, null, bounds, paint);
        }
    }

    public boolean onTouch(View target, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!area.contains(event.getX(), event.getY())) return true;
            pointer = event.getPointerId(0);
        }
        if (pointer < 0 || action == MotionEvent.ACTION_POINTER_DOWN) return true;
        int index = event.findPointerIndex(pointer);
        if (action == MotionEvent.ACTION_CANCEL || index < 0) {
            pointer = -1;
            input.mappedTouch(MotionEvent.ACTION_CANCEL, -1, -1);
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP) {
            if (index != event.getActionIndex()) return true;
            action = MotionEvent.ACTION_UP;
        }
        float horizontal = event.getX(index);
        float vertical = event.getY(index);
        if (action == MotionEvent.ACTION_UP) {
            pointer = -1;
            if (!area.contains(horizontal, vertical)) {
                input.mappedTouch(MotionEvent.ACTION_CANCEL, -1, -1);
                return true;
            }
        }
        input.mappedTouch(action, area.horizontal(horizontal), area.vertical(vertical));
        return true;
    }

    private static final class SharpScale {
        static Shader create(Bitmap frame, Viewport area) {
            RuntimeShader shader = new RuntimeShader(
                "uniform shader source; uniform float2 origin; uniform float2 scale;" +
                "half4 main(float2 pixel) { float2 coord = (pixel-origin)/scale;" +
                "float2 center = floor(coord)+0.5;" +
                "float2 edge = max(abs(coord-center)-0.5+0.5/scale, float2(0.0));" +
                "return source.eval(center+sign(coord-center)*edge*scale); }");
            update(shader, frame);
            shader.setFloatUniform("origin", area.left, area.top);
            shader.setFloatUniform("scale", (float) area.width / frame.getWidth(), (float) area.height / frame.getHeight());
            return shader;
        }

        static void update(Shader shader, Bitmap frame) {
            BitmapShader source = new BitmapShader(frame, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            source.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
            ((RuntimeShader) shader).setInputShader("source", source);
        }
    }
}
