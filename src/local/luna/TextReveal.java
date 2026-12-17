package local.luna;

/** Reveals only received text, smoothing bursty whole-string voice.text updates. */
final class TextReveal {
    private static final long INITIAL_BUFFER_MS = 200;
    private static final float BASE_CODEPOINTS_PER_SECOND = 42f;
    private static final float TARGET_BACKLOG_SECONDS = 2.4f;
    private String source = "";
    private int visible;
    private int remaining;
    private long last = -1;
    private long bufferStarted = -1;
    private boolean primed;
    private double credit;

    void reset() { source = ""; visible = 0; remaining = 0; last = -1; bufferStarted = -1; primed = false; credit = 0; }

    int advance(String value, long now, boolean animate) {
        boolean wasComplete = visible >= source.length();
        boolean hasNewText = false;
        if (value != source && !value.equals(source)) {
            if (!value.startsWith(source)) { reset(); wasComplete = true; }
            hasNewText = value.length() > source.length();
            source = value;
            remaining = value.codePointCount(visible, value.length());
        }
        if (!animate) {
            visible = value.length();
            remaining = 0;
            primed = true;
            last = now;
            credit = 0;
            return visible;
        }
        if (!primed && !value.isEmpty()) {
            if (bufferStarted < 0) bufferStarted = now;
            if (now - bufferStarted < INITIAL_BUFFER_MS) return visible;
            primed = true;
            last = now;
            credit = 0;
            if (remaining > 0) { visible = value.offsetByCodePoints(visible, 1); remaining--; }
            return visible;
        }
        if (last < 0 || (hasNewText && wasComplete)) {
            last = now;
            credit = 0;
            if (visible < value.length()) { visible = value.offsetByCodePoints(visible, 1); remaining--; }
            return visible;
        }
        long elapsed = Math.max(0, now - last);
        last = now;
        if (remaining == 0) { credit = 0; return visible; }
        float speed = Math.max(BASE_CODEPOINTS_PER_SECOND, remaining / TARGET_BACKLOG_SECONDS);
        credit += elapsed * speed / 1000.0;
        int count = Math.min(remaining, (int) credit);
        if (count > 0) {
            visible = value.offsetByCodePoints(visible, count);
            credit -= count;
            remaining -= count;
        }
        if (visible == value.length()) credit = 0;
        return visible;
    }
}
