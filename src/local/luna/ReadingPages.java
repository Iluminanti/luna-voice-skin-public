package local.luna;

/** Start a reading cycle only after the final line has settled. */
final class ReadingPages {
    static final long HOLD_MS = 4500;
    private int[] offsets;
    private int height, page;
    private long deadline;

    void reset() { offsets = null; }

    boolean needsLayout(int available) { return offsets == null || height != available; }

    // boundaries contains each line top and one sentinel at the end of the layout.
    void layout(int[] boundaries, int available, boolean startAtEnd) {
        height = available;
        int lines = boundaries.length - 1;
        int count = 0;
        for (int first = 0; first < lines;) {
            int top = boundaries[first];
            boundaries[count++] = top;
            if (boundaries[lines] - top <= height) break;
            int next = first + 1;
            while (next < lines && boundaries[next + 1] - top <= height) next++;
            first = next;
        }
        offsets = java.util.Arrays.copyOf(boundaries, count);
        page = startAtEnd ? -1 : 0;
        deadline = Long.MAX_VALUE;
    }

    int target(int bottom) { return page < 0 ? bottom : offsets[page]; }
    long deadline() { return deadline; }

    boolean advance(long now) {
        if (now < deadline) return false;
        page = (page + 1) % offsets.length;
        deadline = Long.MAX_VALUE;
        return page == 0;
    }

    void settled(long now) {
        if (deadline == Long.MAX_VALUE && offsets.length > 1) deadline = now + HOLD_MS;
    }
}
