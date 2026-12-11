import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

public final class CatalogueRoleScorerTest {
    private static final List<String> OPTIONAL_HEADERS = List.of(
            "season_goals", "season_xg", "season_saves", "season_clean_sheets",
            "opta_interceptions", "opta_recoveries", "opta_successful_op_crosses",
            "opta_op_chances_created", "opta_progressive_carries", "opta_aerial_duels_won",
            "opta_clearances", "opta_successful_passes", "opta_assists",
            "opta_np_shots_on_target", "opta_np_goals", "opta_goals", "opta_xg",
            "opta_shots_on_target", "opta_mins_played");
    private static final String REQUIRED_HEADERS =
            "player_id,first_name,second_name,team,season_minutes,position_detail";
    private static final String UNLISTED_HEADER = "unlisted_metric";

    private CatalogueRoleScorerTest() {
    }

    public static void main(String[] args) throws IOException {
        importsOnlyTheListedCatalogueMetricsAndPreservesMissingVersusZero();
        rejectsNegativeCatalogueMetricsWithRowAndFieldContext();
        keepsLegacyConstructorsOnTheCanonicalProfile();
        doesNotMixCanonicalAndCatalogueFields();
        rejectsMixedScoringProfiles();
        scoresZeroMetricsButRejectsMissingAndNonFiniteInputs();
        rejectsNegativeCatalogueInputsConstructedDirectly();
        usesTheDocumentedCatalogueWeightsForEverySlot();
        scoresCatalogueStrikersWithOptaMinutesAndTotalFields();
        usesFplMinutesForGoalkeepersAndOptaMinutesForOutfieldPlayers();
        appliesTheUserCutoffToFplMinutesAndDoesNotFallBackForOptaMinutes();
        labelsTheProvisionalMixedSourceProfileInTheConsole();
        System.out.println("CatalogueRoleScorerTest PASS");
    }

    private static void importsOnlyTheListedCatalogueMetricsAndPreservesMissingVersusZero()
            throws IOException {
        Map<String, String> values = new HashMap<>();
        for (int index = 0; index < OPTIONAL_HEADERS.size(); index++) {
            values.put(OPTIONAL_HEADERS.get(index), Integer.toString(index));
        }
        values.put("season_saves", "0");
        values.put("opta_mins_played", "900");
        Path csv = catalogueFile(List.of(row(1, "Zero", "Centre-Forward", 900, values)));
        try {
            Player player = PlayerCsv.loadCatalogue(csv).get(0);
            assert player.scoringProfile() == Player.ScoringProfile.PL_CATALOGUE;
            assert player.metric("saves").equals(OptionalDouble.of(0.0));
            assert player.metric("cleanSheets").equals(OptionalDouble.of(3.0));
            for (int index = 4; index < OPTIONAL_HEADERS.size(); index++) {
                String header = OPTIONAL_HEADERS.get(index);
                assert player.metric(header).isPresent() : "missing imported field " + header;
                assert Double.isFinite(player.metric(header).orElseThrow()) : header;
            }
            assert player.metric("opta_mins_played").equals(OptionalDouble.of(900.0));
            assert player.metric(UNLISTED_HEADER).isEmpty();
        } finally {
            Files.deleteIfExists(csv);
        }
    }

    private static void rejectsNegativeCatalogueMetricsWithRowAndFieldContext() throws IOException {
        for (String header : OPTIONAL_HEADERS) {
            Path csv = catalogueFile(List.of(row(
                    1, "Negative", "Centre-Forward", 900, fields(header, "-0.5"))));
            try {
                try {
                    PlayerCsv.loadCatalogue(csv);
                    throw new AssertionError("Expected negative " + header + " to be rejected");
                } catch (IllegalArgumentException expected) {
                    assert expected.getMessage().contains("row 2") : expected.getMessage();
                    assert expected.getMessage().contains(header) : expected.getMessage();
                    assert expected.getMessage().contains("must not be negative") : expected.getMessage();
                }
            } finally {
                Files.deleteIfExists(csv);
            }
        }
    }

    private static void keepsLegacyConstructorsOnTheCanonicalProfile() {
        Player original = new Player(2, "Canonical", "ST", 900, Map.of());
        Player withPositions = new Player(3, "Canonical positions", "ST", 900, Map.of(), List.of("CF"));
        assert original.scoringProfile() == Player.ScoringProfile.CANONICAL;
        assert withPositions.scoringProfile() == Player.ScoringProfile.CANONICAL;
        assert withPositions.positions().equals(List.of("ST", "CF"));
    }

