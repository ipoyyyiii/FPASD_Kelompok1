import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;

// Provisional working metrics and weights; these are not official ratings.
public final class RoleScorer {
    // Proposed eligibility cutoff, not an official rule.
    private static final int MINIMUM_MINUTES = 270;

    private static final List<MetricWeight> GOALKEEPER = List.of(
            new MetricWeight("saves", 0.50),
            new MetricWeight("cleanSheets", 0.30),
            new MetricWeight("punches", 0.20));
    private static final List<MetricWeight> FULLBACK = List.of(
            new MetricWeight("tacklesWon", 0.25),
            new MetricWeight("interceptions", 0.20),
            new MetricWeight("crossesCompleted", 0.20),
            new MetricWeight("keyPasses", 0.20),
            new MetricWeight("successfulTakeOns", 0.15));
    private static final List<MetricWeight> CENTRE_BACK = List.of(
            new MetricWeight("aerialDuelsWon", 0.30),
            new MetricWeight("tacklesWon", 0.20),
            new MetricWeight("interceptions", 0.20),
            new MetricWeight("clearances", 0.15),
            new MetricWeight("accuratePasses", 0.15));
    private static final List<MetricWeight> DEFENSIVE_MIDFIELDER = List.of(
            new MetricWeight("tacklesWon", 0.25),
            new MetricWeight("interceptions", 0.25),
            new MetricWeight("ballRecoveries", 0.20),
            new MetricWeight("accuratePasses", 0.20),
            new MetricWeight("keyPasses", 0.10));
    private static final List<MetricWeight> CENTRAL_MIDFIELDER = List.of(
            new MetricWeight("keyPasses", 0.25),
            new MetricWeight("assists", 0.20),
            new MetricWeight("accuratePasses", 0.20),
            new MetricWeight("tacklesWon", 0.20),
            new MetricWeight("goals", 0.15));
    private static final List<MetricWeight> WINGER = List.of(
            new MetricWeight("keyPasses", 0.25),
            new MetricWeight("successfulTakeOns", 0.25),
            new MetricWeight("assists", 0.20),
            new MetricWeight("shotsOnTarget", 0.15),
            new MetricWeight("goals", 0.15));
    private static final List<MetricWeight> ATTACKING_MIDFIELDER = List.of(
            new MetricWeight("keyPasses", 0.30),
            new MetricWeight("assists", 0.25),
            new MetricWeight("successfulTakeOns", 0.20),
            new MetricWeight("goals", 0.15),
            new MetricWeight("shotsOnTarget", 0.10));
    private static final List<MetricWeight> STRIKER = List.of(
            new MetricWeight("goals", 0.40),
            new MetricWeight("xG", 0.35),
            new MetricWeight("shotsOnTarget", 0.25));

    private static final List<MetricWeight> CATALOGUE_GOALKEEPER = List.of(
            new MetricWeight("saves", 0.60),
            new MetricWeight("cleanSheets", 0.40));
    private static final List<MetricWeight> CATALOGUE_FULLBACK = List.of(
            new MetricWeight("opta_interceptions", 0.25),
            new MetricWeight("opta_recoveries", 0.20),
            new MetricWeight("opta_successful_op_crosses", 0.20),
            new MetricWeight("opta_op_chances_created", 0.20),
            new MetricWeight("opta_progressive_carries", 0.15));
    private static final List<MetricWeight> CATALOGUE_CENTRE_BACK = List.of(
            new MetricWeight("opta_aerial_duels_won", 0.30),
            new MetricWeight("opta_interceptions", 0.25),
            new MetricWeight("opta_clearances", 0.20),
            new MetricWeight("opta_recoveries", 0.15),
            new MetricWeight("opta_successful_passes", 0.10));
    private static final List<MetricWeight> CATALOGUE_DEFENSIVE_MIDFIELDER = List.of(
            new MetricWeight("opta_interceptions", 0.30),
            new MetricWeight("opta_recoveries", 0.25),
            new MetricWeight("opta_successful_passes", 0.20),
            new MetricWeight("opta_progressive_carries", 0.15),
            new MetricWeight("opta_op_chances_created", 0.10));
    private static final List<MetricWeight> CATALOGUE_CENTRAL_MIDFIELDER = List.of(
            new MetricWeight("opta_op_chances_created", 0.25),
            new MetricWeight("opta_assists", 0.20),
            new MetricWeight("opta_successful_passes", 0.20),
            new MetricWeight("opta_progressive_carries", 0.20),
            new MetricWeight("opta_recoveries", 0.15));
    private static final List<MetricWeight> CATALOGUE_WINGER = List.of(
            new MetricWeight("opta_op_chances_created", 0.25),
            new MetricWeight("opta_assists", 0.20),
            new MetricWeight("opta_successful_op_crosses", 0.20),
            new MetricWeight("opta_np_shots_on_target", 0.20),
            new MetricWeight("opta_progressive_carries", 0.15));
    private static final List<MetricWeight> CATALOGUE_ATTACKING_MIDFIELDER = List.of(
            new MetricWeight("opta_op_chances_created", 0.30),
            new MetricWeight("opta_assists", 0.20),
            new MetricWeight("opta_np_goals", 0.20),
            new MetricWeight("opta_np_shots_on_target", 0.15),
            new MetricWeight("opta_successful_passes", 0.15));
    private static final List<MetricWeight> CATALOGUE_STRIKER = List.of(
            new MetricWeight("opta_goals", 0.40),
            new MetricWeight("opta_xg", 0.35),
            new MetricWeight("opta_shots_on_target", 0.25));

