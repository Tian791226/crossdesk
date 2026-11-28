package cn.crossdesk.mobile;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.SparseArray;
import android.util.SparseBooleanArray;
import android.util.SparseIntArray;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

@SuppressLint("ViewConstructor")
final class GamepadOverlay extends View {
    interface Listener {
        void keySelected(GamepadScheme.Key key);
        void keyMoved(GamepadScheme.Key key);
    }

    private static final class Touch {
        GamepadScheme.Key key;
        float lastX;
        float lastY;
        float anchorX;
        float anchorY;
        float knobX;
        float knobY;
        int mask;
        boolean moved;
    }

    private final NativeSession session;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint codePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SparseArray<Touch> touches = new SparseArray<>();
    private final SparseIntArray heldKeys = new SparseIntArray();
    private final SparseIntArray heldButtons = new SparseIntArray();
    private final SparseBooleanArray passThroughPointers = new SparseBooleanArray();
    private final float density;
    private final float touchSlop;
    private View passThrough;
    private MotionEvent lastPassThroughEvent;
    private long passThroughDownTime;
    private GamepadScheme.Scheme scheme;
    private GamepadScheme.Key selected;
    private boolean editing;
    Listener listener;

    GamepadOverlay(Context context, NativeSession session, GamepadScheme.Scheme scheme,
                   Listener listener) {
        super(context);
        this.session = session;
        this.scheme = scheme;
        this.listener = listener;
        density = getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(density);
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        codePaint.setColor(Color.WHITE);
        codePaint.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    GamepadScheme.Scheme scheme() {
        return scheme;
    }

    void setPassThrough(View value) {
        cancelPassThrough();
        passThrough = value;
    }

    void setScheme(GamepadScheme.Scheme value) {
        releaseAll();
        scheme = value;
        selected = null;
        invalidate();
    }

    void setEditing(boolean value) {
        releaseAll();
        editing = value;
        invalidate();
    }

    void setSelected(GamepadScheme.Key value) {
        selected = value;
        invalidate();
    }

    void refresh() {
        invalidate();
    }

    void releaseAll() {
        if (editing) {
            touches.clear();
        } else {
            for (int index = 0; index < touches.size(); index++) {
                releaseInput(touches.valueAt(index));
            }
            touches.clear();
        }
        cancelPassThrough();
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int index = action == MotionEvent.ACTION_DOWN ? 0 : event.getActionIndex();
            int pointer = event.getPointerId(index);
            float x = event.getX(index);
            float y = event.getY(index);
            GamepadScheme.Key key = hit(x, y);
            boolean free = false;
            if (key == null && x < getWidth() * .5f) {
                key = freeWheel();
                free = key != null;
            }
            if (key == null) {
                if (editing) return true;
                if (passThroughPointers.size() == 0) passThroughDownTime = event.getEventTime();
                passThroughPointers.put(pointer, true);
                forwardPassThrough(event);
                return true;
            }
            if (touchFor(key) != null) return true;
            Touch touch = new Touch();
            touch.key = key;
            touch.lastX = x;
            touch.lastY = y;
            if (free) {
                float radius = key.size * density / 2f;
                float margin = radius + 8f * density;
                touch.anchorX = safeCenter(x, margin, getWidth());
                touch.anchorY = safeCenter(y, margin, getHeight());
                touch.knobX = x;
                touch.knobY = y;
            } else {
                touch.anchorX = centerX(key);
                touch.anchorY = centerY(key);
                touch.knobX = touch.anchorX;
                touch.knobY = touch.anchorY;
            }
            touches.put(pointer, touch);
            if (!editing) press(touch);
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            for (int index = 0; index < event.getPointerCount(); index++) {
                Touch touch = touches.get(event.getPointerId(index));
                if (touch == null) continue;
                float x = event.getX(index);
                float y = event.getY(index);
                move(touch, x, y);
            }
            forwardPassThrough(event);
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP) {
            int pointer = event.getPointerId(event.getActionIndex());
            Touch touch = touches.get(pointer);
            if (touch != null) {
                touches.remove(pointer);
                release(touch);
                invalidate();
                return true;
            }
            if (!passThroughPointers.get(pointer)) return true;
            forwardPassThrough(event);
            passThroughPointers.delete(pointer);
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            for (int index = 0; index < touches.size(); index++) {
                release(touches.valueAt(index));
            }
            touches.clear();
            forwardPassThrough(event);
            clearPassThrough();
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            releaseAll();
            return true;
        }
        return true;
    }

