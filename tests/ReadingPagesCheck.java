package local.luna;

public final class ReadingPagesCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static int[] lines(int count) {
        int[] edges = new int[count + 1];
        for (int i = 0; i <= count; i++) edges[i] = i * 24;
        return edges;
    }

    public static void main(String[] args) {
        for (int rows : new int[]{2, 8}) {
            ReadingPages pages = new ReadingPages();
            int end = (40 - rows) * 24;
            pages.layout(lines(40), rows * 24, true);
            check(pages.target(end) == end && !pages.advance(20000), "wait for final line");
            pages.settled(20000);
            check(!pages.advance(24499) && pages.target(end) == end, "hold last line");
            long now = 24500;
            for (int first = 0; first < 40; first += rows) {
                check(pages.advance(now) == (first == 0), "reset scroll only at wrap");
                check(pages.target(end) == first * 24, "no skipped lines");
                pages.settled(now);
                now += 4500;
            }
            check(pages.advance(now) && pages.target(end) == 0, "no duplicate final page");
            pages.reset();
            check(pages.needsLayout(rows * 24), "new session");
        }
        ReadingPages pages = new ReadingPages();
        pages.layout(new int[]{0, 20, 45, 70, 91}, 46, false);
        check(pages.target(45) == 0, "reduced motion starts at first page");
        pages.settled(0);
        pages.advance(4500);
        check(pages.target(45) == 45, "variable heights");
        check(pages.needsLayout(47), "resize");
        pages.layout(lines(3), 5, false);
        pages.settled(0);
        pages.advance(4500);
        check(pages.target(67) == 24, "oversize line progresses");

        String text = new String(new char[4000]).replace('\0', 'a');
        for (int fps : new int[]{30, 60, 120}) {
            TextReveal reveal = new TextReveal();
            int visible = 0;
            for (int i = 0; i <= 2 * fps; i++) {
                int next = reveal.advance(text, Math.round(1000f * i / fps), true, true);
                check(next >= visible && next - visible <= 2, "no backlog burst");
                visible = next;
            }
            check(visible >= 75 && visible <= 77, "consistent speed");
            check(reveal.advance(text, 2100, false, true) == 4000, "reduced motion");
        }
        System.out.println("LUNA long replies, reading hold and page boundaries passed");
    }
}
