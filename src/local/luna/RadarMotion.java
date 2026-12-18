package local.luna;

/** Continuous radar timing independent of drawing and host callback timing. */
final class RadarMotion {
    static final long VOICE_PULSE_DELAY_MS = 160;
    static long delayedPulse(long age) { return age - VOICE_PULSE_DELAY_MS; }
    // Same-radius relay patterns; their visible intervals must not overlap.
    static final float[] RELAY_RX = {22, 24, 18, 36};
    static final float[] RELAY_TX = {0, 31, 10, 59};
    static final float[] THINK_RX = {19, 45, 27, 9};
    static final float[] THINK_TX = {0, 28, 27, 45};
    private long last = -1, phaseStarted, speechStarted = -1, responseStarted = -1, commandStarted = -1, tailStarted = -1, switchStarted = -1;
    private String phase = "";
    private float envelope, rate = 1, outer, reverse, inner, rx = .75f, tx = .75f, thinking, rxCell, txCell;
    private float outerPeriod = 18000, reversePeriod = 28000, innerPeriod = 12000, driftOffset;
    private float elapsed, lock, heart, tempo = 1;
    private float recoil;
    private long transferStarted = -1;
    private boolean speechShown, voiceSeen;

    void startSession(long seed) {
        java.util.Random random = new java.util.Random(seed);
        outerPeriod = 17000 + random.nextFloat() * 4000;
        outer = random.nextFloat() * 360;
        reversePeriod = 26000 + random.nextFloat() * 6000;
        reverse = -random.nextFloat() * 360;
        innerPeriod = 11000 + random.nextFloat() * 3000;
        inner = random.nextFloat() * 360;
        driftOffset = random.nextFloat() * 18000;
        tempo = .88f + .24f * random.nextFloat();
        transferStarted = -1;
        recoil = 0;
        elapsed = lock = heart = 0;
        last = -1;
        phaseStarted = 0;
        phase = "";
        speechStarted = responseStarted = commandStarted = tailStarted = switchStarted = -1;
        envelope = thinking = rxCell = txCell = 0;
        rate = 1;
        rx = tx = .75f;
        speechShown = voiceSeen = false;
    }

    void step(long now, String next, float level, boolean reactive, boolean animate) {
        if (last < 0) { last = now; phaseStarted = now; }
        float dt = Math.min(120, Math.max(0, now - last));
        last = now;
        if (!next.equals(phase)) {
            String previous = phase;
            boolean reply = "responding".equals(next);
            boolean direct = reply && "listening".equals(previous);
            if (direct || ("listening".equals(previous) && "processing".equals(next)))
                transferStarted = now;
            else if (!reply) transferStarted = -1;
            recoil = previous.isEmpty() || "idle".equals(next) ? 0 : reply ? -1 : 1;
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
            elapsed += dt;
            float age = now - phaseStarted;
            lock = "processing".equals(next) ? clamp(age / 220) * clamp((1050 - age) / 380) : 0;
            float t = elapsed * tempo + driftOffset;
            float travel = dt * 360f * rate;
            outer = wrap(outer + travel * speed(outerPeriod, t, 5000, rxCell));
            reverse = wrap(reverse - travel * speed(reversePeriod, t, 6700, 0));
            inner = wrap(inner + travel * speed(innerPeriod, t, 3900, txCell));
            heart = (heart + dt / (2150 + 175 * wave(t, 9300))) % 1;
        } else {
            rx = targetRx;
            tx = targetTx;
            thinking = "processing".equals(next) ? 1 : 0;
            rxCell = "listening".equals(next) ? 1 : 0;
            txCell = "responding".equals(next) ? 1 : 0;
        }
    }

    private static float wave(float time, float period) {
        return (float) Math.sin(time * 2 * Math.PI / period);
    }

    private float speed(float period, float time, float cycle, float channel) {
        float free = (1 + .25f * wave(time, cycle) + .52f * envelope * channel) / period;
        // Match angular speeds briefly without snapping angles or reversing direction.
        return free + (1f / 16000 - free) * lock;
    }

    float beat() {
        return pulse(.13f, .13f) + .62f * pulse(.32f, .10f);
    }

    private float pulse(float center, float width) {
        float v = clamp(1 - Math.abs(heart - center) / width);
        return v * v * (3 - 2 * v);
    }

    private float packetClock() { return elapsed * tempo + driftOffset; }
    float packet() { return (packetClock() % 3100) / 1650; }
    boolean orangePacket() { return packetClock() % 6200 >= 3100; }
    float tilt() { return 7 * envelope + 11 * thinking; }
    static float boot(long age, int delay, boolean animate) {
        if (!animate) return 1;
        float t = clamp((age - delay) / 260f);
        return t * t * (3 - 2 * t);
    }

    static float bootPulse(long age, boolean animate) {
        if (!animate) return 0;
        return flash(age, 260) + .55f * flash(age - 600, 220);
    }

    float breathing() { return .005f * wave(packetClock(), 5400); }

    float inertia(long now) {
        float t = clamp(phaseElapsed(now) / 680f);
        return recoil * 3.5f * (float) Math.sin(2 * Math.PI * t) * (1 - t);
    }

    private static float flash(float age, float width) {
        if (age <= 0 || age >= width) return 0;
        float v = 1 - Math.abs(2 * age / width - 1);
        return v * v * (3 - 2 * v);
    }

    // Ring 0 is innermost. The blue cue can finish across a fast RX -> TX handoff.
    float incoming(long now, int ring) {
        long start = transferStarted >= 0 ? transferStarted : speechStarted;
        return flash(delayedPulse(age(now, start)) - (2 - ring) * 90, 300);
    }

    float outgoing(long now, int ring) {
        if (!"responding".equals(phase)) return 0;
        long start = transferStarted < 0 ? phaseStarted : Math.max(phaseStarted, transferStarted + 480);
        return flash(delayedPulse(now - start) - ring * 90, 340);
    }

    float activity(int ring) {
        if ("idle".equals(phase)) return 0;
        return flash((packetClock() + ring * 1130) % (3700 + ring * 450), 530);
    }

    float settle(long now) { return 1 - clamp(tailElapsed(now) / 1100f); }
    float lockStrength() { return lock; }

    float level() { return envelope; }
    float rx() { return rx; }
    float tx() { return tx; }
    float outer() { return outer; }
    float reverse() { return reverse; }
    float inner() { return inner; }
    float driftOffset() { return driftOffset; }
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