    private static void doesNotMixCanonicalAndCatalogueFields() throws IOException {
        Player canonical = new Player(4, "Canonical with Opta-like keys", "ST", 900,
                fieldsAsDoubles("opta_goals", 10, "opta_xg", 10, "opta_shots_on_target", 10,
                        "opta_mins_played", 900));
        Path csv = catalogueFile(List.of(strikerRow(5, "Catalogue", 900, 900, 10, 10, 10, 0, 0)));
        try {
            Player catalogue = PlayerCsv.loadCatalogue(csv).get(0);
            assert RoleScorer.score(List.of(canonical), "ST").get(canonical.id()).isEmpty();
            assert RoleScorer.score(List.of(catalogue), "ST").get(catalogue.id()).isPresent();
        } finally {
            Files.deleteIfExists(csv);
        }
    }

    private static void rejectsMixedScoringProfiles() throws IOException {
        Player canonical = new Player(14, "Canonical", "ST", 900,
                fieldsAsDoubles("goals", 1, "xG", 1, "shotsOnTarget", 1));
        Path csv = catalogueFile(List.of(strikerRow(15, "Catalogue", 900, 900, 1, 1, 1, 0, 0)));
        try {
            Player catalogue = PlayerCsv.loadCatalogue(csv).get(0);
            try {
                RoleScorer.score(List.of(canonical, catalogue), "ST");
                throw new AssertionError("Expected mixed scoring profiles to be rejected");
            } catch (IllegalArgumentException expected) {
                assert expected.getMessage().contains("mixed") : expected.getMessage();
                assert expected.getMessage().contains("CANONICAL") : expected.getMessage();
                assert expected.getMessage().contains("PL_CATALOGUE") : expected.getMessage();
            }
        } finally {
            Files.deleteIfExists(csv);
        }
    }

    private static void scoresZeroMetricsButRejectsMissingAndNonFiniteInputs() throws IOException {
        Path csv = catalogueFile(List.of(
                strikerRow(6, "All zero", 900, 900, 0, 0, 0, 0, 0),
                strikerRow(7, "Positive", 900, 900, 1, 1, 1, 0, 0),
                row(8, "Missing shot total", "Centre-Forward", 900,
                        fields("opta_mins_played", "900", "opta_goals", "2", "opta_xg", "2"))));
        try {
            List<Player> players = PlayerCsv.loadCatalogue(csv);
            Map<Integer, OptionalDouble> scores = RoleScorer.score(players, "ST");
            assert close(scores.get(6).orElseThrow(), 0.0);
            assert close(scores.get(7).orElseThrow(), 100.0);
            assert scores.get(8).isEmpty();
        } finally {
            Files.deleteIfExists(csv);
        }

        Player nonFinite = new Player(9, "Non-finite Opta input", "ST", 900,
                fieldsAsDoubles("opta_mins_played", 900,
                        "opta_goals", Double.NaN, "opta_xg", 1, "opta_shots_on_target", 1),
                List.of("ST"), Player.ScoringProfile.PL_CATALOGUE);
        Player nonFiniteDenominator = new Player(13, "Non-finite denominator", "ST", 900,
                fieldsAsDoubles("opta_mins_played", Double.POSITIVE_INFINITY,
                        "opta_goals", 1, "opta_xg", 1, "opta_shots_on_target", 1),
                List.of("ST"), Player.ScoringProfile.PL_CATALOGUE);
        assert RoleScorer.score(List.of(nonFinite), "ST").get(nonFinite.id()).isEmpty();
        assert RoleScorer.score(List.of(nonFiniteDenominator), "ST")
                .get(nonFiniteDenominator.id()).isEmpty();
    }

