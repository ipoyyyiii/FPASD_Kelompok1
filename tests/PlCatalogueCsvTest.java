import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;

public final class PlCatalogueCsvTest {
    private static final Path FIXTURE = Path.of("tests/fixtures/pl-catalogue-synthetic.csv");

    private PlCatalogueCsvTest() {
    }

    public static void main(String[] args) throws IOException {
        loadsOnlyExactTeamAndPreservesSelectedFields();
        translatesExactPositionDetailLabelsAndPreservesUnknowns();
        unknownSourceLabelsCannotCollideWithEligibleTags();
        rejectsInvalidUnitedRowsAndDuplicateIds();
        keepsTheExistingOneArgumentCliAndRunsCatalogueDatabaseMode();
        showsImportedPlayerStatsAndDistinguishesMissingFromZero();
        showsOnlyActiveRosterWithSupportedAlternatePositions();
        System.out.println("PlCatalogueCsvTest PASS");
    }

    private static void loadsOnlyExactTeamAndPreservesSelectedFields() throws IOException {
        List<Player> players = PlayerCsv.loadCatalogue(FIXTURE);
        assert players.size() == 3;

        Player onana = players.get(0);
        assert onana.id() == 101;
        assert onana.name().equals("Andre, \"The Wall\" Onana");
        assert onana.position().isBlank();
        assert onana.positionDetail().equals("GK");
        assert !Formation.of("4-3-3").eligible(onana, "GK");
        assert onana.positionTm().orElseThrow().equals("Goalkeeper");
        assert onana.positionTmColumnPresent();
        assert onana.minutes() == 900;
        assert onana.metric("goals").equals(OptionalDouble.of(0.0));
        assert onana.metric("xG").equals(OptionalDouble.of(0.0));
        assert onana.metric("saves").equals(OptionalDouble.of(23.0));
        assert onana.metric("cleanSheets").equals(OptionalDouble.of(3.0));

        Player garnacho = players.get(1);
        assert garnacho.position().isBlank();
        assert !Formation.of("4-3-3").eligible(garnacho, "ST");
        assert garnacho.metric("goals").isEmpty();
        assert garnacho.metric("xG").equals(OptionalDouble.of(5.25));
        assert garnacho.metric("saves").isEmpty();
        assert garnacho.metric("cleanSheets").equals(OptionalDouble.of(0.0));

        assert players.get(2).position().isEmpty();
        assert players.get(2).minutes() == 0;
    }

