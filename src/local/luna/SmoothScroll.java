package local.luna;

/** Eases a readout toward its current target without restarting on each text update. */
final class SmoothScroll {
    private float offset;
    private long last = -1;

    void reset() { offset = 0; last = -1; }

    float advance(float target, long now, boolean animate) {
        if (!animate) { offset = target; last = now; return offset; }
        if (last < 0) { last = now; return offset; }
        long elapsed = Math.min(100, Math.max(0, now - last));
        last = now;
        offset += (target - offset) * (1f - (float) Math.exp(-elapsed / 180f));
        if (Math.abs(target - offset) < .25f) offset = target;
        return offset;
    }
}
