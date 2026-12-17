package local.luna;

/** Reveals only received text, smoothing bursty whole-string voice.text updates. */
final class TextReveal {
    private static final float BASE_CODEPOINTS_PER_SECOND = 72f;
    private static final float TARGET_BACKLOG_SECONDS = 1.2f;
    private String source = "";
    private int visible;
    private long last = -1;
    private double credit;

    void reset() { source = ""; visible = 0; last = -1; credit = 0; }

    int advance(String value, long now, boolean animate) {
        if (!value.startsWith(source)) reset();
        boolean wasComplete = visible >= source.length();
        boolean hasNewText = value.length() > source.length();
        source = value;
        if (!animate) {
            visible = value.length();
            last = now;
            credit = 0;
            return visible;
        }
        if (last < 0 || (hasNewText && wasComplete)) {
            last = now;
            credit = 0;
            if (visible < value.length()) visible = value.offsetByCodePoints(visible, 1);
            return visible;
        }
        long elapsed = Math.max(0, now - last);
        last = now;
        int remaining = value.codePointCount(visible, value.length());
        if (remaining == 0) { credit = 0; return visible; }
        float speed = Math.max(BASE_CODEPOINTS_PER_SECOND, remaining / TARGET_BACKLOG_SECONDS);
        credit += elapsed * speed / 1000.0;
        int count = Math.min(remaining, (int) credit);
        if (count > 0) {
            visible = value.offsetByCodePoints(visible, count);
            credit -= count;
        }
        if (visible == value.length()) credit = 0;
        return visible;
    }
}