    private static void rejectsNegativeCatalogueInputsConstructedDirectly() {
        Player zeroMetrics = catalogueStriker(16, 0, 0, 0, 900);
        Player negativeGoals = catalogueStriker(17, -1, 0, 0, 900);
        Player negativeXg = catalogueStriker(18, 0, -1, 0, 900);
        Player negativeShots = catalogueStriker(19, 0, 0, -1, 900);
        Player zeroOptaMinutes = catalogueStriker(20, 1, 1, 1, 0);
        Player negativeOptaMinutes = catalogueStriker(21, 1, 1, 1, -1);

        assert RoleScorer.score(List.of(zeroMetrics), "ST").get(zeroMetrics.id()).isPresent();
        assert RoleScorer.score(List.of(negativeGoals), "ST").get(negativeGoals.id()).isEmpty();
        assert RoleScorer.score(List.of(negativeXg), "ST").get(negativeXg.id()).isEmpty();
        assert RoleScorer.score(List.of(negativeShots), "ST").get(negativeShots.id()).isEmpty();
        assert RoleScorer.score(List.of(zeroOptaMinutes), "ST").get(zeroOptaMinutes.id()).isEmpty();
        assert RoleScorer.score(List.of(negativeOptaMinutes), "ST").get(negativeOptaMinutes.id()).isEmpty();
    }

    private static void usesTheDocumentedCatalogueWeightsForEverySlot() {
        int id = 100;
        for (String slot : List.of(
                "GK", "LB", "RB", "LCB", "RCB", "DM", "DM1", "DM2",
                "LCM", "RCM", "LW", "RW", "CAM", "ST")) {
            List<ExpectedMetric> role = catalogueRole(slot);
            for (ExpectedMetric target : role) {
                Map<String, Double> lowMetrics = new HashMap<>();
                Map<String, Double> highMetrics = new HashMap<>();
                for (ExpectedMetric metric : role) {
                    lowMetrics.put(metric.name(), 1.0);
                    highMetrics.put(metric.name(), 1.0);
                }
                lowMetrics.put(target.name(), 0.0);
                highMetrics.put(target.name(), 2.0);
                if (!"GK".equals(slot)) {
                    lowMetrics.put("opta_mins_played", 900.0);
                    highMetrics.put("opta_mins_played", 900.0);
                }
                String position = positionFor(slot);
                Player low = cataloguePlayer(id++, position, lowMetrics);
                Player high = cataloguePlayer(id++, position, highMetrics);
                Map<Integer, OptionalDouble> scores = RoleScorer.score(List.of(low, high), slot);
                assert close(scores.get(low.id()).orElseThrow(), 50.0 - target.weight() * 50.0)
                        : slot + " " + target.name();
                assert close(scores.get(high.id()).orElseThrow(), 50.0 + target.weight() * 50.0)
                        : slot + " " + target.name();
            }
        }
    }

    private static void scoresCatalogueStrikersWithOptaMinutesAndTotalFields() throws IOException {
        Path csv = catalogueFile(List.of(
                strikerRow(10, "Total high", 900, 1800, 20, 40, 10, 200, 200),
                strikerRow(11, "Total middle", 900, 900, 10, 15, 8.25, 0, 0),
                strikerRow(12, "Total low", 900, 450, 10, 5, 9, 0, 0)));
        try {
            List<Player> players = PlayerCsv.loadCatalogue(csv);
            Map<Integer, OptionalDouble> scores = RoleScorer.score(players, "ST");

            assert close(scores.get(10).orElseThrow(), 35.0);
            assert close(scores.get(11).orElseThrow(), 23.75);
            assert close(scores.get(12).orElseThrow(), 65.0);
            for (OptionalDouble score : scores.values()) {
                assert score.isPresent();
                assert Double.isFinite(score.getAsDouble());
            }
        } finally {
            Files.deleteIfExists(csv);
        }
    }

    private static void usesFplMinutesForGoalkeepersAndOptaMinutesForOutfieldPlayers()
            throws IOException {
        Path gkCsv = catalogueFile(List.of(
                row(20, "FPL low", "Goalkeeper", 900,
                        fields("season_saves", "9", "season_clean_sheets", "0",
                                "opta_mins_played", "90")),
                row(21, "FPL high", "Goalkeeper", 900,
                        fields("season_saves", "10", "season_clean_sheets", "9",
                                "opta_mins_played", "900"))));
        try {
            List<Player> keepers = PlayerCsv.loadCatalogue(gkCsv);
            Map<Integer, OptionalDouble> scores = RoleScorer.score(keepers, "GK");
            assert close(scores.get(20).orElseThrow(), 0.0);
            assert close(scores.get(21).orElseThrow(), 100.0);
        } finally {
            Files.deleteIfExists(gkCsv);
        }
    }

