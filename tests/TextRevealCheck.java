package local.luna;

public final class TextRevealCheck {
    public static void main(String[] args) {
        TextReveal reveal = new TextReveal();
        String first = "Computer, status report from the bridge.";
        require(reveal.advance(first, 1000, true) == 1, "starts one character at a time");
        int partial = reveal.advance(first, 1100, true);
        require(partial > 1 && partial < first.length(), "does not reveal a complete incoming sentence at once");
        String longer = first + " All systems operational.";
        int appended = reveal.advance(longer, 1200, true);
        require(appended > partial && appended < longer.length(), "appended chunks join the same reveal");
        require(reveal.advance(longer, 5000, true) == longer.length(), "backlog eventually completes");
        require(reveal.advance("Corrected", 6000, true) == 1, "replaced text starts a new reveal");
        reveal.reset();
        String emoji = "🚀 online";
        require(reveal.advance(emoji, 0, true) == 2, "does not split a surrogate pair");
        require(reveal.advance(emoji, 1, false) == emoji.length(), "disabled animation shows all text");
        reveal.reset();
        require(reveal.advance(first, 0, true) == 1, "new session resets progress");
        String longText = new String(new char[4000]).replace('\0', 'a');
        reveal.reset();
        reveal.advance(longText, 0, true);
        require(reveal.advance(longText, 1500, true) == longText.length(), "large backlog catches up promptly");
        System.out.println("LUNA streamed text reveal passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
