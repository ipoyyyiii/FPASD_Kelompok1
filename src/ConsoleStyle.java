import java.util.Locale;

/**
 * Optional terminal styling: ANSI colours and screen clearing.
 *
 * Styling is off unless the launcher sets {@code -Drdtl.tty=true} (run.sh does this only
 * when stdin and stdout are both a terminal), so piped input, redirected output and tests
 * always receive plain text. Colours also respect the NO_COLOR convention.
 *
 * {@code -Drdtl.ascii=true} swaps box-drawing and block characters for plain ASCII, for
 * Windows consoles whose code page or font cannot show them.
 */
final class ConsoleStyle {
    static final String TTY_PROPERTY = "rdtl.tty";
    private static final String RESET = "\033[0m";
    private static final int BAR_WIDTH = 10;

    static final String ASCII_PROPERTY = "rdtl.ascii";

    private static boolean interactive;
    private static boolean colour;
    private static boolean ascii;

    private ConsoleStyle() {
    }

    static void configureFromSystem() {
        interactive = Boolean.getBoolean(TTY_PROPERTY);
        colour = interactive && System.getenv("NO_COLOR") == null;
        ascii = Boolean.getBoolean(ASCII_PROPERTY);
    }

    /** Runs the action with colours off, e.g. to render text for a file. */
    static <T> T plain(java.util.function.Supplier<T> action) {
        boolean previous = colour;
        colour = false;
        try {
            return action.get();
        } finally {
            colour = previous;
        }
    }

    /** The Unicode glyph, or its ASCII stand-in when ASCII mode is on. */
    static String glyph(String unicode, String asciiFallback) {
        return ascii ? asciiFallback : unicode;
    }

    /** True when the screen may be cleared between steps. */
    static boolean interactive() {
        return interactive;
    }

    static String clearScreen() {
        return interactive ? "\033[H\033[2J" : "";
    }

    static String red(String text) {
        return paint("1;31", text);
    }

    static String green(String text) {
        return paint("32", text);
    }

    static String yellow(String text) {
        return paint("33", text);
    }

    static String bold(String text) {
        return paint("1", text);
    }

    static String dim(String text) {
        return paint("2", text);
    }

    /** Colours text by Role Score band: 70+ green, 40+ yellow, below 40 red. */
    static String byScore(double roleScore, String text) {
        if (roleScore >= 70.0) {
            return paint("32", text);
        }
        return roleScore >= 40.0 ? paint("33", text) : paint("31", text);
    }

    /** Fixed-width cell such as "RS 73.6  ███████░░░", or "RS unavailable". */
    static String roleScoreCell(java.util.OptionalDouble roleScore) {
        if (roleScore.isEmpty()) {
            return dim("RS unavailable");
        }
        double value = roleScore.getAsDouble();
        String number = String.format(Locale.ROOT, "%-8s", String.format(Locale.ROOT, "RS %.1f", value));
        return byScore(value, number + " " + bar(value));
    }

    static String bar(double roleScore) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(100.0, roleScore)) / 100.0 * BAR_WIDTH);
        return glyph("█", "#").repeat(filled) + glyph("░", ".").repeat(BAR_WIDTH - filled);
    }

    private static String paint(String code, String text) {
        return colour ? "\033[" + code + "m" + text + RESET : text;
    }
}
