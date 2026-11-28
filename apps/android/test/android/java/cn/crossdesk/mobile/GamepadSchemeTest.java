package cn.crossdesk.mobile;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GamepadSchemeTest {
    @Test public void defaultSchemeHasFiveExpectedKeys() {
        GamepadScheme.Scheme scheme = GamepadScheme.defaults();
        assertEquals(5, scheme.keys.size());
        assertEquals(GamepadScheme.Type.WHEEL, scheme.keys.get(0).type);
        assertTrue(scheme.keys.get(0).free);
        assertEquals(0x57, scheme.keys.get(0).up);
        assertEquals(0x41, scheme.keys.get(0).left);
        assertEquals(0x53, scheme.keys.get(0).down);
        assertEquals(0x44, scheme.keys.get(0).right);
        assertEquals(GamepadScheme.Type.MOUSE, scheme.keys.get(1).type);
        assertEquals(1, scheme.keys.get(1).button);
        assertEquals(GamepadScheme.Type.MOUSE, scheme.keys.get(2).type);
        assertEquals(2, scheme.keys.get(2).button);
        assertEquals(0x20, scheme.keys.get(3).code);
        assertEquals(0x10, scheme.keys.get(4).code);
    }

    @Test public void jsonRoundTripPreservesEditableFields() {
        GamepadScheme.Scheme source = GamepadScheme.defaults();
        source.keys.get(0).label = "移动";
        source.keys.get(0).x = .22f;
        source.keys.get(0).size = 166f;
        source.keys.get(0).opacity = .42f;
        source.keys.get(1).sensitivity = 1.7f;
        source.keys.get(0).free = false;
        GamepadScheme.Scheme restored = GamepadScheme.parse(source.toJson());
        assertEquals(source.keys.size(), restored.keys.size());
        GamepadScheme.Key wheel = restored.keys.get(0);
        assertEquals("移动", wheel.label);
        assertEquals(.22f, wheel.x, .0001f);
        assertEquals(166f, wheel.size, .0001f);
        assertEquals(.42f, wheel.opacity, .0001f);
        assertEquals(1.7f, restored.keys.get(1).sensitivity, .0001f);
        assertFalse(wheel.free);
    }

    @Test public void malformedJsonFallsBackToDefaults() {
        assertEquals(5, GamepadScheme.parse("{not-json").keys.size());
        assertEquals(5, GamepadScheme.parse("{\"keys\":{}}").keys.size());
    }

    @Test public void emptySchemeRoundTripsWithoutRestoringDefaults() {
        GamepadScheme.Scheme empty = new GamepadScheme.Scheme(new java.util.ArrayList<>());
        GamepadScheme.Scheme restored = GamepadScheme.parse(empty.toJson());
        assertTrue(restored.keys.isEmpty());
    }

    @Test public void oneInvalidKeyDoesNotDiscardValidKeys() throws Exception {
        JSONObject valid = new JSONObject(GamepadScheme.defaults().toJson())
                .getJSONArray("keys").getJSONObject(0);
        JSONObject invalid = new JSONObject();
        invalid.put("type", "KEY");
        invalid.put("x", .5);
        invalid.put("y", .5);
        invalid.put("size", 64);
        invalid.put("opacity", .3);
        JSONArray keys = new JSONArray();
        keys.put(valid);
        keys.put(invalid);
        GamepadScheme.Scheme scheme = GamepadScheme.parse(
                new JSONObject().put("keys", keys).toString());
        assertEquals(1, scheme.keys.size());
        assertEquals(GamepadScheme.Type.WHEEL, scheme.keys.get(0).type);
    }

    @Test public void numericFieldsAreClamped() throws Exception {
        GamepadScheme.Key key = new GamepadScheme.Key();
        key.type = GamepadScheme.Type.LOOK;
        key.x = -4f;
        key.y = 8f;
        key.size = 500f;
        key.opacity = 0f;
        key.sensitivity = 99f;
        JSONObject object = key.toJson();
        GamepadScheme.Key restored = GamepadScheme.Key.fromJson(object);
        assertEquals(0f, restored.x, .0001f);
        assertEquals(1f, restored.y, .0001f);
        assertEquals(200f, restored.size, .0001f);
        assertEquals(.1f, restored.opacity, .0001f);
        assertEquals(5f, restored.sensitivity, .0001f);
    }

    @Test public void nonFiniteFieldsRejectTheKey() throws Exception {
        JSONObject object = new JSONObject();
        object.put("type", "LOOK");
        object.put("x", "NaN");
        object.put("y", .5);
        object.put("size", 64);
        object.put("opacity", .3);
        assertNull(GamepadScheme.Key.fromJson(object));
    }

    @Test public void keyNamesCoverCommonKeys() {
        assertEquals("W", GamepadScheme.codeName(0x57));
        assertEquals("Space", GamepadScheme.codeName(0x20));
        assertEquals("Shift", GamepadScheme.codeName(0x10));
        assertEquals("Num0", GamepadScheme.codeName(0x60));
        assertEquals("F12", GamepadScheme.codeName(0x7B));
    }
}
