import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

public class FormationScoreTest {
    public static void main(String[] args) {
        scoresStrikersWithPer90NormalizationAndRoleWeights();
        scoresEveryDefinedSlotRole();
        returnsUnavailableForIneligibleIncompleteAndBelowCutoffPlayers();
        appliesRelaxedCutoffAcrossTheFullRoleCohort();
        rejectsNonpositiveScoringCutoffs();
        equalMetricsScoreFiftyAndResultsAreImmutable();
        handlesEmptyAndSinglePlayerScoreCohorts();
        handlesExtremeFiniteMetricsWithoutOverflow();
        rejectsInvalidSlotsAndDuplicateIds();
        System.out.println("FormationScoreTest PASS");
    }

    private static void scoresStrikersWithPer90NormalizationAndRoleWeights() {
        Player first = player(1, "ST", 1800, metrics(20, 40, 10));
        Player second = player(2, "CF", 900, metrics(10, 15, 8.25));
        Player third = player(3, "ST", 450, metrics(10, 5, 9));
        Player incompleteOutlier = player(4, "ST", 900,
                Map.of("goals", 1_000_000.0, "shotsOnTarget", 1_000_000.0));
        Player ineligibleOutlier = player(5, "CM", 900, metrics(1_000_000, 1_000_000, 1_000_000));
        Player belowCutoffOutlier = player(6, "ST", 269, metrics(1_000_000, 1_000_000, 1_000_000));

        Map<Integer, OptionalDouble> scores = RoleScorer.score(
                List.of(first, second, third, incompleteOutlier, ineligibleOutlier, belowCutoffOutlier), "ST");

        // Per-90 values: (1, 2, .5), (1, 1.5, .825), and (2, 1, 1.8).
        // The second player normalizes to (0, 50, 25): .40*0 + .35*50 + .25*25 = 23.75.
        assert close(scores.get(1).orElseThrow(), 35.0);
        assert close(scores.get(2).orElseThrow(), 23.75);
        assert close(scores.get(3).orElseThrow(), 65.0);
        assert scores.get(4).isEmpty();
        assert scores.get(5).isEmpty();
        assert scores.get(6).isEmpty();
        assert scores.size() == 6;
    }

    private static void scoresEveryDefinedSlotRole() {
        for (String formationName : List.of("4-3-3", "4-2-3-1")) {
            for (String slot : Formation.of(formationName).slots()) {
                List<String> requiredMetrics = roleMetrics(slot);
                String eligiblePosition = positionFor(slot);
                Player lower = player(100, eligiblePosition, 900, valuedMetrics(requiredMetrics, 1));
                Player higher = player(101, eligiblePosition, 900, valuedMetrics(requiredMetrics, 2));

                Map<Integer, OptionalDouble> scores = RoleScorer.score(List.of(lower, higher), slot);
                assert scores.get(lower.id()).isPresent() : slot;
                assert close(scores.get(lower.id()).orElseThrow(), 0.0) : slot;
                assert close(scores.get(higher.id()).orElseThrow(), 100.0) : slot;
            }
        }
    }

    private static void returnsUnavailableForIneligibleIncompleteAndBelowCutoffPlayers() {
        Player belowCutoff = player(1, "ST", 269, metrics(100, 100, 100));
        Player atCutoff = player(2, "ST", 270, metrics(1, 2, 3));
        Player missingMetric = player(3, "ST", 900, Map.of("goals", 2.0, "xG", 1.0));
        Player wrongPosition = player(4, "GK", 900, metrics(100, 100, 100));
        Player zeroMinutes = player(5, "ST", 0, metrics(1, 2, 3));
        Player negativeMinutes = player(6, "ST", -90, metrics(1, 2, 3));
        Player nonFiniteMetric = player(7, "ST", 900,
                Map.of("goals", Double.NaN, "xG", 1.0, "shotsOnTarget", 1.0));

        Map<Integer, OptionalDouble> scores = RoleScorer.score(List.of(
                belowCutoff, atCutoff, missingMetric, wrongPosition,
                zeroMinutes, negativeMinutes, nonFiniteMetric), "ST");

        assert scores.get(1).isEmpty();
        assert scores.get(2).isPresent();
        assert close(scores.get(2).orElseThrow(), 50.0);
        assert scores.get(3).isEmpty();
        assert scores.get(4).isEmpty();
        assert scores.get(5).isEmpty();
        assert scores.get(6).isEmpty();
        assert scores.get(7).isEmpty();
    }

    private static void appliesRelaxedCutoffAcrossTheFullRoleCohort() {
        Player selectedCohortMember = player(10, "ST", 900, metrics(0, 0, 0));
        Player relaxedCutoffCandidate = player(11, "CF", 232, metrics(23.2, 23.2, 23.2));
        Player defaultCutoffCandidate = player(12, "ST", 270, metrics(54, 54, 54));
        List<Player> players = List.of(
                selectedCohortMember, relaxedCutoffCandidate, defaultCutoffCandidate);

        Map<Integer, OptionalDouble> relaxedScores = RoleScorer.score(players, "ST", 232);
        Map<Integer, OptionalDouble> defaultScores = RoleScorer.score(players, "ST", 270);

        assert close(relaxedScores.get(10).orElseThrow(), 0.0);
        assert close(relaxedScores.get(11).orElseThrow(), 50.0);
        assert close(relaxedScores.get(12).orElseThrow(), 100.0);
        assert defaultScores.get(11).isEmpty();
        assert close(defaultScores.get(12).orElseThrow(), 100.0);
    }

