import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;

public class PlayerCsvTest {
    public static void main(String[] args) throws IOException {
        List<Player> players = PlayerCsv.load(Path.of("tests/fixtures/players-synthetic.csv"));
        assert players.size() == 2;
        assert players.get(0).id() == 1;
        assert players.get(0).name().equals("Synthetic, \"Player\"");
        assert players.get(0).metric("goals").equals(OptionalDouble.of(0.0));
        assert players.get(0).metric("xG").isEmpty();
        assert players.get(1).minutes() == 270;
        assert players.get(1).metric("xG").equals(OptionalDouble.of(1.25));

        Player signedMetricPlayer = load("id,name,position,minutes,goalDifference\n"
                + "3,Signed,CM,90,-0.5\n").get(0);
        assert signedMetricPlayer.metric("goalDifference").equals(OptionalDouble.of(-0.5));

        Player bomPlayer = load("\uFEFFid,name,position,minutes\n"
                + "4,BOM,CM,90\n").get(0);
        assert bomPlayer.id() == 4;

        List<Player> multilinePlayers = load("id,name,position,minutes\n"
                + "5,\"Multi\nLine\",ST,90\n"
                + "6,Next,CM,120\n");
        assert multilinePlayers.get(0).name().equals("Multi\nLine");
        assert multilinePlayers.get(1).name().equals("Next");

        expectInvalid("id,name,position,minutes\n"
                + "7,\"Multi\nLine\",ST,90\n"
                + "8,Next,CM,not-an-integer\n", "row 4", "minutes");

        expectInvalid("id,name,position,minutes,goals\n1,Player,ST,90\n", "row 2", "goals");
        expectInvalid("id,name,position,minutes,goals\n1,Player,ST,90,not-a-number\n",
                "row 2", "goals");
        expectInvalid("id,name,position,minutes,goals\n1,Player,ST,-1,0\n",
                "row 2", "minutes");
        expectInvalid("id,name,position,minutes,goals\n1,Player,ST,90,NaN\n",
                "row 2", "goals");
        expectInvalid("id,name,position,minutes\n-1,Player,ST,90\n", "row 2", "id");
        expectInvalid("id,name,position,minutes\n1,,ST,90\n", "row 2", "name");
        expectInvalid("id,name,minutes\n1,Player,90\n", "row 1", "position");
        expectInvalid("id,name,position,minutes\n1,Player,ST,90\n1,Other,CM,120\n",
                "row 3", "id");
        expectInvalid("id,name,position,minutes,goals,goals\n", "row 1", "goals");
        expectInvalid("id,name,position,minutes\n1,Player\"oops,ST,90\n",
                "row 2", "field");
        expectInvalid("id,name,position,minutes\n1,\"Player\"oops,ST,90\n",
                "row 2", "field");

        Path directory = Files.createTempDirectory("player-csv-test");
        try {
            Path missingFile = directory.resolve("missing.csv");
            try {
                PlayerCsv.load(missingFile);
                throw new AssertionError("Expected IOException for missing file");
            } catch (IOException expected) {
                // Expected: absent input is a file error, not an empty dataset.
            }
        } finally {
            Files.deleteIfExists(directory);
        }

        System.out.println("PlayerCsvTest PASS");
    }

    private static List<Player> load(String contents) throws IOException {
        Path file = Files.createTempFile("player-csv", ".csv");
        try {
            Files.writeString(file, contents, StandardCharsets.UTF_8);
            return PlayerCsv.load(file);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void expectInvalid(String contents, String row, String field) throws IOException {
        Path file = Files.createTempFile("player-csv-invalid", ".csv");
        try {
            Files.writeString(file, contents, StandardCharsets.UTF_8);
            try {
                PlayerCsv.load(file);
                throw new AssertionError("Expected invalid CSV containing " + field);
            } catch (IllegalArgumentException expected) {
                String message = expected.getMessage().toLowerCase();
                assert message.contains(row);
                assert message.contains(field.toLowerCase());
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
