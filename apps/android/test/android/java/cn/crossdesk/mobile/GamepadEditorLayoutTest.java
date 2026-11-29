package cn.crossdesk.mobile;

import android.content.Context;
import android.view.View;
import android.widget.GridLayout;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GamepadEditorLayoutTest {
    @Test public void everyKeyCodeFitsTheSixColumnKeyPicker() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        GamepadEditor editor = new GamepadEditor(
                context, new MobileUi(context), null, scheme -> { });
        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(6);

        for (int index = 0; index < GamepadScheme.KEY_CODES.length; index++) {
            grid.addView(new View(context), editor.keyLayoutParams(index));
        }

        assertEquals(6, grid.getColumnCount());
        assertEquals((GamepadScheme.KEY_CODES.length + 5) / 6, grid.getRowCount());
    }

    @Test public void saveCallbackCannotRollBackSavedScheme() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        GamepadScheme.Scheme original = GamepadScheme.defaults();
        original.keys.get(0).label = "原始";
        RemoteMouseInput mouseInput = new RemoteMouseInput((x, y, flag, wheel) -> { });
        GamepadOverlay overlay = new GamepadOverlay(context, null, mouseInput, original, null);
        GamepadEditor[] holder = new GamepadEditor[1];
        holder[0] = new GamepadEditor(context, new MobileUi(context), overlay, scheme -> {
            assertEquals("已保存", scheme.keys.get(0).label);
            holder[0].cancel();
        });

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            holder[0].open();
            overlay.scheme().keys.get(0).label = "已保存";
            holder[0].save();
        });

        assertFalse(holder[0].isOpen());
        assertEquals("已保存", overlay.scheme().keys.get(0).label);
    }
}
