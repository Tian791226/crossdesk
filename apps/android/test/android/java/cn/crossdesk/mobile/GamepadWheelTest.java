package cn.crossdesk.mobile;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GamepadWheelTest {
    @Test public void deadZoneHasNoDirection() {
        assertEquals(0, GamepadWheel.directions(14f, 0f, 100f));
        assertEquals(0, GamepadWheel.directions(0f, 0f, 100f));
    }

    @Test public void cardinalDirectionsMatchScreenAxes() {
        assertEquals(GamepadWheel.UP, GamepadWheel.directions(0f, -80f, 100f));
        assertEquals(GamepadWheel.DOWN, GamepadWheel.directions(0f, 80f, 100f));
        assertEquals(GamepadWheel.LEFT, GamepadWheel.directions(-80f, 0f, 100f));
        assertEquals(GamepadWheel.RIGHT, GamepadWheel.directions(80f, 0f, 100f));
    }

    @Test public void diagonalsPressTwoDirections() {
        assertEquals(GamepadWheel.RIGHT | GamepadWheel.DOWN,
                GamepadWheel.directions(60f, 60f, 100f));
        assertEquals(GamepadWheel.LEFT | GamepadWheel.DOWN,
                GamepadWheel.directions(-60f, 60f, 100f));
        assertEquals(GamepadWheel.LEFT | GamepadWheel.UP,
                GamepadWheel.directions(-60f, -60f, 100f));
        assertEquals(GamepadWheel.RIGHT | GamepadWheel.UP,
                GamepadWheel.directions(60f, -60f, 100f));
    }

    @Test public void sectorBoundariesAreStable() {
        double angle = Math.toRadians(22);
        assertEquals(GamepadWheel.RIGHT,
                GamepadWheel.directions((float) Math.cos(angle) * 80f,
                        (float) Math.sin(angle) * 80f, 100f));
        angle = Math.toRadians(23);
        assertEquals(GamepadWheel.RIGHT | GamepadWheel.DOWN,
                GamepadWheel.directions((float) Math.cos(angle) * 80f,
                        (float) Math.sin(angle) * 80f, 100f));
    }

    @Test public void invalidInputHasNoDirection() {
        assertEquals(0, GamepadWheel.directions(Float.NaN, 0f, 100f));
        assertEquals(0, GamepadWheel.directions(0f, Float.POSITIVE_INFINITY, 100f));
        assertEquals(0, GamepadWheel.directions(80f, 0f, 0f));
    }
}
