package local.luna;

public final class RadarMotionCheck {
    public static void main(String[] args) {
        require(RadarMotion.delayedPulse(0) == -250 && RadarMotion.delayedPulse(249) == -1
            && RadarMotion.delayedPulse(250) == 0, "voice pulses begin after the 250 ms delay");
        RadarMotion motion = new RadarMotion();
        motion.step(1000, "listening", 0, true, true);
        motion.step(1100, "listening", .8f, true, true);
        require(motion.speechElapsed(1100) == 0 && motion.level() > 0, "speech triggers cue and level");
        float angle = motion.outer(), level = motion.level();
        motion.step(1132, "processing", 0, true, true);
        require(motion.commandElapsed(1132) == 0, "processing confirms command");
        require(motion.outer() >= angle && motion.outer() - angle < 2, "rotation continues at phase change");
        require(motion.level() > 0 && motion.level() < level, "voice release is gradual");
        motion.step(1164, "responding", .6f, true, true);
        require(motion.responseElapsed(1164) == 0, "response cue");
        require(motion.switchElapsed(1164) == Long.MAX_VALUE, "first response uses burst, not repeat sweep");
        motion.step(1196, "idle", 0, true, true);
        require(motion.tailElapsed(1196) == 0, "response tail");
        motion.step(1228, "listening", 1, false, true);
        require(motion.level() == 0, "disabled reactive ignores voice");
        require(motion.switchElapsed(1228) == 0, "later RX starts repeat sweep");
        float stationary = motion.outer();
        motion.step(1260, "listening", 1, true, false);
        require(motion.outer() == stationary, "system reduced motion stops orbit");
        require(motion.rx() == 1 && motion.tx() == .5f, "RX phase target balance");
        for (int i = 0; i < 1000; i++) {
            float position = (i + .5f) / 10f;
            require(!(visible(RadarMotion.RELAY_RX, position) && visible(RadarMotion.RELAY_TX, position)),
                "relay colors do not overlap");
        }
        float[] rxPattern = new float[4], txPattern = new float[4];
        for (int step = 0; step <= 100; step++) {
            float t = step / 100f;
            RadarMotion.mixPattern(RadarMotion.RELAY_RX, RadarMotion.THINK_RX, t, rxPattern);
            RadarMotion.mixPattern(RadarMotion.RELAY_TX, RadarMotion.THINK_TX, t, txPattern);
            for (int i = 0; i < 1000; i++) {
                float position = (i + .5f) / 10f;
                require(!(visible(rxPattern, position) && visible(txPattern, position)), "transition preserves relay gap");
            }
        }
        RadarMotion balance = new RadarMotion();
        for (int i = 0; i <= 30; i++) balance.step(i * 100, "listening", 0, true, true);
        require(Math.abs(balance.rx() - 1) < .001f && Math.abs(balance.tx() - .5f) < .001f, "RX 100/50 balance");
        for (int i = 31; i <= 61; i++) balance.step(i * 100, "processing", 0, true, true);
        require(Math.abs(balance.rx() - .75f) < .001f && Math.abs(balance.tx() - .75f) < .001f, "processing 75/75 balance");
        require(balance.thinking() > .99f && balance.rxCell() < .001f, "thinking pattern and cell fade settle");
        for (int i = 62; i <= 92; i++) balance.step(i * 100, "responding", 0, true, true);
        require(Math.abs(balance.rx() - .5f) < .001f && Math.abs(balance.tx() - 1) < .001f, "TX 50/100 balance");
        RadarMotion orbit = new RadarMotion();
        orbit.step(0, "responding", 0, true, true);
        for (int i = 1; i <= 100; i++) orbit.step(i * 100, "responding", 0, true, true);
        require(Math.abs(orbit.outer() - 200) < .1f, "outer orbit uses 18 second period");
        RadarMotion first = new RadarMotion(), second = new RadarMotion();
        first.startSession(1777); second.startSession(1777);
        require(first.outer() == second.outer() && first.reverse() == second.reverse()
            && first.inner() == second.inner(), "seeded sessions use repeatable independent offsets");
        float initialOuter = first.outer(), initialReverse = first.reverse();
        first.step(0, "listening", .2f, true, true);
        first.step(100, "processing", .2f, true, true);
        float outerTravel = (first.outer() - initialOuter + 360) % 360;
        float reverseTravel = (initialReverse - first.reverse() + 360) % 360;
        require(outerTravel > 1.6f && outerTravel < 2.2f, "outer orbit uses approved 17–21 s range");
        require(reverseTravel > .9f && reverseTravel < 1.5f, "reverse orbit uses approved 26–32 s range");
        first.startSession(1777);
        require(first.speechElapsed(200) == Long.MAX_VALUE && first.switchElapsed(200) == Long.MAX_VALUE,
            "new session clears event cues");
        System.out.println("LUNA radar timing and geometry passed");
    }
    private static boolean visible(float[] pattern, float position) {
        float at = 0;
        for (int i = 0; i < pattern.length; i++) {
            float end = at + pattern[i];
            if (position >= at && position < end) return (i & 1) == 0;
            at = end;
        }
        return false;
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