    private static void appliesTheUserCutoffToFplMinutesAndDoesNotFallBackForOptaMinutes()
            throws IOException {
        Path csv = catalogueFile(List.of(
                strikerRow(30, "FPL cutoff", 270, 900, 0, 0, 0, 0, 0),
                strikerRow(31, "Below cutoff", 269, 900, 5, 5, 5, 0, 0),
                row(32, "No Opta denominator", "Centre-Forward", 900,
                        fields("opta_goals", "8", "opta_xg", "8",
                                "opta_shots_on_target", "8")),
                row(33, "Zero Opta denominator", "Centre-Forward", 900,
                        fields("opta_mins_played", "0", "opta_goals", "8", "opta_xg", "8",
                                "opta_shots_on_target", "8"))));
        try {
            List<Player> players = PlayerCsv.loadCatalogue(csv);
            Map<Integer, OptionalDouble> defaultScores = RoleScorer.score(players, "ST");
            Map<Integer, OptionalDouble> relaxedScores = RoleScorer.score(players, "ST", 269);

            assert close(defaultScores.get(30).orElseThrow(), 50.0);
            assert defaultScores.get(31).isEmpty();
            assert defaultScores.get(32).isEmpty();
            assert defaultScores.get(33).isEmpty();
            assert close(relaxedScores.get(30).orElseThrow(), 0.0);
            assert close(relaxedScores.get(31).orElseThrow(), 100.0);
            assert relaxedScores.get(32).isEmpty();
            assert relaxedScores.get(33).isEmpty();
        } finally {
            Files.deleteIfExists(csv);
        }
    }

    private static void labelsTheProvisionalMixedSourceProfileInTheConsole() throws IOException {
        Path csv = catalogueFile(List.of(
                strikerRow(40, "Synthetic One", 900, 900, 1, 1, 1, 0, 0),
                strikerRow(41, "Synthetic Two", 900, 900, 2, 2, 2, 0, 0)));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        var previousIn = System.in;
        var previousOut = System.out;
        try {
            System.setIn(new ByteArrayInputStream("4\n\n0\n".getBytes(StandardCharsets.UTF_8)));
            System.setOut(output);
            Main.main(new String[] {"--catalogue", csv.toString()});
        } finally {
            System.setIn(previousIn);
            System.setOut(previousOut);
            output.close();
            Files.deleteIfExists(csv);
        }
        String text = bytes.toString(StandardCharsets.UTF_8);
        assert text.contains("Proposed catalogue Role Score profile: mixed FPL goalkeeper and Opta outfield fields.");
        assert text.contains("FPL season_minutes remains the eligibility cutoff");
        assert text.contains("outfield per-90 uses opta_mins_played only");
        assert text.contains("opta_np_goals and opta_np_shots_on_target are explicitly non-penalty fields");
        assert text.contains("field definitions and weights are provisional");
    }

    private static String strikerRow(
            int id, String name, int fplMinutes, double optaMinutes,
            double goals, double xg, double shots, double nonPenaltyGoals, double nonPenaltyShots) {
        return row(id, name, "Centre-Forward", fplMinutes, fields(
                "season_goals", "999", "season_xg", "999",
                "opta_mins_played", Double.toString(optaMinutes),
                "opta_goals", Double.toString(goals),
                "opta_xg", Double.toString(xg),
                "opta_shots_on_target", Double.toString(shots),
                "opta_np_goals", Double.toString(nonPenaltyGoals),
                "opta_np_shots_on_target", Double.toString(nonPenaltyShots)));
    }

    private static String row(
            int id, String name, String position, int fplMinutes, Map<String, String> values) {
        StringBuilder row = new StringBuilder()
                .append(id).append(",Synthetic,").append(name).append(",Man Utd,")
                .append(fplMinutes).append(',').append(position);
        for (String header : OPTIONAL_HEADERS) {
            row.append(',').append(values.getOrDefault(header, ""));
        }
        return row.append(",123").toString();
    }

    private static Path catalogueFile(List<String> rows) throws IOException {
        List<String> headers = new ArrayList<>(List.of(REQUIRED_HEADERS.split(",")));
        headers.addAll(OPTIONAL_HEADERS);
        headers.add(UNLISTED_HEADER);
        Path file = Files.createTempFile("synthetic-catalogue-role-score", ".csv");
        List<String> lines = new ArrayList<>();
        lines.add(String.join(",", headers));
        lines.addAll(rows);
        Files.write(file, lines, StandardCharsets.UTF_8);
        return file;
    }

