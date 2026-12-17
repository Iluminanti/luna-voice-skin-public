package local.luna;

public final class TelemetryTextCheck {
    public static void main(String[] args) {
        TelemetryText pct = new TelemetryText();
        require(pct.percent(-1).equals("—"), "unknown level");
        String peak = pct.percent(78);
        require(peak.equals("78%") && peak == pct.percent(78), "reuse unchanged peak");
        require(pct.percent(100).equals("100%"), "changed peak");
        TelemetryText time = new TelemetryText();
        String duration = time.duration(1234);
        require(duration.equals("1.2 s") && duration == time.duration(1249), "reuse same displayed tenth");
        require(time.duration(1250).equals("1.3 s"), "rounding at tenth boundary");
        TelemetryText process = new TelemetryText();
        require(process.process(1550).equals("1.55 s"), "process precision");
        TelemetryText clock = new TelemetryText();
        require(clock.clock(65).equals("01:05"), "clock format");
        require(clock.clock(6000).equals("100:00"), "long clock format");
        System.out.println("LUNA telemetry text caching passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
