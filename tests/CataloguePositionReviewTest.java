import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Scanner;

public final class CataloguePositionReviewTest {
    private CataloguePositionReviewTest() {
    }

    public static void main(String[] args) throws IOException {
        preservesRawSourceLabelsAndDoesNotGrantEligibilityAutomatically();
        mapsOnlyTheSupportedCatalogueLabels();
        reviewRequiresSeparateConsentAndShowsAcceptedPositionInCandidateAndXi();
        blankConfirmationDeclinesByDefault();
        reviewEofDoesNotInferConsent();
        keepsLegacyCatalogueFlowWhenPositionTmColumnIsAbsent();
        emptyTeamFilteredListDoesNotClaimOptionalColumnIsAbsent();
        explainsDefensiveMidfieldShortageBeforeTheFirstPick();
        preservesScoringDataAndLowMinuteRulesWhenCopyingPosition();
        System.out.println("CataloguePositionReviewTest PASS");
    }

    private static void preservesRawSourceLabelsAndDoesNotGrantEligibilityAutomatically() throws IOException {
        String csv = header()
                + row(201, "Synthetic", "Conflict", 900, "Left-Back", "Centre-Forward", "", "", "", "")
                + row(202, "Synthetic", "Same", 900, "Goalkeeper", "Goalkeeper", "", "", "", "")
                + row(203, "Synthetic", "Unknown", 900, "Left-Back", "Forward", "", "", "", "")
                + row(204, "Synthetic", "Blank", 900, "Left-Back", "", "", "", "", "");
        List<Player> players = load(csv);

        assert players.get(0).positionDetail().equals("Left-Back");
        assert players.get(0).position().equals("LB");
        assert players.get(0).positionTm().equals(Optional.of("Centre-Forward"));
        assert players.get(0).positions().equals(List.of("LB"));
        assert !Formation.of("4-3-3").eligible(players.get(0), "ST");

        assert players.get(1).positionTm().equals(Optional.of("Goalkeeper"));
        assert players.get(1).positions().equals(List.of("GK"));
        assert players.get(2).positionTm().equals(Optional.of("Forward"));
        assert players.get(2).position().equals("LB");
        assert players.get(3).positionTm().isEmpty();
        assert players.get(3).positionDetail().equals("Left-Back");
        assert players.stream().allMatch(Player::positionTmColumnPresent);
    }

    private static void mapsOnlyTheSupportedCatalogueLabels() throws IOException {
        String[] labels = {
                "Goalkeeper", "Left-Back", "Right-Back", "Centre-Back", "Defensive Midfield",
                "Central Midfield", "Left Winger", "Right Winger", "Attacking Midfield", "Centre-Forward"
        };
        String[] tags = {"GK", "LB", "RB", "CB", "DM", "CM", "LW", "RW", "CAM", "ST"};
        StringBuilder csv = new StringBuilder(header());
        for (int index = 0; index < labels.length; index++) {
            csv.append(row(300 + index, "Synthetic", "Mapping " + index, 900,
                    "Unmapped Role", labels[index], "", "", "", ""));
        }
        List<Player> players = load(csv.toString());

        for (int index = 0; index < labels.length; index++) {
            assert PlayerCsv.cataloguePositionTag(players.get(index).positionTm().orElseThrow())
                    .equals(Optional.of(tags[index]));
            assert players.get(index).positions().equals(List.of(""));
            assert !isEligibleInAnySlot(players.get(index));
        }
        assert PlayerCsv.cataloguePositionTag("Forward").isEmpty();
        assert PlayerCsv.cataloguePositionTag(" ").isEmpty();
    }

