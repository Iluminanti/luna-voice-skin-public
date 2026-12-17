package local.luna;

/** Reuses formatted telemetry until the displayed value changes. */
final class TelemetryText {
    private long key = Long.MIN_VALUE;
    private String text;

    String percent(int level) {
        if (key != level) {
            key = level;
            text = level < 0 ? "—" : level + "%";
        }
        return text;
    }

    String duration(long millis) {
        long tenths = (Math.max(0, millis) + 50) / 100;
        if (key != tenths) {
            key = tenths;
            text = (tenths / 10) + "." + (tenths % 10) + " s";
        }
        return text;
    }

    String process(long millis) {
        long hundredths = (Math.max(0, millis) + 5) / 10;
        if (key != hundredths) {
            key = hundredths;
            text = (hundredths / 100) + "." + two(hundredths % 100) + " s";
        }
        return text;
    }

    String clock(long seconds) {
        if (key != seconds) {
            key = seconds;
            text = two(seconds / 60) + ":" + two(seconds % 60);
        }
        return text;
    }

    private static String two(long n) { return n < 10 ? "0" + n : Long.toString(n); }
}