    private static final Map<String, List<MetricWeight>> ROLE_BY_SLOT = Map.ofEntries(
            Map.entry("GK", GOALKEEPER),
            Map.entry("LB", FULLBACK),
            Map.entry("RB", FULLBACK),
            Map.entry("LCB", CENTRE_BACK),
            Map.entry("RCB", CENTRE_BACK),
            Map.entry("DM", DEFENSIVE_MIDFIELDER),
            Map.entry("DM1", DEFENSIVE_MIDFIELDER),
            Map.entry("DM2", DEFENSIVE_MIDFIELDER),
            Map.entry("LCM", CENTRAL_MIDFIELDER),
            Map.entry("RCM", CENTRAL_MIDFIELDER),
            Map.entry("LW", WINGER),
            Map.entry("RW", WINGER),
            Map.entry("CAM", ATTACKING_MIDFIELDER),
            Map.entry("ST", STRIKER));

    private static final Map<String, List<MetricWeight>> CATALOGUE_ROLE_BY_SLOT = Map.ofEntries(
            Map.entry("GK", CATALOGUE_GOALKEEPER),
            Map.entry("LB", CATALOGUE_FULLBACK),
            Map.entry("RB", CATALOGUE_FULLBACK),
            Map.entry("LCB", CATALOGUE_CENTRE_BACK),
            Map.entry("RCB", CATALOGUE_CENTRE_BACK),
            Map.entry("DM", CATALOGUE_DEFENSIVE_MIDFIELDER),
            Map.entry("DM1", CATALOGUE_DEFENSIVE_MIDFIELDER),
            Map.entry("DM2", CATALOGUE_DEFENSIVE_MIDFIELDER),
            Map.entry("LCM", CATALOGUE_CENTRAL_MIDFIELDER),
            Map.entry("RCM", CATALOGUE_CENTRAL_MIDFIELDER),
            Map.entry("LW", CATALOGUE_WINGER),
            Map.entry("RW", CATALOGUE_WINGER),
            Map.entry("CAM", CATALOGUE_ATTACKING_MIDFIELDER),
            Map.entry("ST", CATALOGUE_STRIKER));

    private static final Formation FOUR_THREE_THREE = Formation.of("4-3-3");
    private static final Formation FOUR_TWO_THREE_ONE = Formation.of("4-2-3-1");

    private RoleScorer() {
    }

    public static Map<Integer, OptionalDouble> score(List<Player> players, String slot) {
        return score(players, slot, MINIMUM_MINUTES);
    }

    public static Map<Integer, OptionalDouble> score(
            List<Player> players, String slot, int minimumMinutes) {
        Objects.requireNonNull(players, "players");
        requireSingleScoringProfile(players);
        if (minimumMinutes <= 0) {
            throw new IllegalArgumentException("Minimum minutes must be positive: " + minimumMinutes);
        }
        if (slot == null) {
            throw new IllegalArgumentException("Unknown slot: null");
        }
        if (!ROLE_BY_SLOT.containsKey(slot)) {
            throw new IllegalArgumentException("Unknown slot: " + slot);
        }
        Map<Integer, OptionalDouble> scores = new HashMap<>();
        Set<Integer> seenIds = new HashSet<>();
        for (Player player : players) {
            Objects.requireNonNull(player, "player");
            if (!seenIds.add(player.id())) {
                throw new IllegalArgumentException("Duplicate player ID: " + player.id());
            }
            scores.put(player.id(), OptionalDouble.empty());
        }

        scoreProfile(players, slot, minimumMinutes, Player.ScoringProfile.CANONICAL, scores);
        scoreProfile(players, slot, minimumMinutes, Player.ScoringProfile.PL_CATALOGUE, scores);
        return Map.copyOf(scores);
    }