    private static void reviewRequiresSeparateConsentAndShowsAcceptedPositionInCandidateAndXi()
            throws IOException {
        String csv = fullXiCsv();
        Path file = write(csv);
        try {
            List<Player> originalPlayers = PlayerCsv.loadCatalogue(file);
            assert originalPlayers.size() == 13;
            String input = "5\ny\nn\n1\n1\n"
                    + "201\n202\n205\n204\n206\n207\n208\n209\n210\n203\n211\n0\n";
            String output = run(input, originalPlayers);

            assert output.contains("#203 Synthetic Alternative Forward");
            assert output.contains("position_detail=\"Left-Back\" (tag LB)");
            assert output.contains("position_tm=\"Centre-Forward\" (mapped ST)");
            assert output.contains("position_tm column meaning and actual player versatility are unverified");
            assert output.contains("Add mapped ST to #203 Synthetic Alternative Forward? [y/N]:");
            assert output.contains("Add mapped RB to #204 Synthetic Declined Fullback? [y/N]:");
            assert count(output, "Add mapped ") == 2
                    : "blank, unknown, and already-present tags must not ask for extra consent";
            assert output.contains("No extra candidate: position_tm is blank or has no supported mapping.");
            assert output.contains("No extra candidate: mapped tag is already in this player's positions.");
            assert output.contains("declined for #204");
            assert output.contains("Formation: 4-3-3");
            assert output.contains("Starting XI complete: 11 distinct players");
            assert squash(output).contains("#203 Synthetic Alternative Forward LB+ST* 900 RS");
            assert squash(output).contains(" ST #203 Synthetic Alternative Forward LB+ST* RS 50.0");
            assert output.contains("* = optional position, accepted for this session (unverified)");
            assert squash(output).contains(" RCB #204 Synthetic Declined Fullback CB RS unavailable");
            assert !output.contains("CB+RB*");
            assertDistinctXI(output);

            Player originalAlternative = originalPlayers.get(2);
            assert originalAlternative.positions().equals(List.of("LB"));
            assert originalAlternative.confirmedPositionTmTag().isEmpty();
            assert originalAlternative.scoringProfile() == Player.ScoringProfile.PL_CATALOGUE;
            assert originalAlternative.metric("opta_goals").equals(OptionalDouble.of(1.0));
            assert Files.readString(file, StandardCharsets.UTF_8).equals(csv);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void blankConfirmationDeclinesByDefault() throws IOException {
        List<Player> players = load(header()
                + row(401, "Synthetic", "Optional", 900, "Left-Back", "Centre-Forward", "", "", "", ""));
        String output = run("5\n\n0\n", players);

        assert output.contains("Add mapped ST to #401 Synthetic Optional? [y/N]:");
        assert output.contains("declined by default");
        assert !output.contains("User confirmed extra eligible tag");
        assert !output.contains("Starting XI complete");
        assert players.get(0).positions().equals(List.of("LB"));
    }

    private static void reviewEofDoesNotInferConsent() throws IOException {
        List<Player> players = load(header()
                + row(501, "Synthetic", "EOF", 900, "Left-Back", "Centre-Forward", "", "", "", ""));
        String output = run("5\n", players);

        assert output.contains("End of input. Review stopped; no confirmation was inferred.");
        assert output.contains("End of input. Exiting.");
        assert !output.contains("Starting XI complete");
        assert players.get(0).positions().equals(List.of("LB"));
    }

    private static void keepsLegacyCatalogueFlowWhenPositionTmColumnIsAbsent() throws IOException {
        String csv = "player_id,first_name,second_name,team,season_minutes,position_detail\n"
                + "601,Synthetic,Legacy,Man Utd,900,Left-Back\n";
        Path file = write(csv);
        try {
            List<Player> players = PlayerCsv.loadCatalogue(file);
            assert !players.get(0).positionTmColumnPresent();
            String output = run("0\n", players);
            assert output.contains("Main menu");
            assert !output.contains("5. Review optional player positions");
            assert players.get(0).positions().equals(List.of("LB"));

            String cliOutput = invokeMain(new String[] {"--catalogue", file.toString()}, "4\n\n0\n");
            assert cliOutput.contains("No position_tm labels are available for review in the loaded player list.");
            assert !cliOutput.contains("5. Review optional player positions");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void emptyTeamFilteredListDoesNotClaimOptionalColumnIsAbsent() throws IOException {
        String csv = "player_id,first_name,second_name,team,season_minutes,position_detail,position_tm\n"
                + "801,Synthetic,Other,Other Team,900,Goalkeeper,Goalkeeper\n";
        Path file = write(csv);
        try {
            List<Player> players = PlayerCsv.loadCatalogue(file);
            assert players.isEmpty();

            String output = invokeMain(new String[] {"--catalogue", file.toString()}, "4\n\n0\n");
            assert output.contains("No position_tm labels are available for review in the loaded player list.");
            assert !output.contains("position_tm is not used because the optional column is absent");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void explainsDefensiveMidfieldShortageBeforeTheFirstPick() throws IOException {
        List<Player> players = load(header()
                + row(901, "Synthetic", "Defensive", 232, "Defensive Midfield", "", "", "", "", "")
                + row(902, "Synthetic", "Flexible", 330, "Central Midfield", "Defensive Midfield", "", "", "", "")
                + row(903, "Synthetic", "Without Minutes", 0, "Defensive Midfield", "", "", "", "", ""));
        String output = run("1\n2\nM\n0\n", players);
        String hint = "4-2-3-1 needs two different defensive midfielders";
        assert output.contains(hint);
        assert output.indexOf(hint) < output.indexOf("Pick 1/11");
        assert output.contains("option 5 to review #902 Synthetic Flexible as an optional DM");
        assert !run("5\ny\n1\n2\nM\n0\n", players).contains(hint);
    }

    private static void preservesScoringDataAndLowMinuteRulesWhenCopyingPosition() throws IOException {
        List<Player> players = load(header()
                + row(701, "Synthetic", "Low Minutes", 232, "Left-Back", "Centre-Forward",
                        "232", "1", "1.5", "2"));
        Player original = players.get(0);
        Player confirmed = original.withConfirmedPositionTmTag("ST");

        assert confirmed != original;
        assert confirmed.positions().equals(List.of("LB", "ST"));
        assert original.positions().equals(List.of("LB"));
        assert confirmed.withConfirmedPositionTmTag("ST") == confirmed;
        assert confirmed.positionDetail().equals(original.positionDetail());
        assert confirmed.positionTm().equals(original.positionTm());
        assert confirmed.positionTmColumnPresent();
        assert confirmed.scoringProfile() == original.scoringProfile();
        assert confirmed.metric("opta_goals").equals(original.metric("opta_goals"));
        assert confirmed.metric("opta_xg").equals(original.metric("opta_xg"));
        assert confirmed.metric("opta_shots_on_target").equals(original.metric("opta_shots_on_target"));
        assert RoleScorer.score(List.of(confirmed), "ST").get(701).isEmpty();
        assert RoleScorer.score(List.of(confirmed), "ST", 232).get(701).equals(OptionalDouble.of(50.0));
        assert !RoleScorer.score(List.of(original), "ST", 232).get(701).isPresent();
    }

    private static String fullXiCsv() {
        StringBuilder csv = new StringBuilder(header());
        csv.append(row(201, "Synthetic", "Goalkeeper", 900, "Goalkeeper", "Goalkeeper", "", "", "", ""));
        csv.append(row(202, "Synthetic", "Left Back", 900, "Left-Back", "Left-Back", "", "", "", ""));
        csv.append(row(203, "Synthetic", "Alternative Forward", 900, "Left-Back", "Centre-Forward",
                "900", "1", "1.5", "2"));
        csv.append(row(204, "Synthetic", "Declined Fullback", 900, "Centre-Back", "Right-Back", "", "", "", ""));
        csv.append(row(205, "Synthetic", "Centre Back", 900, "Centre-Back", "Centre-Back", "", "", "", ""));
        csv.append(row(206, "Synthetic", "Right Back", 900, "Right-Back", "Right-Back", "", "", "", ""));
        csv.append(row(207, "Synthetic", "Defensive Midfielder", 900,
                "Defensive Midfield", "Defensive Midfield", "", "", "", ""));
        csv.append(row(208, "Synthetic", "Central Midfielder One", 900,
                "Central Midfield", "Central Midfield", "", "", "", ""));
        csv.append(row(209, "Synthetic", "Central Midfielder Two", 900,
                "Central Midfield", "Central Midfield", "", "", "", ""));
        csv.append(row(210, "Synthetic", "Left Winger", 900, "Left Winger", "Left Winger", "", "", "", ""));
        csv.append(row(211, "Synthetic", "Right Winger", 900, "Right Winger", "Right Winger", "", "", "", ""));
        csv.append(row(212, "Synthetic", "Unknown", 900, "Unmapped Role", "Forward", "", "", "", ""));
        csv.append(row(213, "Synthetic", "Blank", 900, "Left-Back", "", "", "", "", ""));
        return csv.toString();
    }

    private static String header() {
        return "player_id,first_name,second_name,team,season_minutes,position_detail,position_tm,"
                + "opta_mins_played,opta_goals,opta_xg,opta_shots_on_target\n";
    }

    private static String row(
            int id, String firstName, String secondName, int seasonMinutes,
            String positionDetail, String positionTm,
            String optaMinutes, String goals, String xg, String shotsOnTarget) {
        return id + "," + firstName + "," + secondName + ",Man Utd," + seasonMinutes + ","
                + positionDetail + "," + positionTm + "," + optaMinutes + "," + goals + "," + xg + ","
                + shotsOnTarget + "\n";
    }

    private static List<Player> load(String csv) throws IOException {
        Path file = write(csv);
        try {
            return PlayerCsv.loadCatalogue(file);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static Path write(String csv) throws IOException {
        Path file = Files.createTempFile("catalogue-position-review", ".csv");
        Files.writeString(file, csv, StandardCharsets.UTF_8);
        return file;
    }

    private static String run(String input, List<Player> players) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            Main.run(new Scanner(input), output, players);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static String invokeMain(String[] args, String input) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        var previousIn = System.in;
        var previousOut = System.out;
        try {
            System.setIn(new java.io.ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(output);
            Main.main(args);
        } finally {
            System.setIn(previousIn);
            System.setOut(previousOut);
            output.close();
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static boolean isEligibleInAnySlot(Player player) {
        for (String formation : List.of("4-3-3", "4-2-3-1")) {
            Formation selected = Formation.of(formation);
            for (String slot : selected.slots()) {
                if (selected.eligible(player, slot)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void assertDistinctXI(String output) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        List<String[]> rows = selectedRows(output);
        for (String[] row : rows) {
            ids.add(row[1]);
        }
        assert rows.size() == 11 : "expected 11 XI rows, found " + rows.size();
        assert ids.size() == 11 : "expected 11 unique XI players, found " + ids;
    }

    private static String squash(String text) {
        return text.replaceAll(" {2,}", " ");
    }

    /** Rows of the first "Selected XI" table as {slot, playerId, roleScoreText}. */
    private static List<String[]> selectedRows(String output) {
        List<String[]> rows = new java.util.ArrayList<>();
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

    private static int count(String text, String marker) {
        int matches = 0;
        int position = 0;
        while ((position = text.indexOf(marker, position)) >= 0) {
            matches++;
            position += marker.length();
        }
        return matches;
    }
}
