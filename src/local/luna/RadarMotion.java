package local.luna;

/** Continuous radar timing independent of drawing and host callback timing. */
final class RadarMotion {
    // Same-radius relay patterns; their visible intervals must not overlap.
    static final float[] RELAY_RX = {22, 24, 18, 36};
    static final float[] RELAY_TX = {0, 31, 10, 59};
    static final float[] THINK_RX = {19, 45, 27, 9};
    static final float[] THINK_TX = {0, 28, 27, 45};
    private long last = -1, phaseStarted, speechStarted = -1, responseStarted = -1, commandStarted = -1, tailStarted = -1, switchStarted = -1;
    private String phase = "";
    private float envelope, rate = 1, outer, reverse, inner, rx = .75f, tx = .75f, thinking, rxCell, txCell;
    private boolean speechShown, voiceSeen;

    void step(long now, String next, float level, boolean reactive, boolean animate) {
        if (last < 0) { last = now; phaseStarted = now; }
        float dt = Math.min(120, Math.max(0, now - last));
        last = now;
        if (!next.equals(phase)) {
            String previous = phase;
            phase = next;
            phaseStarted = now;
            speechShown = false;
            speechStarted = responseStarted = commandStarted = tailStarted = -1;
            if ("listening".equals(previous) && "processing".equals(next)) commandStarted = now;
            if ("processing".equals(previous) && "responding".equals(next)) responseStarted = now;
            if ("responding".equals(previous) && "idle".equals(next)) tailStarted = now;
            if ("listening".equals(next) || "responding".equals(next)) {
                if (voiceSeen && responseStarted < 0) switchStarted = now;
                voiceSeen = true;
            }
        }
        float target = reactive && ("listening".equals(next) || "responding".equals(next))
            ? clamp(level) : 0;
        if (!reactive) envelope = 0;
        else if (!animate) envelope = target;
        else envelope += (target - envelope) * approach(dt, target > envelope ? 100 : 420);
        if (animate && reactive && "listening".equals(next) && target > .02f && !speechShown) {
            speechShown = true;
            speechStarted = now;
        }
        float targetRx = "listening".equals(next) ? 1 : "responding".equals(next) ? .5f : .75f;
        float targetTx = "responding".equals(next) ? 1 : "listening".equals(next) ? .5f : .75f;
        float targetRate = "idle".equals(next) ? .25f : "processing".equals(next) ? .55f : 1;
        if (animate) {
            float smoothing = approach(dt, 300);
            rx += (targetRx - rx) * smoothing;
            tx += (targetTx - tx) * smoothing;
            rate += (targetRate - rate) * approach(dt, 400);
            thinking += (("processing".equals(next) ? 1f : 0f) - thinking) * approach(dt, 180);
            rxCell += (("listening".equals(next) ? 1f : 0f) - rxCell) * approach(dt, 100);
            txCell += (("responding".equals(next) ? 1f : 0f) - txCell) * approach(dt, 100);
            outer = wrap(outer + dt * 360f / 18000f * rate);
            reverse = wrap(reverse - dt * 360f / 28000f * rate);
            inner = wrap(inner + dt * 360f / 12000f * rate);
        } else {
            rx = targetRx;
            tx = targetTx;
            thinking = "processing".equals(next) ? 1 : 0;
            rxCell = "listening".equals(next) ? 1 : 0;
            txCell = "responding".equals(next) ? 1 : 0;
        }
    }

    float level() { return envelope; }
    float rx() { return rx; }
    float tx() { return tx; }
    float outer() { return outer; }
    float reverse() { return reverse; }
    float inner() { return inner; }
    float thinking() { return thinking; }
    float rxCell() { return rxCell; }
    float txCell() { return txCell; }
    static void mixPattern(float[] from, float[] to, float amount, float[] result) {
        for (int i = 0; i < result.length; i++) result[i] = from[i] + (to[i] - from[i]) * amount;
    }
    long phaseElapsed(long now) { return Math.max(0, now - phaseStarted); }
    long speechElapsed(long now) { return age(now, speechStarted); }
    long commandElapsed(long now) { return age(now, commandStarted); }
    long responseElapsed(long now) { return age(now, responseStarted); }
    long tailElapsed(long now) { return age(now, tailStarted); }
    long switchElapsed(long now) { return age(now, switchStarted); }
    private static long age(long now, long since) { return since < 0 ? Long.MAX_VALUE : Math.max(0, now - since); }
    private static float wrap(float value) { return (value % 360 + 360) % 360; }
    private static float clamp(float value) { return Math.max(0, Math.min(1, value)); }
    private static float approach(float dt, float ms) { return 1 - (float) Math.exp(-dt / ms); }
}
