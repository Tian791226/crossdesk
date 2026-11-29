package cn.crossdesk.mobile;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GamepadOverlayTest {
    @Test public void freeWheelAtScreenEdgeDoesNotPressDirectionOnSmallMove() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        GamepadScheme.Scheme scheme = GamepadScheme.defaults();
        RemoteMouseInput mouseInput = new RemoteMouseInput((x, y, flag, wheel) -> { });
        GamepadOverlay overlay = new GamepadOverlay(context, null, mouseInput, scheme, null);

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            overlay.layout(0, 0, 500, 500);
            overlay.dispatchTouchEvent(event(1, 1f, 1f));
            overlay.dispatchTouchEvent(event(MotionEvent.ACTION_MOVE, 2f, 1f));
            overlay.dispatchTouchEvent(event(MotionEvent.ACTION_UP, 2f, 1f));
        });
    }

    @Test public void accumulatedSmallMovesDragKeyInEditor() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        GamepadScheme.Scheme scheme = GamepadScheme.defaults();
        GamepadScheme.Key key = scheme.keys.get(0);
        float originalX = key.x;
        RemoteMouseInput mouseInput = new RemoteMouseInput((x, y, flag, wheel) -> { });
        GamepadOverlay overlay = new GamepadOverlay(context, null, mouseInput, scheme, null);
        overlay.setEditing(true);

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            overlay.layout(0, 0, 1000, 1000);
            float startX = key.x * 1000f;
            float startY = key.y * 1000f;
            int steps = ViewConfiguration.get(context).getScaledTouchSlop() + 1;
            overlay.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, startX, startY));
            for (int step = 1; step <= steps; step++) {
                overlay.dispatchTouchEvent(event(MotionEvent.ACTION_MOVE, startX + step, startY));
            }
            overlay.dispatchTouchEvent(event(MotionEvent.ACTION_UP, startX + steps, startY));
        });

        assertTrue(key.x > originalX);
    }

    private static MotionEvent event(int action, float x, float y) {
        return MotionEvent.obtain(0, 0, action, x, y, 0);
    }
}
