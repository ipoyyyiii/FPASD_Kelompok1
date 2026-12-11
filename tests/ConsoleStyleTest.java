import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Scanner;

public final class ConsoleStyleTest {
    private ConsoleStyleTest() {
    }

    public static void main(String[] args) {
        plainByDefaultSoPipedOutputHasNoEscapeCodes();
        drawsScoreBarsProportionallyAndClamped();
        coloursAndClearsOnlyWhenTheLauncherOptsIn();
        System.out.println("ConsoleStyleTest PASS");
    }

    private static void plainByDefaultSoPipedOutputHasNoEscapeCodes() {
        System.clearProperty(ConsoleStyle.TTY_PROPERTY);
        ConsoleStyle.configureFromSystem();
        assert !ConsoleStyle.interactive();
        assert ConsoleStyle.clearScreen().isEmpty();
        assert ConsoleStyle.red("x").equals("x");

        Player keeper = new Player(1, "Plain Keeper", "GK", 900,
                Map.of("saves", 1.0, "cleanSheets", 1.0, "punches", 1.0));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Main.run(new Scanner("2\n\n1\n1\n1\nM\n0\n"), new PrintStream(bytes, true, StandardCharsets.UTF_8),
                List.of(keeper));
        String output = bytes.toString(StandardCharsets.UTF_8);
        assert output.contains("Plain Keeper");
        assert !output.contains("\033") : "Default output must not contain ANSI escape codes";
    }

    private static void drawsScoreBarsProportionallyAndClamped() {
        assert ConsoleStyle.bar(0.0).equals("░".repeat(10));
        assert ConsoleStyle.bar(100.0).equals("█".repeat(10));
        assert ConsoleStyle.bar(73.6).equals("█".repeat(7) + "░".repeat(3));
        assert ConsoleStyle.bar(150.0).equals("█".repeat(10));
        assert ConsoleStyle.bar(-5.0).equals("░".repeat(10));
        assert ConsoleStyle.roleScoreCell(OptionalDouble.of(73.6)).equals("RS 73.6  ███████░░░");
        assert ConsoleStyle.roleScoreCell(OptionalDouble.of(100.0)).equals("RS 100.0 ██████████");
        assert ConsoleStyle.roleScoreCell(OptionalDouble.empty()).equals("RS unavailable");
    }

    private static void coloursAndClearsOnlyWhenTheLauncherOptsIn() {
        System.setProperty(ConsoleStyle.TTY_PROPERTY, "true");
        try {
            ConsoleStyle.configureFromSystem();
            assert ConsoleStyle.interactive();
            assert ConsoleStyle.clearScreen().equals("\033[H\033[2J");
            if (System.getenv("NO_COLOR") == null) {
                assert ConsoleStyle.byScore(80.0, "x").equals("\033[32mx\033[0m");
                assert ConsoleStyle.byScore(50.0, "x").equals("\033[33mx\033[0m");
                assert ConsoleStyle.byScore(10.0, "x").equals("\033[31mx\033[0m");
            } else {
                assert ConsoleStyle.red("x").equals("x") : "NO_COLOR must disable colours";
            }
        } finally {
            System.clearProperty(ConsoleStyle.TTY_PROPERTY);
            ConsoleStyle.configureFromSystem();
        }
    }
}