    private static void rejectsNonpositiveScoringCutoffs() {
        Player player = player(1, "ST", 270, metrics(1, 2, 3));
        for (int cutoff : List.of(0, -1)) {
            boolean rejected = false;
            try {
                RoleScorer.score(List.of(player), "ST", cutoff);
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }
            assert rejected : "cutoff " + cutoff;
        }
    }

    private static void equalMetricsScoreFiftyAndResultsAreImmutable() {
        Player first = player(1, "ST", 900, metrics(20, 10, 30));
        Player second = player(2, "ST", 1800, metrics(40, 20, 60));
        Map<Integer, OptionalDouble> scores = RoleScorer.score(List.of(first, second), "ST");

        assert close(scores.get(1).orElseThrow(), 50.0);
        assert close(scores.get(2).orElseThrow(), 50.0);
        boolean rejectedMutation = false;
        try {
            scores.put(3, OptionalDouble.of(0));
        } catch (UnsupportedOperationException expected) {
            rejectedMutation = true;
        }
        assert rejectedMutation;
    }

    private static void handlesEmptyAndSinglePlayerScoreCohorts() {
        int playerId = 200;
        for (String formationName : List.of("4-3-3", "4-2-3-1")) {
            for (String slot : Formation.of(formationName).slots()) {
                assert RoleScorer.score(List.of(), slot).isEmpty() : slot;

                Player onlyPlayer = player(playerId++, positionFor(slot), 900,
                        valuedMetrics(roleMetrics(slot), 1.0));
                Map<Integer, OptionalDouble> scores = RoleScorer.score(List.of(onlyPlayer), slot);
                assert scores.size() == 1 : slot;
                assert close(scores.get(onlyPlayer.id()).orElseThrow(), 50.0) : slot;
            }
        }
    }

    private static void handlesExtremeFiniteMetricsWithoutOverflow() {
        Player low = player(1, "ST", 270,
                Map.of("goals", -Double.MAX_VALUE, "xG", -Double.MAX_VALUE,
                        "shotsOnTarget", -Double.MAX_VALUE));
        Player high = player(2, "ST", 270,
                Map.of("goals", Double.MAX_VALUE, "xG", Double.MAX_VALUE,
                        "shotsOnTarget", Double.MAX_VALUE));

        Map<Integer, OptionalDouble> scores = RoleScorer.score(List.of(low, high), "ST");
        assert close(scores.get(1).orElseThrow(), 0.0);
        assert close(scores.get(2).orElseThrow(), 100.0);
    }

    private static void rejectsInvalidSlotsAndDuplicateIds() {
        boolean rejectedSlot = false;
        try {
            RoleScorer.score(List.of(player(1, "ST", 900, metrics(1, 2, 3))), "NOT_A_SLOT");
        } catch (IllegalArgumentException expected) {
            rejectedSlot = true;
        }
        assert rejectedSlot;

        boolean rejectedDuplicate = false;
        try {
            RoleScorer.score(List.of(
                    player(1, "ST", 900, metrics(1, 2, 3)),
                    player(1, "CF", 900, metrics(2, 3, 4))), "ST");
        } catch (IllegalArgumentException expected) {
            rejectedDuplicate = true;
        }
        assert rejectedDuplicate;
    }

    private static List<String> roleMetrics(String slot) {
        return switch (slot) {
            case "GK" -> List.of("saves", "cleanSheets", "punches");
            case "LB", "RB" -> List.of(
                    "tacklesWon", "interceptions", "crossesCompleted", "keyPasses", "successfulTakeOns");
            case "LCB", "RCB" -> List.of(
                    "aerialDuelsWon", "tacklesWon", "interceptions", "clearances", "accuratePasses");
            case "DM", "DM1", "DM2" -> List.of(
                    "tacklesWon", "interceptions", "ballRecoveries", "accuratePasses", "keyPasses");
            case "LCM", "RCM" -> List.of(
                    "keyPasses", "assists", "accuratePasses", "tacklesWon", "goals");
            case "LW", "RW" -> List.of(
                    "keyPasses", "successfulTakeOns", "assists", "shotsOnTarget", "goals");
            case "CAM" -> List.of(
                    "keyPasses", "assists", "successfulTakeOns", "goals", "shotsOnTarget");
            case "ST" -> List.of("goals", "xG", "shotsOnTarget");
            default -> throw new AssertionError("Unexpected slot: " + slot);
        };
    }

    private static String positionFor(String slot) {
        return switch (slot) {
            case "GK" -> "GK";
            case "LB" -> "LWB";
            case "LCB" -> "CB";
            case "RCB" -> "RCB";
            case "RB" -> "RWB";
            case "DM" -> "CDM";
            case "DM1" -> "DM";
            case "DM2" -> "CDM";
            case "LCM" -> "CM";
            case "RCM" -> "RCM";
            case "LW" -> "LM";
            case "RW" -> "RM";
            case "CAM" -> "AM";
            case "ST" -> "CF";
            default -> throw new AssertionError("Unexpected slot: " + slot);
        };
    }

    private static Map<String, Double> valuedMetrics(List<String> names, double value) {
        Map<String, Double> metrics = new HashMap<>();
        for (String name : names) {
            metrics.put(name, value);
        }
        return metrics;
    }

    private static Map<String, Double> metrics(double goals, double xG, double shotsOnTarget) {
        Map<String, Double> metrics = new HashMap<>();
        metrics.put("goals", goals);
        metrics.put("xG", xG);
        metrics.put("shotsOnTarget", shotsOnTarget);
        return metrics;
    }

    private static Player player(int id, String position, int minutes, Map<String, Double> metrics) {
        return new Player(id, "Synthetic " + id, position, minutes, metrics);
    }

    private static boolean close(double actual, double expected) {
        return Math.abs(actual - expected) < 1e-9;
    }
}