    private static Map<String, String> fields(String... entries) {
        Map<String, String> fields = new HashMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            fields.put(entries[index], entries[index + 1]);
        }
        return fields;
    }

    private static Map<String, Double> fieldsAsDoubles(Object... entries) {
        Map<String, Double> fields = new HashMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            fields.put((String) entries[index], ((Number) entries[index + 1]).doubleValue());
        }
        return fields;
    }

    private static Player cataloguePlayer(int id, String position, Map<String, Double> metrics) {
        return new Player(id, "Synthetic catalogue " + id, position, 900, metrics, List.of(position),
                Player.ScoringProfile.PL_CATALOGUE);
    }

    private static Player catalogueStriker(
            int id, double goals, double xg, double shots, double optaMinutes) {
        return cataloguePlayer(id, "ST", fieldsAsDoubles(
                "opta_goals", goals, "opta_xg", xg,
                "opta_shots_on_target", shots, "opta_mins_played", optaMinutes));
    }

    private static List<ExpectedMetric> catalogueRole(String slot) {
        return switch (slot) {
            case "GK" -> List.of(new ExpectedMetric("saves", 0.60),
                    new ExpectedMetric("cleanSheets", 0.40));
            case "LB", "RB" -> List.of(
                    new ExpectedMetric("opta_interceptions", 0.25),
                    new ExpectedMetric("opta_recoveries", 0.20),
                    new ExpectedMetric("opta_successful_op_crosses", 0.20),
                    new ExpectedMetric("opta_op_chances_created", 0.20),
                    new ExpectedMetric("opta_progressive_carries", 0.15));
            case "LCB", "RCB" -> List.of(
                    new ExpectedMetric("opta_aerial_duels_won", 0.30),
                    new ExpectedMetric("opta_interceptions", 0.25),
                    new ExpectedMetric("opta_clearances", 0.20),
                    new ExpectedMetric("opta_recoveries", 0.15),
                    new ExpectedMetric("opta_successful_passes", 0.10));
            case "DM", "DM1", "DM2" -> List.of(
                    new ExpectedMetric("opta_interceptions", 0.30),
                    new ExpectedMetric("opta_recoveries", 0.25),
                    new ExpectedMetric("opta_successful_passes", 0.20),
                    new ExpectedMetric("opta_progressive_carries", 0.15),
                    new ExpectedMetric("opta_op_chances_created", 0.10));
            case "LCM", "RCM" -> List.of(
                    new ExpectedMetric("opta_op_chances_created", 0.25),
                    new ExpectedMetric("opta_assists", 0.20),
                    new ExpectedMetric("opta_successful_passes", 0.20),
                    new ExpectedMetric("opta_progressive_carries", 0.20),
                    new ExpectedMetric("opta_recoveries", 0.15));
            case "LW", "RW" -> List.of(
                    new ExpectedMetric("opta_op_chances_created", 0.25),
                    new ExpectedMetric("opta_assists", 0.20),
                    new ExpectedMetric("opta_successful_op_crosses", 0.20),
                    new ExpectedMetric("opta_np_shots_on_target", 0.20),
                    new ExpectedMetric("opta_progressive_carries", 0.15));
            case "CAM" -> List.of(
                    new ExpectedMetric("opta_op_chances_created", 0.30),
                    new ExpectedMetric("opta_assists", 0.20),
                    new ExpectedMetric("opta_np_goals", 0.20),
                    new ExpectedMetric("opta_np_shots_on_target", 0.15),
                    new ExpectedMetric("opta_successful_passes", 0.15));
            case "ST" -> List.of(
                    new ExpectedMetric("opta_goals", 0.40),
                    new ExpectedMetric("opta_xg", 0.35),
                    new ExpectedMetric("opta_shots_on_target", 0.25));
            default -> throw new AssertionError("Unexpected slot: " + slot);
        };
    }

    private static String positionFor(String slot) {
        return switch (slot) {
            case "GK" -> "GK";
            case "LB" -> "LWB";
            case "RB" -> "RWB";
            case "LCB" -> "CB";
            case "RCB" -> "RCB";
            case "DM", "DM1", "DM2" -> "CDM";
            case "LCM" -> "CM";
            case "RCM" -> "RCM";
            case "LW" -> "LM";
            case "RW" -> "RM";
            case "CAM" -> "AM";
            case "ST" -> "CF";
            default -> throw new AssertionError("Unexpected slot: " + slot);
        };
    }

    private static boolean close(double actual, double expected) {
        return Math.abs(actual - expected) < 1e-9;
    }

    private record ExpectedMetric(String name, double weight) {
    }
}