    private static void translatesExactPositionDetailLabelsAndPreservesUnknowns() throws IOException {
        String[] labels = {
                "Goalkeeper", "Left-Back", "Right-Back", "Centre-Back", "Defensive Midfield",
                "Central Midfield", "Left Winger", "Right Winger", "Attacking Midfield", "Centre-Forward"
        };
        String[] expected = {"GK", "LB", "RB", "CB", "DM", "CM", "LW", "RW", "CAM", "ST"};
        StringBuilder csv = new StringBuilder(
                "player_id,first_name,second_name,team,season_minutes,position_detail,position_tm\n");
        for (int index = 0; index < labels.length; index++) {
            csv.append(200 + index).append(",Test,Player,Man Utd,90,")
                    .append(labels[index]).append(",Goalkeeper\n");
        }
        csv.append("210,Test,Unknown,Man Utd,90,Unmapped Role,Forward\n")
                .append("211,Test,Blank,Man Utd,90,,Forward\n");

        Path file = Files.createTempFile("pl-catalogue-positions", ".csv");
        try {
            Files.writeString(file, csv, StandardCharsets.UTF_8);
            List<Player> players = PlayerCsv.loadCatalogue(file);
            assert players.size() == 12;
            for (int index = 0; index < expected.length; index++) {
                assert players.get(index).position().equals(expected[index])
                        : labels[index] + " should translate to " + expected[index];
            }
            assert players.get(10).position().isBlank();
            assert players.get(11).position().isEmpty();
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void unknownSourceLabelsCannotCollideWithEligibleTags() throws IOException {
        String csv = "player_id,first_name,second_name,team,season_minutes,position_detail,position_tm\n"
                + "220,Synthetic,Striker,Man Utd,900,ST,Forward\n"
                + "221,Synthetic,Midfielder,Man Utd,900,DM,Forward\n"
                + "222,Synthetic,Keeper,Man Utd,900,GK,Forward\n"
                + "223,Synthetic,Known Striker,Man Utd,900,Centre-Forward,Forward\n"
                + "224,Synthetic,Known Keeper,Man Utd,900,Goalkeeper,Forward\n";
        Path file = Files.createTempFile("pl-catalogue-tag-collision", ".csv");
        try {
            Files.writeString(file, csv, StandardCharsets.UTF_8);
            List<Player> players = PlayerCsv.loadCatalogue(file);
            Formation formation = Formation.of("4-3-3");

            for (int index = 0; index < 3; index++) {
                Player unknown = players.get(index);
                String rawLabel = List.of("ST", "DM", "GK").get(index);
                assert unknown.positionDetail().equals(rawLabel);
                assert unknown.position().isBlank();
                assert !isEligibleInAnySlot(unknown)
                        : "Unsupported source label " + rawLabel + " must not grant eligibility";
            }
            assert players.get(3).position().equals("ST");
            assert formation.eligible(players.get(3), "ST");
            assert players.get(4).position().equals("GK");
            assert formation.eligible(players.get(4), "GK");

            String output = invokeMain(new String[] {"--catalogue", file.toString()}, "5\n0\n");
            assert output.contains("position_detail=\"ST\" (tag blank)");
            assert output.contains("position_detail=\"DM\" (tag blank)");
            assert output.contains("position_detail=\"GK\" (tag blank)");
            assert output.contains("position_detail=\"Centre-Forward\" (tag ST)");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void rejectsInvalidUnitedRowsAndDuplicateIds() throws IOException {
        expectInvalid("player_id,first_name,second_name,team,season_minutes,position_detail\n"
                + "201,Test,Player,Man Utd,not-an-int,GK\n", "season_minutes");
        expectInvalid("player_id,first_name,second_name,team,season_minutes,position_detail,season_goals\n"
                + "201,Test,Player,Man Utd,90,GK,not-a-number\n", "season_goals");
        expectInvalid("player_id,first_name,second_name,team,season_minutes,position_detail\n"
                + "201,Test,Player,Man Utd,90,GK\n"
                + "201,Duplicate,Player,Man Utd,120,ST\n", "duplicate player ID");
        expectInvalid("player_id,first_name,second_name,team,season_minutes,position_detail\n"
                + "201,\"Broken,Player,Man Utd,90,GK\n", "unclosed quoted value");
        expectInvalid("player_id,first_name,second_name,team,season_minutes,position_detail\n"
                + "201,Test,Player,Man Utd,90,GK,extra\n", "row has 7 fields; expected 6");
    }

    private static void keepsTheExistingOneArgumentCliAndRunsCatalogueDatabaseMode() throws IOException {
        String catalogueOutput = invokeMain(new String[] {"--catalogue", FIXTURE.toString()}, "2\n\n0\n");
        assert catalogueOutput.contains("RED DEVIL TACTICAL LAB");
        assert catalogueOutput.contains("Player database (3 players)");
        assert catalogueOutput.contains("Position");
        assert catalogueOutput.contains("Goals");
        assert catalogueOutput.contains("CS = clean sheets | - = unavailable");
        assert catalogueOutput.lines().anyMatch(line ->
                line.matches("#101\\s+Andre, \"The Wall\" Onana\\s+-\\s+900\\s+0\\s+0\\s+23\\s+3"));
        assert !catalogueOutput.contains("position_detail=");
        assert !catalogueOutput.contains("opta_mins_played");
        assert catalogueOutput.contains("5. Review optional player positions");

        String infoOutput = invokeMain(new String[] {"--catalogue", FIXTURE.toString()}, "4\n\n0\n");
        assert infoOutput.contains("caller-supplied CSV expected in pl-catalogue players.csv format");
        assert infoOutput.contains("file identity, source, season, capture date, and reuse rights are not verified");
        assert !infoOutput.contains("pl-catalogue 2026/27");
        assert infoOutput.contains("Blank or unsupported inputs remain missing");
        assert infoOutput.contains("do not verify player versatility or slot eligibility");
        assert infoOutput.contains("Raw position_tm labels are retained as unverified catalogue source labels");
        assert !infoOutput.contains("No position_tm labels are available for review in the loaded player list.");

        String legacyOutput = invokeMain(
                new String[] {"tests/fixtures/players-synthetic.csv"}, "2\n\n4\n\n0\n");
        assert legacyOutput.contains("CSV argument: tests/fixtures/players-synthetic.csv");
        assert legacyOutput.contains("Player database");
        assert !legacyOutput.contains("expected in pl-catalogue players.csv format");
    }

    private static void showsImportedPlayerStatsAndDistinguishesMissingFromZero() throws IOException {
        Path file = Files.createTempFile("catalogue-stats", ".csv");
        try {
            Files.writeString(file, """
                    player_id,first_name,second_name,team,season_minutes,position_detail,opta_mins_played,opta_clearances,opta_interceptions
                    101,Synthetic,Defender,Man Utd,820,Centre-Back,830,51,0
                    """);
            String output = invokeMain(new String[] {"--catalogue", file.toString()}, "3\n999\n#101\n\n0\n");
            assert output.contains("No player with that ID.");
            assert output.contains("#101 Synthetic Defender");
            assert output.contains("FPL season minutes: 820");
            assert output.contains("Opta minutes: 830");
            assert output.contains("Clearances: 51");
            assert output.contains("Interceptions: 0");
            assert output.contains("Successful passes: unavailable");
            assert output.contains("Goodbye.");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void showsOnlyActiveRosterWithSupportedAlternatePositions() throws IOException {
        Path dir = Files.createTempDirectory("catalogue-active-roster");
        Path stats = dir.resolve("players.csv");
        Path roster = dir.resolve("players.roster.csv");
        try {
            Files.writeString(stats, """
                    player_id,first_name,second_name,team,season_minutes,position_detail,position_tm,opta_mins_played
                    101,Synthetic,Flexible,Man Utd,330,Central Midfield,Defensive Midfield,332
                    102,Synthetic,Loan,Man Utd,900,Goalkeeper,Goalkeeper,900
                    103,Synthetic,Defensive,Man Utd,232,Defensive Midfield,Defensive Midfield,235
                    """);
            Files.writeString(roster, """
                    id,catalogue_id,name,positions
                    101,101,Synthetic Flexible,CM|DM
                    103,103,Synthetic Defensive,DM
                    900045,,Synthetic Keeper,GK
                    """);
            String output = invokeMain(new String[] {"--catalogue", stats.toString()},
                    "2\n\n3\n#900045\n\n1\n2\nM\n0\n");
            assert output.contains("Player database (3 players)");
            assert !output.contains("Synthetic Loan");
            assert output.lines().anyMatch(line -> line.matches("#101\\s+Synthetic Flexible\\s+CM/DM\\s+330.*"));
            assert output.contains("FPL season minutes: unavailable");
            assert !output.contains("5. Review optional player positions");
            assert !output.contains("4-2-3-1 needs two different defensive midfielders");
            assert output.contains("Slot GK — 0 eligible candidate(s)");

            Files.writeString(roster, "id,catalogue_id,name,positions\n101,999,Unknown Match,CM\n");
            String invalid = invokeMain(new String[] {"--catalogue", stats.toString()}, "2\n\n0\n");
            assert invalid.contains("catalogue_id") && invalid.contains("unused player in the snapshot");
            assert !invalid.contains("Player database");
        } finally {
            Files.deleteIfExists(roster);
            Files.deleteIfExists(stats);
            Files.deleteIfExists(dir);
        }
    }

    private static String invokeMain(String[] args, String input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        var previousIn = System.in;
        var previousOut = System.out;
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(output);
            Main.main(args);
        } finally {
            System.setIn(previousIn);
            System.setOut(previousOut);
            output.close();
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static void expectInvalid(String contents, String detail) throws IOException {
        Path file = Files.createTempFile("pl-catalogue-invalid", ".csv");
        try {
            Files.writeString(file, contents, StandardCharsets.UTF_8);
            try {
                PlayerCsv.loadCatalogue(file);
                throw new AssertionError("Expected invalid catalogue CSV containing " + detail);
            } catch (IllegalArgumentException expected) {
                assert expected.getMessage().contains(detail) : expected.getMessage();
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static boolean isEligibleInAnySlot(Player player) {
        for (String formationName : List.of("4-3-3", "4-2-3-1")) {
            Formation formation = Formation.of(formationName);
            for (String slot : formation.slots()) {
                if (formation.eligible(player, slot)) {
                    return true;
                }
            }
        }
        return false;
    }
}