    static void requireSingleScoringProfile(List<Player> players) {
        Player.ScoringProfile profile = null;
        for (Player player : players) {
            Objects.requireNonNull(player, "player");
            if (profile == null) {
                profile = player.scoringProfile();
            } else if (profile != player.scoringProfile()) {
                throw new IllegalArgumentException(
                        "Cannot compare mixed scoring profiles: " + profile + " and "
                                + player.scoringProfile() + ".");
            }
        }
    }

    private static void scoreProfile(
            List<Player> players, String slot, int minimumMinutes,
            Player.ScoringProfile profile, Map<Integer, OptionalDouble> scores) {
        List<MetricWeight> role = (profile == Player.ScoringProfile.PL_CATALOGUE
                ? CATALOGUE_ROLE_BY_SLOT : ROLE_BY_SLOT).get(slot);
        Formation formation = FOUR_THREE_THREE.slots().contains(slot)
                ? FOUR_THREE_THREE : FOUR_TWO_THREE_ONE;
        List<ScorablePlayer> cohort = new ArrayList<>();
        double[] minimums = new double[role.size()];
        double[] maximums = new double[role.size()];
        for (int index = 0; index < role.size(); index++) {
            minimums[index] = Double.POSITIVE_INFINITY;
            maximums[index] = Double.NEGATIVE_INFINITY;
        }

        for (Player player : players) {
            if (player.scoringProfile() != profile || !player.hasMinutes() || player.minutes() < minimumMinutes
                    || !formation.eligible(player, slot)) {
                continue;
            }

            double denominator = denominator(player, slot, profile);
            if (!(denominator > 0.0) || !Double.isFinite(denominator)) {
                continue;
            }
            double[] perNinety = new double[role.size()];
            boolean complete = true;
            for (int index = 0; complete && index < role.size(); index++) {
                OptionalDouble metric = player.metric(role.get(index).name());
                if (metric.isEmpty() || !Double.isFinite(metric.getAsDouble())) {
                    complete = false;
                    break;
                }
                double metricValue = metric.getAsDouble();
                if (profile == Player.ScoringProfile.PL_CATALOGUE && metricValue < 0.0) {
                    complete = false;
                    break;
                }
                double value = metricValue / denominator * 90.0;
                if (!Double.isFinite(value)) {
                    complete = false;
                    break;
                }
                perNinety[index] = value;
            }
            if (complete) {
                cohort.add(new ScorablePlayer(player.id(), perNinety));
                for (int index = 0; index < perNinety.length; index++) {
                    minimums[index] = Math.min(minimums[index], perNinety[index]);
                    maximums[index] = Math.max(maximums[index], perNinety[index]);
                }
            }
        }

        for (ScorablePlayer player : cohort) {
            double score = 0.0;
            for (int index = 0; index < role.size(); index++) {
                score += role.get(index).weight()
                        * normalize(player.perNinety()[index], minimums[index], maximums[index]);
            }
            scores.put(player.id(), OptionalDouble.of(score));
        }
    }

    private static double denominator(
            Player player, String slot, Player.ScoringProfile profile) {
        if (profile == Player.ScoringProfile.CANONICAL
                || (profile == Player.ScoringProfile.PL_CATALOGUE && "GK".equals(slot))) {
            return player.minutes();
        }
        return player.metric("opta_mins_played").orElse(Double.NaN);
    }

    private static double normalize(double value, double minimum, double maximum) {
        if (minimum == maximum) {
            return 50.0;
        }
        if (minimum < 0 && maximum > 0) {
            double scale = Math.max(-minimum, maximum);
            double scaledMinimum = minimum / scale;
            double scaledMaximum = maximum / scale;
            return ((value / scale - scaledMinimum) / (scaledMaximum - scaledMinimum)) * 100.0;
        }
        return ((value - minimum) / (maximum - minimum)) * 100.0;
    }

    private record MetricWeight(String name, double weight) {
    }

    private record ScorablePlayer(int id, double[] perNinety) {
    }
}
