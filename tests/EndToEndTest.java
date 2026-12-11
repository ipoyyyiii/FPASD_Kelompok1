import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
                "GK (#101 Synthetic GK High) -> LCB (#131 Synthetic CB High A)"
                        + " -> DM (#141 Synthetic DM High A) -> LCM (#151 Synthetic CM High A)"
                        + " -> ST (#170 Synthetic ST Low)");
        verifyFormation(players, "formation-4231-input.txt", "4-2-3-1",
                Map.ofEntries(Map.entry("GK", 101), Map.entry("LB", 111), Map.entry("LCB", 131),
                        Map.entry("RCB", 132), Map.entry("RB", 121), Map.entry("DM1", 141),
                        Map.entry("DM2", 142), Map.entry("LW", 161), Map.entry("CAM", 191),
                        Map.entry("RW", 181), Map.entry("ST", 170)),
                "GK (#101 Synthetic GK High) -> LCB (#131 Synthetic CB High A)"
                        + " -> LB (#111 Synthetic LB High) -> LW (#161 Synthetic LW High)"
                        + " -> ST (#170 Synthetic ST Low)");
        System.out.println("EndToEndTest PASS");
    }

    private static void verifyFormation(
            List<Player> players, String inputFile, String formation,
            Map<String, Integer> expectedIds, String expectedRoute) throws IOException {
        String input = Files.readString(Path.of("tests/fixtures", inputFile), StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            Main.run(new Scanner(input), out, players);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);

        assert output.contains("Formation: " + formation);
        assert output.contains("STARTING XI ANDA");
        assert output.contains("Catatan: simulasi koneksi");
        assert output.contains("Terjangkau dari kiper :");
        assert output.contains("Tidak terjangkau     : Tidak ada");
        assert output.contains("Total biaya model: 50.0");
        String compactRoute = expectedRoute.replaceAll(" \\([^)]*\\)", "");
        assert output.contains(compactRoute);
        assert !output.contains("observed chemistry:");
        assert !output.contains("FTS");

        Set<Integer> selectedIds = new HashSet<>();
        int selectedRows = 0;
        int candidateLists = 0;
        for (String line : output.split("\\R")) {
            Matcher row = Pattern.compile(
                    "^(?:Kiper|Belakang|Tengah|Depan)?\\s+(\\w+)\\s+#(\\d+)\\s+.*\\s+([0-9]+\\.[0-9]+)$").matcher(line);
            if (row.matches()) {
                String slot = row.group(1);
                int id = Integer.parseInt(row.group(2));
                assert expectedIds.get(slot) == id : line;
                selectedIds.add(id);
                assert row.group(3).equals(slot.equals("ST") ? "0.0" : "100.0") : line;
                selectedRows++;
            }
            if (line.startsWith("Showing ")) {
                Matcher matcher = TOP_CANDIDATES.matcher(line);
                assert matcher.matches() : line;
                assert Integer.parseInt(matcher.group(1)) <= 3 : line;
                assert Integer.parseInt(matcher.group(1)) <= Integer.parseInt(matcher.group(2)) : line;
                candidateLists++;
            }
        }
        assert selectedRows == 11 : "expected 11 selected rows, got " + selectedRows;
        assert candidateLists == 11 : "expected one candidate list per slot, got " + candidateLists;
        assert selectedIds.size() == 11 : "selected player IDs must be unique";
        // Selected non-ST scores are 100: their edges cost 0; the final 100/0
        // compatibility edge costs 100 - ((100 + 0) / 2) = 50.
    }
}
