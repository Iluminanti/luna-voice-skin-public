package local.luna;

public final class SmoothScrollCheck {
    public static void main(String[] args) {
        SmoothScroll scroll = new SmoothScroll();
        require(scroll.advance(100, 0, true) == 0, "begins at the current position");
        float first = scroll.advance(100, 16, true);
        require(first > 0 && first < 100, "moves smoothly towards a new line");
        float second = scroll.advance(100, 32, true);
        require(second > first && second < 100, "continues without overshooting");
        require(scroll.advance(0, 48, true) < second, "follows a changed target");
        require(scroll.advance(80, 64, false) == 80, "reduced motion is immediate");
        scroll.reset();
        require(scroll.advance(100, 80, true) == 0, "new session resets position");
        System.out.println("LUNA smooth readout scrolling passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
