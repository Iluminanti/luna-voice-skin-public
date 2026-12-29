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
        return advance(value, now, animate, false);
    }

    int advance(String value, long now, boolean animate, boolean multiPage) {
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
        float speed = multiPage ? BASE_CODEPOINTS_PER_SECOND : Math.max(BASE_CODEPOINTS_PER_SECOND, remaining / TARGET_BACKLOG_SECONDS);
        credit += elapsed * speed / 1000.0;
        // A large backlog must catch up without paying for each punctuation mark.
        if (credit >= remaining + 4 && remaining > 100) {
            visible = value.length();
            remaining = 0;
        }
        while (remaining > 0 && credit >= 1) {
            double cost = 1;
            if (remaining <= 100 && visible > 0 && Character.isWhitespace(value.charAt(visible))) {
                char previous = value.charAt(visible - 1);
                if (".!?…".indexOf(previous) >= 0) cost += 4;
                else if (",;:".indexOf(previous) >= 0) cost += 2;
            }
            if (credit < cost) break;
            visible = value.offsetByCodePoints(visible, 1);
            remaining--;
            credit -= cost;
        }
        if (visible == value.length()) credit = 0;
        return visible;
    }
}
