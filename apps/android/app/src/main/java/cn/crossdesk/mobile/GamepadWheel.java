package cn.crossdesk.mobile;

final class GamepadWheel {
    static final int UP = 1;
    static final int DOWN = 2;
    static final int LEFT = 4;
    static final int RIGHT = 8;

    private GamepadWheel() { }

    static int directions(float dx, float dy, float radius) {
        if (!(radius > 0f) || !Float.isFinite(dx) || !Float.isFinite(dy)) return 0;
        float length = (float) Math.hypot(dx, dy);
        if (length < radius * .15f || length == 0f) return 0;
        double angle = Math.atan2(dy, dx);
        if (angle < 0) angle += Math.PI * 2;
        int sector = ((int) Math.floor(angle / (Math.PI / 4) + .5)) & 7;
        return switch (sector) {
            case 0 -> RIGHT;
            case 1 -> RIGHT | DOWN;
            case 2 -> DOWN;
            case 3 -> DOWN | LEFT;
            case 4 -> LEFT;
            case 5 -> LEFT | UP;
            case 6 -> UP;
            default -> RIGHT | UP;
        };
    }
}
