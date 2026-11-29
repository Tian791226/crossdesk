package cn.crossdesk.mobile;

import android.util.SparseBooleanArray;
import android.util.SparseIntArray;

/** Shared button ownership and cursor position for the video surface and mouse bar. */
final class RemoteMouseInput {
    interface Sender { void send(float x, float y, int flag, int wheel); }
    interface RelativeMotion { void move(float dx, float dy); }
    interface RelativeButton { void send(int flag); }
    RelativeMotion relativeMotion;
    RelativeButton relativeButton;
    private final Sender sender;
    private final SparseIntArray buttonCounts = new SparseIntArray();
    private final SparseBooleanArray relativeButtons = new SparseBooleanArray();
    private float x = .5f, y = .5f;
    private boolean gestureLeft, virtualLeft, virtualRight;
    private long revision;
    Runnable didCancel;
    float viewportWidth, viewportHeight;

    RemoteMouseInput(Sender sender) { this.sender = sender; }
    boolean hasVirtualButton() { return virtualLeft || virtualRight; }
    long revision() { return revision; }
    void move(float x, float y) {
        this.x = Math.max(0, Math.min(1, x)); this.y = Math.max(0, Math.min(1, y));
        send(0, 0);
    }
    void drag(float dx, float dy) {
        if (!hasVirtualButton() || viewportWidth <= 0 || viewportHeight <= 0) return;
        if (relativeMotion != null) relativeMotion.move(dx, dy);
        else move(x + dx / viewportWidth, y + dy / viewportHeight);
    }
    void gestureLeft(boolean down) {
        if (down && hasVirtualButton()) return;
        if (gestureLeft == down) return;
        gestureLeft = down;
        holdButton(1, down, false);
    }
    void click(int down, int up) {
        if (hasVirtualButton()) return;
        int button = down == 1 ? 1 : down == 3 ? 2 : 3;
        holdButton(button, true, false);
        holdButton(button, false, false);
    }
    void virtualButton(boolean left, boolean down) {
        if ((left ? virtualLeft : virtualRight) == down) return;
        if (down) {
            gestureLeft(false);
            revision++;
        }
        if (left) virtualLeft = down; else virtualRight = down;
        holdButton(left ? 1 : 2, down, false);
    }
    void gamepadButton(int button, boolean down) {
        holdButton(button, down, true);
    }
    void scroll(int direction) {
        if (direction != 0) send(7, direction > 0 ? 1 : -1);
    }
    void releaseAll() {
        gestureLeft = false;
        virtualLeft = false;
        virtualRight = false;
        for (int button = 1; button <= 3; button++) {
            if (buttonCounts.get(button) > 0) {
                sendButton(button, false, relativeButtons.get(button));
            }
        }
        buttonCounts.clear();
        relativeButtons.clear();
        revision++;
        if (didCancel != null) didCancel.run();
    }
    private void holdButton(int button, boolean down, boolean relative) {
        if (button < 1 || button > 3) return;
        int count = buttonCounts.get(button);
        if (down) {
            if (count++ == 0) {
                relativeButtons.put(button, relative);
                sendButton(button, true, relative);
            }
        } else {
            if (count <= 0) return;
            if (--count == 0) {
                boolean useRelative = relativeButtons.get(button);
                buttonCounts.delete(button);
                relativeButtons.delete(button);
                sendButton(button, false, useRelative);
                return;
            }
        }
        buttonCounts.put(button, count);
    }
    private void sendButton(int button, boolean down, boolean relative) {
        int flag = (button - 1) * 2 + (down ? 1 : 2);
        if (relative && relativeButton != null) relativeButton.send(flag);
        else sender.send(x, y, flag, 0);
    }
    private void send(int flag, int wheel) { sender.send(x, y, flag, wheel); }
}