    private void forwardPassThrough(MotionEvent event) {
        if (passThrough == null || passThroughPointers.size() == 0) return;
        int[] sourceIndices = new int[passThroughPointers.size()];
        int count = 0;
        for (int index = 0; index < event.getPointerCount(); index++) {
            if (passThroughPointers.get(event.getPointerId(index))) sourceIndices[count++] = index;
        }
        if (count == 0) return;
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coordinates = new MotionEvent.PointerCoords[count];
        for (int target = 0; target < count; target++) {
            int source = sourceIndices[target];
            properties[target] = new MotionEvent.PointerProperties();
            properties[target].id = event.getPointerId(source);
            properties[target].toolType = event.getToolType(source);
            coordinates[target] = new MotionEvent.PointerCoords();
            coordinates[target].x = event.getX(source);
            coordinates[target].y = event.getY(source);
            coordinates[target].pressure = event.getPressure(source);
            coordinates[target].size = event.getSize(source);
            coordinates[target].orientation = event.getOrientation(source);
        }
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN && count == 1) {
            action = MotionEvent.ACTION_DOWN;
        } else if (action == MotionEvent.ACTION_POINTER_UP && count == 1) {
            action = MotionEvent.ACTION_UP;
        } else if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
            int target = -1;
            for (int index = 0; index < count; index++) {
                if (sourceIndices[index] == event.getActionIndex()) target = index;
            }
            if (target < 0) return;
            action |= target << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
        }
        MotionEvent filtered = MotionEvent.obtain(passThroughDownTime, event.getEventTime(), action,
                count, properties, coordinates, event.getMetaState(), event.getButtonState(),
                event.getXPrecision(), event.getYPrecision(), event.getDeviceId(),
                event.getEdgeFlags(), event.getSource(), event.getFlags());
        if (lastPassThroughEvent != null) lastPassThroughEvent.recycle();
        lastPassThroughEvent = MotionEvent.obtain(filtered);
        passThrough.dispatchTouchEvent(filtered);
        filtered.recycle();
    }

    private void cancelPassThrough() {
        if (passThrough != null && passThroughPointers.size() > 0 && lastPassThroughEvent != null) {
            MotionEvent cancel = MotionEvent.obtain(lastPassThroughEvent);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            passThrough.dispatchTouchEvent(cancel);
            cancel.recycle();
        }
        clearPassThrough();
    }

    private void clearPassThrough() {
        passThroughPointers.clear();
        if (lastPassThroughEvent != null) {
            lastPassThroughEvent.recycle();
            lastPassThroughEvent = null;
        }
    }

    private void move(Touch touch, float x, float y) {
        GamepadScheme.Key key = touch.key;
        if (editing) {
            if (!touch.moved && Math.hypot(x - touch.lastX, y - touch.lastY) > touchSlop) {
                touch.moved = true;
            }
            if (touch.moved) {
                float radius = key.size * density / 2f;
                float margin = radius + 8f * density;
                key.x = safeCenter(x, margin, getWidth()) / Math.max(1, getWidth());
                key.y = safeCenter(y, margin, getHeight()) / Math.max(1, getHeight());
                if (listener != null) listener.keyMoved(key);
            }
        } else if (key.type == GamepadScheme.Type.MOUSE
                || key.type == GamepadScheme.Type.LOOK) {
            float dx = (x - touch.lastX) * key.sensitivity;
            float dy = (y - touch.lastY) * key.sensitivity;
            if (Float.isFinite(dx) && Float.isFinite(dy) && (dx != 0f || dy != 0f)) {
                session.pointerRelative(0, dx, dy, 0);
            }
        } else if (key.type == GamepadScheme.Type.WHEEL) {
            float radius = key.size * density / 2f;
            float dx = x - touch.anchorX;
            float dy = y - touch.anchorY;
            int next = GamepadWheel.directions(dx, dy, radius);
            applyWheel(touch, next);
            float length = (float) Math.hypot(dx, dy);
            float max = radius * .55f;
            float scale = length > max ? max / length : 1f;
            touch.knobX = touch.anchorX + dx * scale;
            touch.knobY = touch.anchorY + dy * scale;
        }
        touch.lastX = x;
        touch.lastY = y;
        invalidate();
    }

    private void press(Touch touch) {
        GamepadScheme.Key key = touch.key;
        if (key.type == GamepadScheme.Type.KEY) {
            keyDown(key.code);
        } else if (key.type == GamepadScheme.Type.MOUSE) {
            buttonDown(key.button);
        }
    }

    private void release(Touch touch) {
        if (editing) {
            if (!touch.moved && listener != null) listener.keySelected(touch.key);
            return;
        }
        releaseInput(touch);
    }

    private void releaseInput(Touch touch) {
        GamepadScheme.Key key = touch.key;
        if (key.type == GamepadScheme.Type.KEY) {
            keyUp(key.code);
        } else if (key.type == GamepadScheme.Type.MOUSE) {
            buttonUp(key.button);
        } else if (key.type == GamepadScheme.Type.WHEEL) {
            applyWheel(touch, 0);
        }
    }

    private void keyDown(int code) {
        int count = heldKeys.get(code);
        if (count++ == 0) session.key(code, true);
        heldKeys.put(code, count);
    }

    private void keyUp(int code) {
        int count = heldKeys.get(code);
        if (count <= 0) return;
        if (--count == 0) {
            heldKeys.delete(code);
            session.key(code, false);
        } else {
            heldKeys.put(code, count);
        }
    }

    private void buttonDown(int button) {
        int count = heldButtons.get(button);
        if (count++ == 0) {
            int flag = button == 1 ? 1 : button == 2 ? 3 : 5;
            session.pointerRelative(flag, 0f, 0f, 0);
        }
        heldButtons.put(button, count);
    }

    private void buttonUp(int button) {
        int count = heldButtons.get(button);
        if (count <= 0) return;
        if (--count == 0) {
            heldButtons.delete(button);
            int flag = button == 1 ? 2 : button == 2 ? 4 : 6;
            session.pointerRelative(flag, 0f, 0f, 0);
        } else {
            heldButtons.put(button, count);
        }
    }

    private void applyWheel(Touch touch, int next) {
        int added = next & ~touch.mask;
        int removed = touch.mask & ~next;
        if ((added & GamepadWheel.UP) != 0) keyDown(touch.key.up);
        if ((added & GamepadWheel.DOWN) != 0) keyDown(touch.key.down);
        if ((added & GamepadWheel.LEFT) != 0) keyDown(touch.key.left);
        if ((added & GamepadWheel.RIGHT) != 0) keyDown(touch.key.right);
        if ((removed & GamepadWheel.UP) != 0) keyUp(touch.key.up);
        if ((removed & GamepadWheel.DOWN) != 0) keyUp(touch.key.down);
        if ((removed & GamepadWheel.LEFT) != 0) keyUp(touch.key.left);
        if ((removed & GamepadWheel.RIGHT) != 0) keyUp(touch.key.right);
        touch.mask = next;
    }

    private GamepadScheme.Key hit(float x, float y) {
        for (int index = scheme.keys.size() - 1; index >= 0; index--) {
            GamepadScheme.Key key = scheme.keys.get(index);
            float radius = key.size * density / 2f;
            if (Math.hypot(x - centerX(key), y - centerY(key)) <= radius) return key;
        }
        return null;
    }

    private GamepadScheme.Key freeWheel() {
        for (GamepadScheme.Key key : scheme.keys) {
            if (key.type == GamepadScheme.Type.WHEEL && key.free) return key;
        }
        return null;
    }

    private float centerX(GamepadScheme.Key key) {
        return key.x * getWidth();
    }

    private float centerY(GamepadScheme.Key key) {
        return key.y * getHeight();
    }

    private static float safeCenter(float value, float margin, int extent) {
        if (extent <= margin * 2f) return extent / 2f;
        return Math.max(margin, Math.min(value, extent - margin));
    }

    private Touch touchFor(GamepadScheme.Key key) {
        for (int index = 0; index < touches.size(); index++) {
            if (touches.valueAt(index).key == key) return touches.valueAt(index);
        }
        return null;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (GamepadScheme.Key key : scheme.keys) drawKey(canvas, key);
    }

    private void drawKey(Canvas canvas, GamepadScheme.Key key) {
        Touch touch = touchFor(key);
        boolean pressed = touch != null;
        float cx = pressed && key.type == GamepadScheme.Type.WHEEL && key.free
                ? touch.anchorX : centerX(key);
        float cy = pressed && key.type == GamepadScheme.Type.WHEEL && key.free
                ? touch.anchorY : centerY(key);
        float radius = key.size * density / 2f;
        int alpha = pressed ? 255 : Math.round(255f * key.opacity);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.argb(alpha, 0, 0, 0));
        stroke.setColor(Color.argb(pressed ? 255 : Math.min(255, Math.round(510f * key.opacity)),
                255, 255, 255));
        stroke.setStrokeWidth((key == selected ? 3f : 1f) * density);
        canvas.drawCircle(cx, cy, radius, fill);
        canvas.drawCircle(cx, cy, radius, stroke);

        if (key.type == GamepadScheme.Type.WHEEL) {
            drawWheel(canvas, key, touch, cx, cy, radius);
            return;
        }

        labelPaint.setTextSize(Math.max(10f * density, radius * .27f));
        codePaint.setTextSize(Math.max(9f * density, radius * .25f));
        String label = labelFor(key);
        String code = codeFor(key);
        if (!label.isEmpty()) {
            canvas.drawText(label, cx, cy - radius * .18f, labelPaint);
        }
        if (!code.isEmpty()) {
            canvas.drawText(code, cx, cy + radius * .36f, codePaint);
        }
        if (key.type == GamepadScheme.Type.MOUSE) {
            drawMouse(canvas, key, cx, cy, radius);
        } else if (key.type == GamepadScheme.Type.LOOK) {
            drawLook(canvas, cx, cy, radius);
        }
    }

    private void drawWheel(Canvas canvas, GamepadScheme.Key key, Touch touch,
                           float cx, float cy, float radius) {
        codePaint.setTextSize(Math.max(11f * density, radius * .25f));
        canvas.drawText(GamepadScheme.codeName(key.up), cx, cy - radius * .58f, codePaint);
        canvas.drawText(GamepadScheme.codeName(key.down), cx, cy + radius * .72f, codePaint);
        canvas.drawText(GamepadScheme.codeName(key.left), cx - radius * .60f, cy + radius * .08f, codePaint);
        canvas.drawText(GamepadScheme.codeName(key.right), cx + radius * .60f, cy + radius * .08f, codePaint);
        float knobX = touch == null ? cx : touch.knobX;
        float knobY = touch == null ? cy : touch.knobY;
        fill.setColor(Color.argb(touch == null ? 70 : 150, 255, 255, 255));
        stroke.setColor(Color.argb(180, 255, 255, 255));
        canvas.drawCircle(knobX, knobY, radius * .25f, fill);
        canvas.drawCircle(knobX, knobY, radius * .25f, stroke);
    }

    private void drawMouse(Canvas canvas, GamepadScheme.Key key, float cx, float cy, float radius) {
        RectF body = new RectF(cx - radius * .30f, cy - radius * .05f,
                cx + radius * .30f, cy + radius * .55f);
        stroke.setColor(Color.WHITE);
        stroke.setStyle(Paint.Style.STROKE);
        canvas.drawRoundRect(body, radius * .14f, radius * .14f, stroke);
        canvas.drawLine(cx, body.top, cx, body.top + radius * .30f, stroke);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.argb(150, 255, 255, 255));
        int saved = canvas.save();
        canvas.clipRect(body);
        if (key.button == 1) {
            canvas.drawCircle(cx - radius * .15f, cy + radius * .25f, radius * .25f, fill);
        } else if (key.button == 2) {
            canvas.drawCircle(cx + radius * .15f, cy + radius * .25f, radius * .25f, fill);
        } else {
            canvas.drawCircle(cx, cy + radius * .35f, radius * .10f, fill);
        }
        canvas.restoreToCount(saved);
    }

    private void drawLook(Canvas canvas, float cx, float cy, float radius) {
        RectF eye = new RectF(cx - radius * .34f, cy - radius * .02f,
                cx + radius * .34f, cy + radius * .40f);
        stroke.setColor(Color.WHITE);
        stroke.setStyle(Paint.Style.STROKE);
        canvas.drawOval(eye, stroke);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy + radius * .19f, radius * .09f, fill);
    }

    String labelFor(GamepadScheme.Key key) {
        if (!key.label.isEmpty()) return key.label;
        return switch (key.type) {
            case KEY -> key.code == 0x20 ? L10n.tr("跳")
                    : key.code == 0x10 ? L10n.tr("疾跑") : "";
            case MOUSE -> key.button == 1 ? L10n.tr("鼠标左键")
                    : key.button == 2 ? L10n.tr("鼠标右键") : L10n.tr("鼠标中键");
            case LOOK -> L10n.tr("视角");
            case WHEEL -> L10n.tr("移动");
        };
    }

    private String codeFor(GamepadScheme.Key key) {
        return switch (key.type) {
            case KEY -> GamepadScheme.codeName(key.code);
            case MOUSE -> key.button == 1 ? "L" : key.button == 2 ? "R" : "M";
            default -> "";
        };
    }

    @Override protected void onDetachedFromWindow() {
        releaseAll();
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) releaseAll();
    }
}
