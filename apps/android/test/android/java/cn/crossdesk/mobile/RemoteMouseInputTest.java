package cn.crossdesk.mobile;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class RemoteMouseInputTest {
    @Test public void desktopReleaseDoesNotReleaseGamepadHolder() {
        List<Integer> absolute = new ArrayList<>();
        List<Integer> relative = new ArrayList<>();
        RemoteMouseInput input = new RemoteMouseInput((x, y, flag, wheel) -> absolute.add(flag));
        input.relativeButton = relative::add;

        input.gamepadButton(1, true);
        input.gestureLeft(true);
        input.gestureLeft(false);

        assertTrue(absolute.isEmpty());
        assertEquals(Arrays.asList(1), relative);
        input.gamepadButton(1, false);
        assertEquals(Arrays.asList(1, 2), relative);
    }

    @Test public void gamepadReleaseDoesNotReleaseDesktopHolder() {
        List<Integer> absolute = new ArrayList<>();
        List<Integer> relative = new ArrayList<>();
        RemoteMouseInput input = new RemoteMouseInput((x, y, flag, wheel) -> absolute.add(flag));
        input.relativeButton = relative::add;

        input.gestureLeft(true);
        input.gamepadButton(1, true);
        input.gamepadButton(1, false);

        assertEquals(Arrays.asList(1), absolute);
        assertTrue(relative.isEmpty());
        input.gestureLeft(false);
        assertEquals(Arrays.asList(1, 2), absolute);
    }

    @Test public void clickDoesNotReleaseGamepadHolder() {
        List<Integer> relative = new ArrayList<>();
        RemoteMouseInput input = new RemoteMouseInput((x, y, flag, wheel) -> { });
        input.relativeButton = relative::add;

        input.gamepadButton(1, true);
        input.click(1, 2);
        assertEquals(Arrays.asList(1), relative);
        input.gamepadButton(1, false);
        assertEquals(Arrays.asList(1, 2), relative);
    }

    @Test public void releaseAllSendsOneUpForSharedButton() {
        List<Integer> relative = new ArrayList<>();
        RemoteMouseInput input = new RemoteMouseInput((x, y, flag, wheel) -> { });
        input.relativeButton = relative::add;

        input.gamepadButton(1, true);
        input.gestureLeft(true);
        input.releaseAll();
        input.releaseAll();

        assertEquals(Arrays.asList(1, 2), relative);
    }
}
