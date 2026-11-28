package cn.crossdesk.mobile;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class GamepadScheme {
    static final String PREF_SCHEME = "gameScheme";
    static final String PREF_ENABLED = "gameMode";

    enum Type { KEY, MOUSE, LOOK, WHEEL }

    static final class Key {
        Type type;
        int code;
        int button;
        String label = "";
        float x = .5f;
        float y = .5f;
        float size = 64f;
        float opacity = .3f;
        float sensitivity = 1f;
        boolean free = true;
        int up;
        int down;
        int left;
        int right;

        Key() { }

        Key(Key other) {
            type = other.type;
            code = other.code;
            button = other.button;
            label = other.label;
            x = other.x;
            y = other.y;
            size = other.size;
            opacity = other.opacity;
            sensitivity = other.sensitivity;
            free = other.free;
            up = other.up;
            down = other.down;
            left = other.left;
            right = other.right;
        }

        JSONObject toJson() throws JSONException {
            JSONObject object = new JSONObject();
            object.put("type", type.name());
            object.put("code", code);
            object.put("button", button);
            object.put("label", label);
            object.put("x", x);
            object.put("y", y);
            object.put("size", size);
            object.put("opacity", opacity);
            object.put("sensitivity", sensitivity);
            object.put("free", free);
            object.put("up", up);
            object.put("down", down);
            object.put("left", left);
            object.put("right", right);
            return object;
        }

        static Key fromJson(JSONObject object) {
            Type parsedType;
            try {
                parsedType = Type.valueOf(object.getString("type"));
            } catch (JSONException | IllegalArgumentException error) {
                return null;
            }
            float parsedX = number(object, "x");
            float parsedY = number(object, "y");
            float parsedSize = number(object, "size");
            float parsedOpacity = number(object, "opacity");
            float parsedSensitivity = object.has("sensitivity")
                    ? number(object, "sensitivity") : 1f;
            if (!Float.isFinite(parsedX) || !Float.isFinite(parsedY)
                    || !Float.isFinite(parsedSize) || !Float.isFinite(parsedOpacity)
                    || !Float.isFinite(parsedSensitivity)) return null;
            Key key = new Key();
            key.type = parsedType;
            key.code = object.optInt("code", 0);
            key.button = object.optInt("button", 0);
            key.label = object.optString("label", "");
            if (key.label.length() > 24) key.label = key.label.substring(0, 24);
            key.x = clamp(parsedX, 0f, 1f);
            key.y = clamp(parsedY, 0f, 1f);
            key.size = clamp(parsedSize, 40f, 200f);
            key.opacity = clamp(parsedOpacity, .1f, 1f);
            key.sensitivity = clamp(parsedSensitivity, .2f, 5f);
            key.free = object.optBoolean("free", true);
            key.up = object.optInt("up", 0);
            key.down = object.optInt("down", 0);
            key.left = object.optInt("left", 0);
            key.right = object.optInt("right", 0);
            if (key.type == Type.KEY && !validCode(key.code)) return null;
            if (key.type == Type.MOUSE && (key.button < 1 || key.button > 3)) return null;
            if (key.type == Type.WHEEL && (!validCode(key.up) || !validCode(key.down)
                    || !validCode(key.left) || !validCode(key.right))) return null;
            return key;
        }

        private static boolean validCode(int code) {
            return code > 0 && code <= 0xFF;
        }

        private static float number(JSONObject object, String name) {
            double value = object.optDouble(name, Double.NaN);
            return Float.isFinite((float) value) ? (float) value : Float.NaN;
        }
    }

    static final class Scheme {
        final List<Key> keys;

        Scheme(List<Key> keys) {
            this.keys = keys;
        }

        Scheme copy() {
            List<Key> copied = new ArrayList<>(keys.size());
            for (Key key : keys) copied.add(new Key(key));
            return new Scheme(copied);
        }

        String toJson() {
            try {
                JSONArray array = new JSONArray();
                for (Key key : keys) array.put(key.toJson());
                return new JSONObject().put("keys", array).toString();
            } catch (JSONException error) {
                return defaults().toJson();
            }
        }

        static Scheme parse(String raw) {
            if (raw == null || raw.isEmpty()) return defaults();
            try {
                JSONObject root = new JSONObject(raw);
                JSONArray array = root.getJSONArray("keys");
                List<Key> parsed = new ArrayList<>();
                for (int index = 0; index < array.length(); index++) {
                    JSONObject object = array.optJSONObject(index);
                    if (object == null) continue;
                    Key key = Key.fromJson(object);
                    if (key != null) parsed.add(key);
                }
                if (array.length() == 0) return new Scheme(parsed);
                return parsed.isEmpty() ? defaults() : new Scheme(parsed);
            } catch (JSONException error) {
                return defaults();
            }
        }
    }

    static Scheme load(SharedPreferences preferences) {
        return Scheme.parse(preferences.getString(PREF_SCHEME, ""));
    }

    static void save(SharedPreferences preferences, Scheme scheme) {
        preferences.edit().putString(PREF_SCHEME, scheme.toJson()).apply();
    }

    static Scheme defaults() {
        List<Key> keys = new ArrayList<>();
        Key wheel = new Key();
        wheel.type = Type.WHEEL;
        wheel.x = .17f;
        wheel.y = .80f;
        wheel.size = 150f;
        wheel.opacity = .3f;
        wheel.free = true;
        wheel.up = 0x57;
        wheel.down = 0x53;
        wheel.left = 0x41;
        wheel.right = 0x44;
        keys.add(wheel);

        Key left = mouse(1, .88f, .72f);
        Key right = mouse(2, .74f, .84f);
        keys.add(left);
        keys.add(right);

        Key jump = new Key();
        jump.type = Type.KEY;
        jump.code = 0x20;
        jump.x = .90f;
        jump.y = .52f;
        jump.size = 64f;
        keys.add(jump);

        Key sprint = new Key();
        sprint.type = Type.KEY;
        sprint.code = 0x10;
        sprint.x = .78f;
        sprint.y = .60f;
        sprint.size = 64f;
        keys.add(sprint);
        return new Scheme(keys);
    }

    private static Key mouse(int button, float x, float y) {
        Key key = new Key();
        key.type = Type.MOUSE;
        key.button = button;
        key.x = x;
        key.y = y;
        key.size = 72f;
        return key;
    }

    static String codeName(int code) {
        if (code >= 0x41 && code <= 0x5A) return String.valueOf((char) code);
        if (code >= 0x30 && code <= 0x39) return String.valueOf((char) code);
        if (code >= 0x70 && code <= 0x7B) return "F" + (code - 0x6F);
        if (code >= 0x60 && code <= 0x69) return "Num" + (code - 0x60);
        return switch (code) {
            case 0x08 -> "Backspace";
            case 0x09 -> "Tab";
            case 0x0D -> "Enter";
            case 0x1B -> "Esc";
            case 0x20 -> "Space";
            case 0x21 -> "PageUp";
            case 0x22 -> "PageDown";
            case 0x23 -> "End";
            case 0x24 -> "Home";
            case 0x25 -> "Left";
            case 0x26 -> "Up";
            case 0x27 -> "Right";
            case 0x28 -> "Down";
            case 0x2D -> "Insert";
            case 0x2E -> "Delete";
            case 0x5B -> "LWin";
            case 0x5C -> "RWin";
            case 0x90 -> "NumLock";
            case 0x91 -> "ScrollLock";
            case 0xA0 -> "LShift";
            case 0xA1 -> "RShift";
            case 0xA2 -> "LCtrl";
            case 0xA3 -> "RCtrl";
            case 0xA4 -> "LAlt";
            case 0xA5 -> "RAlt";
            case 0xBA -> ";";
            case 0xBB -> "=";
            case 0xBC -> ",";
            case 0xBD -> "-";
            case 0xBE -> ".";
            case 0xBF -> "/";
            case 0xC0 -> "`";
            case 0xDB -> "[";
            case 0xDC -> "\\";
            case 0xDD -> "]";
            case 0xDE -> "'";
            case 0x6A -> "*";
            case 0x6B -> "+";
            case 0x6C -> "NumEnter";
            case 0x6D -> "Num-";
            case 0x6E -> "Num.";
            case 0x6F -> "Num/";
            case 0x10 -> "Shift";
            case 0x11 -> "Ctrl";
            case 0x12 -> "Alt";
            default -> "0x" + Integer.toHexString(code);
        };
    }

    static final int[] KEY_CODES = buildKeyCodes();

    private static int[] buildKeyCodes() {
        return new int[]{
                0x41,0x42,0x43,0x44,0x45,0x46,0x47,0x48,0x49,0x4A,0x4B,0x4C,0x4D,
                0x4E,0x4F,0x50,0x51,0x52,0x53,0x54,0x55,0x56,0x57,0x58,0x59,0x5A,
                0x30,0x31,0x32,0x33,0x34,0x35,0x36,0x37,0x38,0x39,
                0x70,0x71,0x72,0x73,0x74,0x75,0x76,0x77,0x78,0x79,0x7A,0x7B,
                0x08,0x09,0x0D,0x1B,0x20,0x21,0x22,0x23,0x24,0x25,0x26,0x27,0x28,
                0x2D,0x2E,0x10,0x11,0x12,0x5B,0x90,0x91,
                0x60,0x61,0x62,0x63,0x64,0x65,0x66,0x67,0x68,0x69,
                0x6A,0x6B,0x6C,0x6D,0x6E,0x6F,
                0xBA,0xBB,0xBC,0xBD,0xBE,0xBF,0xC0,0xDB,0xDC,0xDD,0xDE
        };
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }

    private GamepadScheme() { }
}
