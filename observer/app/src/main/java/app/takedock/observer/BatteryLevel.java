package app.takedock.observer;

final class BatteryLevel {
    private BatteryLevel() {}

    static Integer percent(boolean present, int level, int scale) {
        if (!present || scale <= 0 || level < 0 || level > scale) return null;
        return (int) Math.round(100.0 * level / scale);
    }
}
