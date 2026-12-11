import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EndToEndTest {
    private static final Path PLAYERS = Path.of("tests/fixtures/demo-players-synthetic.csv");
    private static final Pattern TOP_CANDIDATES =
            Pattern.compile("Showing (\\d+) of (\\d+) candidates \\(highest RS first\\)\\.");

    private EndToEndTest() {
    }

    public static void main(String[] args) throws IOException {
        List<Player> players = PlayerCsv.load(PLAYERS);
        assert players.size() == 23;
        for (Player player : players) {
            assert player.name().startsWith("Synthetic ");
        }

        verifyFormation(players, "formation-433-input.txt", "4-3-3",
                Map.ofEntries(Map.entry("GK", 101), Map.entry("LB", 111), Map.entry("LCB", 131),
                        Map.entry("RCB", 132), Map.entry("RB", 121), Map.entry("DM", 141),
                        Map.entry("LCM", 151), Map.entry("RCM", 152), Map.entry("LW", 161),
                        Map.entry("ST", 170), Map.entry("RW", 181)),
                List.of("GK #101 Synthetic GK High", "LCB #131 Synthetic CB High A",
                        "DM #141 Synthetic DM High A", "LCM #151 Synthetic CM High A",
                        "ST #170 Synthetic ST Low"));
        verifyFormation(players, "formation-4231-input.txt", "4-2-3-1",
                Map.ofEntries(Map.entry("GK", 101), Map.entry("LB", 111), Map.entry("LCB", 131),
                        Map.entry("RCB", 132), Map.entry("RB", 121), Map.entry("DM1", 141),
                        Map.entry("DM2", 142), Map.entry("LW", 161), Map.entry("CAM", 191),
                        Map.entry("RW", 181), Map.entry("ST", 170)),
                List.of("GK #101 Synthetic GK High", "LCB #131 Synthetic CB High A",
                        "LB #111 Synthetic LB High", "LW #161 Synthetic LW High",
                        "ST #170 Synthetic ST Low"));
        System.out.println("EndToEndTest PASS");
    }

    private static void verifyFormation(
            List<Player> players, String inputFile, String formation,
            Map<String, Integer> expectedIds, List<String> expectedRoute) throws IOException {
        String input = Files.readString(Path.of("tests/fixtures", inputFile), StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            Main.run(new Scanner(input), out, players);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);

        assert output.contains("Formation: " + formation);
        assert output.contains("Starting XI complete: 11 distinct players");
        assert output.contains("Estimated compatibility graph (provisional; not observed chemistry");
        assert output.contains("Reachable from GK: 11/11 players");
        assert output.contains("Unreachable from GK: none");
        assert output.contains("Minimum-cost route GK -> ST (cost 50.0):");
        assert !output.contains("observed chemistry:");
        assert !output.contains("FTS");

        // The route is printed one stop per line, in order, after its heading.
        List<String> routeLines = new ArrayList<>();
        boolean inRoute = false;
        for (String line : output.split("\\R")) {
            if (line.contains("Minimum-cost route GK -> ST")) {
                inRoute = true;
                continue;
            }
            if (inRoute) {
                if (line.isBlank()) {
                    break;
                }
                routeLines.add(line.replace("↓", "").trim().replaceAll(" +", " "));
            }
        }
        assert routeLines.equals(expectedRoute) : routeLines;

        int candidateLists = 0;
        for (String line : output.split("\\R")) {
            if (line.startsWith("Showing ")) {
                Matcher matcher = TOP_CANDIDATES.matcher(line);
                assert matcher.matches() : line;
                assert Integer.parseInt(matcher.group(1)) <= 3 : line;
                assert Integer.parseInt(matcher.group(1)) <= Integer.parseInt(matcher.group(2)) : line;
                candidateLists++;
            }
        }
        assert candidateLists == 11 : "expected one candidate list per slot, got " + candidateLists;

        List<String[]> rows = selectedRows(output);
        Set<String> selectedIds = new HashSet<>();
        for (String[] row : rows) {
            selectedIds.add(row[1]);
            assert row[2].equals(row[0].equals("ST") ? "0.0" : "100.0") : String.join(" ", row);
        }
        assert rows.size() == 11 : "expected 11 selected rows, got " + rows.size();
        assert selectedIds.size() == 11 : "selected player IDs must be unique";
        for (Map.Entry<String, Integer> selection : expectedIds.entrySet()) {
            assert rows.stream().anyMatch(row -> row[0].equals(selection.getKey())
                    && row[1].equals(Integer.toString(selection.getValue()))) : selection;
        }
        assert output.contains("Average RS: 90.9 (all 11 players)");
        // Selected non-ST scores are 100: their edges cost 0; the final 100/0
        // compatibility edge costs 100 - ((100 + 0) / 2) = 50.
    }

    /** Rows of the "Selected XI" table as {slot, playerId, roleScoreText}. */
    private static List<String[]> selectedRows(String output) {
        List<String[]> rows = new ArrayList<>();
        boolean inTable = false;
        for (String line : output.split("\\R")) {
            if (line.contains(" Selected XI ")) {
                inTable = true;
                continue;
            }
            if (!inTable) {
                continue;
            }
            if (line.trim().startsWith("Average RS")) {
                break;
            }
            String[] tokens = line.trim().split(" +");
            if (tokens.length < 2 || !tokens[1].startsWith("#")) {
                continue;
            }
            String score = line.substring(line.indexOf("RS ") + 3).trim().split(" ")[0];
            rows.add(new String[] {tokens[0], tokens[1].substring(1), score});
        }
        return rows;
    }
}
