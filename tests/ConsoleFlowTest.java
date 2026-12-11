import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

public class ConsoleFlowTest {
    private static final List<String> METRICS = List.of(
            "saves", "cleanSheets", "punches", "tacklesWon", "interceptions",
            "crossesCompleted", "keyPasses", "successfulTakeOns", "aerialDuelsWon",
            "clearances", "accuratePasses", "ballRecoveries", "assists", "goals",
            "shotsOnTarget", "xG");

    public static void main(String[] args) {
        opensWithMenuAndKeepsTechnicalNotesInInfo();
        buildsBothFormationsWithManualDistinctChoicesAndGraphReports();
        showsThatPairEstimatesChangeWithoutChangingRoleScoreRanking();
        listsScoredCandidatesBeforeBstOrderedUnscoredCandidates();
        completesXiWithUnscoredGoalkeeperAndReportsMissingCompatibility();
        retriesInvalidChoicesAndPreservesTheDraftUntilEof();
        relaxesCutoffForTheCurrentSlotAndAllowsRepeatedLowering();
        continuesAtDefaultCutoffAndResetsForEverySlot();
        scoresTheFullCohortBeforeRemovingPreviouslySelectedPlayers();
        keepsEarlierSlotScoreWhenLaterCutoffChangesTheScoringCohort();
        rejectsMissingAndInvalidCutoffChoices();
        exitsCleanlyAtCutoffPromptEof();
        returnsToMenuForMissingCandidatesAndHandlesSmallCohorts();
        reportsUnreachablePlayersAndNoRouteForDisconnectedSelection();
        rejectsMixedScoringProfilesBeforeStartingConsoleFlow();
        canReturnToTheMainMenuBeforeCompletingADraft();
        exitsCleanlyWhenInputStartsAtEof();
        undoesThePreviousPickAndFreesThePlayer();
        explainsWhyATypedIdCannotFillTheSlot();
        drawsThePitchWithTheCurrentSlotAndSelections();
        pausesAfterViewsAndUsesZeroToExit();
        viewsAndExportsTheLastStartingXi();
        groupsTheDatabaseByLineAndOutlinesFormations();
        showsPlayerStatsAsACardAndInfoAsSections();
        System.out.println("ConsoleFlowTest PASS");
    }

    private static void viewsAndExportsTheLastStartingXi() {
        List<Player> players = syntheticPlayers();
        List<Player> centreBacks = byPosition(players, "CB");
        String buildXi = "1\n1\n" + idAt(players, "GK", 3) + "\n" + idAt(players, "LWB", 2) + "\n"
                + centreBacks.get(3).id() + "\n" + centreBacks.get(2).id() + "\n"
                + idAt(players, "RWB", 2) + "\nA\n" + idAt(players, "CDM", 5) + "\nA\n"
                + idAt(players, "CM", 3) + "\n" + idAt(players, "CM", 2) + "\n"
                + idAt(players, "LM", 2) + "\n" + idAt(players, "CF", 2) + "\n"
                + idAt(players, "RM", 2) + "\n";
        try {
            java.nio.file.Path folder = java.nio.file.Files.createTempDirectory("rdtl-export");
            System.setProperty("rdtl.export.dir", folder.toString());
            try {
                String output = run("5\n" + buildXi + "5\nS\n\n0\n", players);
                assert output.contains("No Starting XI has been built in this session yet.");
                assert output.contains("Tip: choose 5 in the main menu");
                assert output.contains("5. View last Starting XI (4-3-3)");
                assert count(output, "STARTING XI ANDA") == 2 : "Built once, viewed once";
                assert output.contains("Saved to " + folder.toAbsolutePath().normalize());

                List<java.nio.file.Path> files;
                try (var listing = java.nio.file.Files.list(folder)) {
                    files = listing.toList();
                }
                assert files.size() == 1 : files;
                String name = files.get(0).getFileName().toString();
                assert name.startsWith("starting-xi-4-3-3-") && name.endsWith(".txt") : name;
                String saved = java.nio.file.Files.readString(files.get(0), StandardCharsets.UTF_8);
                assert saved.startsWith("Red Devil Tactical Lab - Starting XI");
                assert saved.contains("STARTING XI ANDA") && saved.contains("RUTE BIAYA MINIMUM - DIJKSTRA");
                assert assertDistinctRowsIn(saved);
                assert !saved.contains("\033") : "The saved file must be plain text";
                for (java.nio.file.Path file : files) {
                    java.nio.file.Files.delete(file);
                }
                java.nio.file.Files.delete(folder);
            } finally {
                System.clearProperty("rdtl.export.dir");
            }
        } catch (java.io.IOException exception) {
            throw new AssertionError(exception);
        }

        String withoutSaving = run(buildXi + "5\n\n0\n", players);
        assert !withoutSaving.contains("Saved to") : "Enter alone must not write a file";
        assert withoutSaving.contains("Goodbye.");
    }

    private static boolean assertDistinctRowsIn(String text) {
        assertDistinctSelectionRows(text);
        return true;
    }

    private static void groupsTheDatabaseByLineAndOutlinesFormations() {
        String database = run("2\n\n0\n", syntheticPlayers());
        assertOrdered(database, "Goalkeepers (4)", "Defenders (10)", "Midfielders (13)", "Forwards (9)");
        assert !database.contains("Other (") : "Every synthetic position belongs to a line";
        int defenders = database.indexOf("Defenders (10)");
        assert database.indexOf("Synthetic LWB 1") > defenders;
        assert database.indexOf("Synthetic GK 4") < defenders;

        String formations = run("1\nM\n0\n", syntheticPlayers());
        assert formations.contains("1. 4-3-3    GK | LB LCB RCB RB | DM | LCM RCM | LW ST RW");
        assert formations.contains("2. 4-2-3-1  GK | LB LCB RCB RB | DM1 DM2 | LW CAM RW | ST");
    }

    private static void showsPlayerStatsAsACardAndInfoAsSections() {
        Player keeper = byPosition(syntheticPlayers(), "GK").get(0);
        String card = run("3\n" + keeper.id() + "\n\n0\n", syntheticPlayers());
        assert card.contains("┌") && card.contains("└");
        assert card.contains("#" + keeper.id() + " Synthetic GK 1");
        assert card.contains("Position: GK");
        assert card.contains("Season totals");
        assert card.contains("Minutes: 900");
        int widths = (int) card.lines().filter(line -> line.startsWith("│") || line.startsWith("┌")
                || line.startsWith("├") || line.startsWith("└")).mapToInt(String::length).distinct().count();
        assert widths == 1 : "Every card line must share one width";

        String info = run("4\n\n0\n", syntheticPlayers());
        assertOrdered(info, "Data & scoring notes", "Data source", "Role Score (RS)", "Compatibility graph");
        assert info.contains("  • Provenance: caller-supplied players; source and snapshot are unverified.");
    }

    private static void undoesThePreviousPickAndFreesThePlayer() {
        List<Player> players = syntheticPlayers();
        int goalkeeper = idAt(players, "GK", 3);
        int leftBack = idAt(players, "LWB", 2);
        int otherLeftBack = idAt(players, "LWB", 1);
        String output = run("1\n1\n" + goalkeeper + "\n" + leftBack + "\nB\n"
                + otherLeftBack + "\nM\n0\n", players);

        assert !output.substring(0, output.indexOf("Pick 2/11"))
                .contains("B (undo last pick)") : "The first pick has nothing to undo";
        assert output.contains("Undid the LB pick (Synthetic LWB 3). Choose LB again.");
        int retry = output.lastIndexOf("Pick 2/11");
        assert retry > output.indexOf("Undid the LB pick");
        assert output.substring(retry).contains("#" + leftBack + " Synthetic LWB 3")
                : "The undone player should be selectable again";
        assert output.contains("Selected Synthetic LWB 2 for LB");
    }

    private static void explainsWhyATypedIdCannotFillTheSlot() {
        List<Player> players = List.of(
                playerAtMinutes(10, "GK main", "GK", 900, 2),
                playerAtMinutes(11, "GK low", "GK", 100, 1),
                playerAtMinutes(30, "CB wrong slot", "CB", 900, 1));
        String output = run("1\n1\n30\n11\n424242\nM\n0\n", players);

        assert output.contains("#30 CB wrong slot (CB) cannot play GK. This slot accepts: GK.");
        assert output.contains("#11 GK low (GK) has 100 minutes, below the current cutoff of 270 minutes."
                + " Enter L to lower the cutoff.");
        assert output.contains("not among the displayed candidates (no player has ID 424242).");
    }

    private static void drawsThePitchWithTheCurrentSlotAndSelections() {
        List<Player> players = syntheticPlayers();
        int goalkeeper = idAt(players, "GK", 3);
        String output = run("1\n2\n" + goalkeeper + "\nM\n0\n", players);

        String firstPick = output.substring(0, output.indexOf("Pick 1/11"));
        assert firstPick.contains(">GK<") && firstPick.contains("DM1") && firstPick.contains("CAM");
        String secondPick = output.substring(output.indexOf("Selected "), output.indexOf("Pick 2/11"));
        assert secondPick.contains(">LB<");
        assert secondPick.contains("Synthetic GK 4");
    }

    private static void pausesAfterViewsAndUsesZeroToExit() {
        String output = run("2\n\n4\n\n0\n", syntheticPlayers());
        assert count(output, "Press Enter to return to the main menu") == 2;
        assert output.contains("  0. Exit");
        assert output.contains("Goodbye.");
        assert !output.contains("Invalid menu option");
    }

    private static int count(String text, String value) {
        int count = 0;
        for (int index = text.indexOf(value); index >= 0; index = text.indexOf(value, index + 1)) {
            count++;
        }
        return count;
    }

    private static void opensWithMenuAndKeepsTechnicalNotesInInfo() {
        String output = run("4\n\n0\n", syntheticPlayers());
        assert output.contains("RED DEVIL TACTICAL LAB");
        int menu = output.indexOf("Main menu");
        int info = output.indexOf("Data & scoring notes");
        assert menu >= 0 && info > menu : "Notes should appear only after opening Info";
        assert !output.substring(0, menu).contains("Provenance:");
        assert output.substring(info).contains("source and snapshot are unverified");
    }

    private static void buildsBothFormationsWithManualDistinctChoicesAndGraphReports() {
        List<Player> players = syntheticPlayers();
        List<Player> goalkeepers = byPosition(players, "GK");
        List<Player> centreBacks = byPosition(players, "CB");

        String input433 = "2\n\n1\n1\nA\n" + goalkeepers.get(0).id() + "\n"
                + idAt(players, "LWB", 2) + "\n"
                + centreBacks.get(3).id() + "\n" + centreBacks.get(2).id() + "\n"
                + idAt(players, "RWB", 2) + "\n" + idAt(players, "CDM", 5) + "\n"
                + idAt(players, "CM", 3) + "\n" + idAt(players, "CM", 2) + "\n"
                + idAt(players, "LM", 2) + "\n" + idAt(players, "CF", 2) + "\n"
                + idAt(players, "RM", 2) + "\n0\n";
        String output433 = run(input433, players);

        assert output433.contains("Player database");
        assert output433.contains("Showing 3 of 4 candidates");
        assert output433.contains("All eligible unselected candidates");
        assert output433.contains("Formation: 4-3-3");
        assert output433.contains("STARTING XI ANDA");
        assert output433.contains("KONEKSI ANTARPOSISI - BFS");
        assert output433.contains("Terjangkau dari kiper :");
        assert output433.contains("Total biaya model:");
        assert output433.contains("bukan prediksi alur umpan atau chemistry nyata");
        assert !output433.contains("FTS");
        assert !output433.contains("official chemistry");
        assert !output433.contains("PremierLeague.com");
        assert !output433.contains("observed chemistry:");
        assertSlotSelection(output433, "GK", goalkeepers.get(0).id());
        assertSlotSelection(output433, "LB", idAt(players, "LWB", 2));
        assertSlotSelection(output433, "LCB", centreBacks.get(3).id());
        assertSlotSelection(output433, "RCB", centreBacks.get(2).id());
        assertSlotSelection(output433, "RB", idAt(players, "RWB", 2));
        assertSlotSelection(output433, "DM", idAt(players, "CDM", 5));
        assertSlotSelection(output433, "LCM", idAt(players, "CM", 3));
        assertSlotSelection(output433, "RCM", idAt(players, "CM", 2));
        assertSlotSelection(output433, "LW", idAt(players, "LM", 2));
        assertSlotSelection(output433, "ST", idAt(players, "CF", 2));
        assertSlotSelection(output433, "RW", idAt(players, "RM", 2));
        assertDistinctSelectionRows(output433);

        String input4231 = "1\n2\n" + idAt(players, "GK", 3) + "\n"
                + idAt(players, "LWB", 2) + "\n"
                + centreBacks.get(3).id() + "\n" + centreBacks.get(2).id() + "\n"
                + idAt(players, "RWB", 2) + "\n"
                + idAt(players, "CDM", 5) + "\n" + idAt(players, "CDM", 4) + "\n"
                + idAt(players, "LM", 2) + "\n" + idAt(players, "AM", 2) + "\n"
                + idAt(players, "RM", 2) + "\n" + idAt(players, "CF", 2) + "\n0\n";
        String output4231 = run(input4231, players);

        assert output4231.contains("Formation: 4-2-3-1");
        assert output4231.contains("STARTING XI ANDA");
        assert output4231.contains("Terjangkau dari kiper :");
        assert output4231.contains("Total biaya model:");
        assert output4231.contains("bukan prediksi alur umpan atau chemistry nyata");
        assert !output4231.contains("FTS");
        assert !output4231.contains("PremierLeague.com");
        assertSlotSelection(output4231, "GK", idAt(players, "GK", 3));
        assertSlotSelection(output4231, "LB", idAt(players, "LWB", 2));
        assertSlotSelection(output4231, "LCB", centreBacks.get(3).id());
        assertSlotSelection(output4231, "RCB", centreBacks.get(2).id());
        assertSlotSelection(output4231, "RB", idAt(players, "RWB", 2));
        assertSlotSelection(output4231, "DM1", idAt(players, "CDM", 5));
        assertSlotSelection(output4231, "DM2", idAt(players, "CDM", 4));
        assertSlotSelection(output4231, "LW", idAt(players, "LM", 2));
        assertSlotSelection(output4231, "CAM", idAt(players, "AM", 2));
        assertSlotSelection(output4231, "RW", idAt(players, "RM", 2));
        assertSlotSelection(output4231, "ST", idAt(players, "CF", 2));
        assertDistinctSelectionRows(output4231);
    }

    private static void showsThatPairEstimatesChangeWithoutChangingRoleScoreRanking() {
        List<Player> players = syntheticPlayers();
        List<Player> goalkeepers = byPosition(players, "GK");
        int highestCentreBack = idAt(players, "CB", 3);

        String lowGoalkeeperOutput = run("1\n1\nA\n" + goalkeepers.get(0).id() + "\n"
                + idAt(players, "LWB", 2) + "\n", players);
        String highGoalkeeperOutput = run("1\n1\n" + goalkeepers.get(3).id() + "\n"
                + idAt(players, "LWB", 2) + "\n", players);

        String rankedCandidate = "#" + highestCentreBack + " Synthetic CB 4 CB 900 RS 100.0";
        assert squash(lowGoalkeeperOutput).contains(rankedCandidate);
        assert squash(highGoalkeeperOutput).contains(rankedCandidate);
        assert lowGoalkeeperOutput.contains("Estimated fit: GK (#"
                + goalkeepers.get(0).id() + ") 50.0");
        assert highGoalkeeperOutput.contains("Estimated fit: GK (#"
                + goalkeepers.get(3).id() + ") 100.0");
    }

    private static void listsScoredCandidatesBeforeBstOrderedUnscoredCandidates() {
        List<Player> players = List.of(
                goalkeeper(105, "Unscored high ID", 900, Map.of()),
                goalkeeper(104, "Scored 4", 900, goalkeeperMetrics(4)),
                goalkeeper(107, "Unscored low minutes", 540, Map.of()),
                goalkeeper(102, "Scored 2", 900, goalkeeperMetrics(2)),
                goalkeeper(106, "Unscored highest ID", 900, Map.of()),
                goalkeeper(101, "Scored 1", 900, goalkeeperMetrics(1)),
                goalkeeper(103, "Scored 3", 900, goalkeeperMetrics(3)));

        String output = run("1\n1\nA\nM\n0\n", players);
        assert output.contains("Showing 3 of 7 candidates");
        int allCandidates = output.indexOf("All eligible unselected candidates");
        assert allCandidates >= 0;
        String allOutput = output.substring(allCandidates);
        assertOrdered(allOutput, "#104 Scored 4", "#103 Scored 3", "#102 Scored 2",
                "#101 Scored 1", "#107 Unscored low minutes", "#105 Unscored high ID",
                "#106 Unscored highest ID");
        assert squash(allOutput).contains("#107 Unscored low minutes GK 540 RS unavailable");
        assert squash(allOutput).contains("#105 Unscored high ID GK 900 RS unavailable");
        assert squash(allOutput).contains("#106 Unscored highest ID GK 900 RS unavailable");
    }

    private static void completesXiWithUnscoredGoalkeeperAndReportsMissingCompatibility() {
        List<Player> players = new ArrayList<>();
        for (Player player : syntheticPlayers()) {
            players.add(player.position().equals("GK")
                    ? goalkeeper(player.id(), player.name(), player.minutes(), Map.of())
                    : player);
        }
        int goalkeeperId = byPosition(players, "GK").get(0).id();
        List<Player> centreBacks = byPosition(players, "CB");
        String input = "1\n1\n" + goalkeeperId + "\n"
                + idAt(players, "LWB", 2) + "\nA\n"
                + centreBacks.get(3).id() + "\n" + centreBacks.get(2).id() + "\n"
                + idAt(players, "RWB", 2) + "\nA\n" + idAt(players, "CDM", 5) + "\n"
                + "A\n" + idAt(players, "CM", 3) + "\n" + idAt(players, "CM", 2) + "\n"
                + idAt(players, "LM", 2) + "\n" + idAt(players, "CF", 2) + "\n"
                + idAt(players, "RM", 2) + "\n0\n";

        String output = run(input, players);
        assert output.contains("Selected Synthetic GK 1 for GK (RS unavailable).");
        assert output.contains("Estimated fit: GK (#" + goalkeeperId + ") unavailable");
        assert output.contains("STARTING XI ANDA");
        assert squash(output).contains(" GK #" + goalkeeperId + " Synthetic GK 1 GK N/A");
        assert output.contains("Terjangkau dari kiper : 1/11 posisi, termasuk GK");
        assert output.contains("Tidak terjangkau:");
        assert output.contains("Rute GK -> ST tidak ditemukan dalam model estimasi ini.");
        assert !output.contains("Total biaya model:");
    }

    private static void retriesInvalidChoicesAndPreservesTheDraftUntilEof() {
        List<Player> players = syntheticPlayers();
        Player goalkeeper = byPosition(players, "GK").get(3);
        Player leftBack = byPosition(players, "LWB").get(2);
        String input = "not-a-menu-choice\n99\n1\nbad-formation\n8\n1\n"
                + "not-an-id\n99999\n" + goalkeeper.id() + "\n"
                + goalkeeper.id() + "\n" + leftBack.id() + "\n";
        String output = run(input, players);

        assert output.contains("Invalid menu option");
        assert output.contains("Invalid formation option");
        assert output.contains("Enter a listed player ID");
        assert output.contains("not among the displayed candidates");
        assert output.contains("already selected");
        assert output.contains("End of input. This draft is incomplete");
        assert output.contains("Estimated fit: GK (#" + goalkeeper.id() + ")");
        assert !output.contains("STARTING XI ANDA");
    }

    private static void relaxesCutoffForTheCurrentSlotAndAllowsRepeatedLowering() {
        List<Player> players = List.of(
                goalkeeper(101, "GK at 270", 270, goalkeeperMetrics(1)),
                goalkeeper(102, "GK at 500", 500, goalkeeperMetrics(2)),
                goalkeeper(103, "GK at 232", 232, goalkeeperMetrics(3)));
        String output = run("1\n1\nL\n269\nL\n232\n103\nM\n0\n", players);

        assert output.contains("Slot GK — 2 eligible candidate(s) at cutoff 270 minutes.");
        assert output.contains("Slot GK — 2 eligible candidate(s) at cutoff 269 minutes.");
        assert output.contains("Slot GK — 3 eligible candidate(s) at cutoff 232 minutes.");
        assert output.contains("Low-minute stats can be less reliable.");
        assert squash(output).contains("#103 GK at 232 GK 232 RS");
        assert output.contains("Selected GK at 232 for GK");
        assert output.contains("Returning to the main menu");
        assert !output.contains("STARTING XI ANDA");
    }

    private static void continuesAtDefaultCutoffAndResetsForEverySlot() {
        List<Player> players = List.of(
                playerAtMinutes(10, "GK at 232", "GK", 232, 1),
                playerAtMinutes(11, "GK at 300", "GK", 300, 2),
                playerAtMinutes(12, "GK at 400", "GK", 400, 3),
                playerAtMinutes(20, "LB at 232", "LWB", 232, 1),
                playerAtMinutes(21, "LB at 270", "LWB", 270, 2),
                playerAtMinutes(22, "LB at 500", "LWB", 500, 3),
                playerAtMinutes(30, "CB at 232", "CB", 232, 1),
                playerAtMinutes(31, "CB at 270", "CB", 270, 2),
                playerAtMinutes(32, "CB at 500", "CB", 500, 3));
        String output = run("1\n1\nL\n232\n10\n21\nM\n0\n", players);

        assert output.contains("Slot GK — 2 eligible candidate(s) at cutoff 270 minutes.");
        assert output.contains("Slot GK — 3 eligible candidate(s) at cutoff 232 minutes.");
        assert output.contains("Selected GK at 232 for GK");
        assert output.contains("Slot LB — 2 eligible candidate(s) at cutoff 270 minutes.");
        assert output.contains("Selected LB at 270 for LB");
        assert output.contains("Slot LCB — 2 eligible candidate(s) at cutoff 270 minutes.");
        assert output.contains("Player ID, L (lower minutes), B (undo last pick), or M (main menu):");
        assert output.contains("Returning to the main menu");
        assert !output.contains("STARTING XI ANDA");
    }

    private static void scoresTheFullCohortBeforeRemovingPreviouslySelectedPlayers() {
        List<Player> players = List.of(
                playerAtMinutes(10, "GK 1", "GK", 900, 1),
                playerAtMinutes(11, "GK 2", "GK", 900, 2),
                playerAtMinutes(12, "GK 3", "GK", 900, 3),
                playerAtMinutes(20, "LB 1", "LWB", 900, 1),
                playerAtMinutes(21, "LB 2", "LWB", 900, 2),
                playerAtMinutes(22, "LB 3", "LWB", 900, 3),
                playerAtMinutes(30, "CB max", "CB", 900, 3),
                playerAtMinutes(31, "CB target", "CB", 900, 1),
                playerAtMinutes(32, "CB middle", "CB", 900, 2),
                playerAtMinutes(33, "CB relaxed", "CB", 232, 0));
        String output = run("1\n1\n10\n20\n30\nL\n232\n31\nM\n0\n", players);
        String rightCentreBackOutput = output.substring(output.lastIndexOf("Slot RCB —"));

        assert output.contains("Slot RCB — 2 eligible candidate(s) at cutoff 270 minutes.");
        assert rightCentreBackOutput.contains("Slot RCB — 3 eligible candidate(s) at cutoff 232 minutes.");
        assert squash(rightCentreBackOutput).contains("#31 CB target CB 900 RS 33.3");
        assert !squash(rightCentreBackOutput).contains("#30 CB max CB 900");
        assert rightCentreBackOutput.contains(
                "LCB (#30) 66.7");
        assert rightCentreBackOutput.contains("Selected CB target for RCB");
    }

    private static void keepsEarlierSlotScoreWhenLaterCutoffChangesTheScoringCohort() {
        List<Player> players = List.of(
                playerAtMinutes(10, "GK 1", "GK", 900, 1),
                playerAtMinutes(20, "LB 1", "LWB", 900, 1),
                playerAtMinutes(30, "CB high", "CB", 900, 3),
                playerAtMinutes(31, "CB middle", "CB", 900, 2),
                playerAtMinutes(32, "CB low", "CB", 900, 1),
                playerAtMinutes(33, "CB relaxed", "CB", 232, 0));
        String output = run("1\n1\n10\n20\n31\nL\n232\nM\n0\n", players);
        String relaxedRightCentreBackOutput = output.substring(
                output.indexOf("Slot RCB — 3 eligible candidate(s) at cutoff 232 minutes."));

        // At 270 minutes, the three CBs score 0, 50, and 100; CB middle is selected at 50.
        // Adding the 232-minute, zero-stat CB changes CB middle to 66.7 and CB high stays 100.
        // Thus the later RCB pair estimate is 75.0 with the stored score, not 83.3 if recomputed.
        double storedEarlierScore = 50.0;
        double laterCohortEarlierScore = 200.0 / 3.0;
        double candidateScore = 100.0;
        double estimateWithStoredScore = (storedEarlierScore + candidateScore) / 2.0;
        double estimateAfterRecomputingEarlierScore = (laterCohortEarlierScore + candidateScore) / 2.0;

        assert output.contains("Selected CB middle for LCB (RS 50.0).");
        assert Math.abs(laterCohortEarlierScore - 66.6666666667) < 1e-9;
        assert Math.abs(estimateWithStoredScore - 75.0) < 1e-9;
        assert Math.abs(estimateAfterRecomputingEarlierScore - 83.3333333333) < 1e-9;
        assert Math.abs(estimateWithStoredScore - estimateAfterRecomputingEarlierScore) > 8.0;
        assert squash(relaxedRightCentreBackOutput).contains("#30 CB high CB 900 RS 100.0");
        assert relaxedRightCentreBackOutput.contains(
                "LCB (#31) 75.0");
        assert !relaxedRightCentreBackOutput.contains("LCB (#31) 83.3");
    }

    private static void rejectsMissingAndInvalidCutoffChoices() {
        String output = run("1\n1\nL\n0\n-1\nnone\nnot-a-number\nM\n0\n", List.of());

        assert output.contains("No eligible unselected candidates can fill GK at cutoff 270 minutes.");
        assert output.contains("New minimum minutes (1-269");
        assert output.contains("Invalid cutoff choice");
        assert !output.contains("Enter C to continue");
        assert output.contains("Returning to the main menu");
        assert !output.contains("STARTING XI ANDA");

        String minimumCutoffOutput = run("1\n1\nL\n1\nM\n0\n", List.of());
        assert minimumCutoffOutput.contains("Slot GK — 0 eligible candidate(s) at cutoff 1 minutes.");
        assert !minimumCutoffOutput.contains("1 to 0");
        assert minimumCutoffOutput.contains("Returning to the main menu");
    }

    private static void exitsCleanlyAtCutoffPromptEof() {
        String output = run("1\n1\nL\n", List.of());
        assert output.contains("End of input. This draft is incomplete and is not reported as an XI.");
        assert !output.contains("STARTING XI ANDA");
    }

    private static void returnsToMenuForMissingCandidatesAndHandlesSmallCohorts() {
        String noPlayersOutput = run("1\n1\nM\n0\n", List.of());
        assert noPlayersOutput.contains("No eligible unselected candidates can fill GK at cutoff 270 minutes.");
        assert noPlayersOutput.contains("Returning to the main menu");
        assert !noPlayersOutput.contains("STARTING XI ANDA");

        Player onlyGoalkeeper = player(9000, "GK", 1);
        String oneCandidateOutput = run("1\n1\n#9000\nM\n0\n", List.of(onlyGoalkeeper));
        assert oneCandidateOutput.contains(
                "Showing 1 of 1 candidates");
        assert oneCandidateOutput.contains("Selected Synthetic GK 9000 for GK");
        assert oneCandidateOutput.contains("No eligible unselected candidates can fill LB at cutoff 270 minutes.");
        assert oneCandidateOutput.contains("Returning to the main menu");
        assert !oneCandidateOutput.contains("STARTING XI ANDA");
    }

    private static void exitsCleanlyWhenInputStartsAtEof() {
        String output = run("", syntheticPlayers());
        assert output.contains("End of input. Exiting.");
        assert !output.contains("STARTING XI ANDA");
    }

    private static void canReturnToTheMainMenuBeforeCompletingADraft() {
        String output = run("1\n1\nM\n0\n", syntheticPlayers());
        assert output.contains("incomplete draft is discarded");
        assert output.contains("Goodbye.");
        assert !output.contains("STARTING XI ANDA");
    }

    private static void reportsUnreachablePlayersAndNoRouteForDisconnectedSelection() {
        List<Player> players = syntheticPlayers();
        String input = "1\n1\nA\n" + idAt(players, "GK", 0) + "\n"
                + idAt(players, "LWB", 0) + "\nA\n" + idAt(players, "CB", 0) + "\n"
                + idAt(players, "CB", 1) + "\n" + idAt(players, "RWB", 0) + "\n"
                + "A\n" + idAt(players, "CDM", 0) + "\nA\n" + idAt(players, "CM", 0) + "\n"
                + idAt(players, "CM", 1) + "\n" + idAt(players, "LM", 0) + "\n"
                + idAt(players, "CF", 0) + "\n" + idAt(players, "RM", 0) + "\n";
        String output = run(input, players);

        assert output.contains("STARTING XI ANDA");
        assert output.contains("Tidak terjangkau:");
        assert output.contains("Rute GK -> ST tidak ditemukan dalam model estimasi ini.");
        assert !output.contains("Total biaya model:");
    }

    private static void rejectsMixedScoringProfilesBeforeStartingConsoleFlow() {
        Player canonical = new Player(1, "Canonical", "ST", 900, Map.of());
        Player catalogue = new Player(2, "Catalogue", "ST", 900, Map.of(), List.of("ST"),
                Player.ScoringProfile.PL_CATALOGUE);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);

        try {
            Main.run(new Scanner("1\n1\n"), output, List.of(canonical, catalogue));
            throw new AssertionError("Expected mixed scoring profiles to be rejected");
        } catch (IllegalArgumentException expected) {
            assert expected.getMessage().contains("mixed") : expected.getMessage();
            assert expected.getMessage().contains("CANONICAL") : expected.getMessage();
            assert expected.getMessage().contains("PL_CATALOGUE") : expected.getMessage();
        }

        String text = bytes.toString(StandardCharsets.UTF_8);
        assert !text.contains("Main menu") : text;
        assert !text.contains("Starting XI") : text;
    }

    private static String run(String input, List<Player> players) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        Main.run(new Scanner(input), output, players);
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static List<Player> syntheticPlayers() {
        List<Player> players = new ArrayList<>();
        addPlayers(players, 4, "GK");
        addPlayers(players, 3, "LWB");
        addPlayers(players, 4, "CB");
        addPlayers(players, 3, "RWB");
        addPlayers(players, 6, "CDM");
        addPlayers(players, 4, "CM");
        addPlayers(players, 3, "LM");
        addPlayers(players, 3, "CF");
        addPlayers(players, 3, "RM");
        addPlayers(players, 3, "AM");
        return List.copyOf(players);
    }

    private static void addPlayers(List<Player> players, int count, String position) {
        int firstId = 1000 + players.size();
        for (int index = 0; index < count; index++) {
            int id = firstId + index;
            int factor = index + 1;
            Map<String, Double> metrics = new HashMap<>();
            for (String metric : METRICS) {
                metrics.put(metric, factor * 10.0);
            }
            players.add(new Player(id, "Synthetic " + position + " " + factor,
                    position, 900, metrics));
        }
    }

    private static Player player(int id, String position, int factor) {
        return playerAtMinutes(id, "Synthetic " + position + " " + id, position, 900, factor);
    }

    private static Player playerAtMinutes(
            int id, String name, String position, int minutes, int factor) {
        Map<String, Double> metrics = new HashMap<>();
        for (String metric : METRICS) {
            metrics.put(metric, factor * 10.0);
        }
        return new Player(id, name, position, minutes, metrics);
    }

    private static Player goalkeeper(int id, String name, int minutes, Map<String, Double> metrics) {
        return new Player(id, name, "GK", minutes, metrics);
    }

    private static Map<String, Double> goalkeeperMetrics(double factor) {
        return Map.of("saves", factor, "cleanSheets", factor, "punches", factor);
    }

    private static void assertOrdered(String text, String... expected) {
        int previous = -1;
        for (String value : expected) {
            int current = text.indexOf(value);
            assert current > previous : value + " should follow the previous candidate";
            previous = current;
        }
    }

    private static List<Player> byPosition(List<Player> players, String position) {
        List<Player> matches = new ArrayList<>();
        for (Player player : players) {
            if (player.position().equals(position)) {
                matches.add(player);
            }
        }
        return matches;
    }

    private static int idAt(List<Player> players, String position, int index) {
        return byPosition(players, position).get(index).id();
    }

    private static void assertSlotSelection(String output, String slot, int playerId) {
        boolean found = selectedRows(output).stream()
                .anyMatch(row -> row[0].equals(slot) && row[1].equals(Integer.toString(playerId)));
        assert found : slot + " / " + playerId;
    }

    private static void assertDistinctSelectionRows(String output) {
        Set<String> playerIds = new HashSet<>();
        List<String[]> rows = selectedRows(output);
        for (String[] row : rows) {
            playerIds.add(row[1]);
        }
        assert rows.size() == 11 : "expected 11 selected rows, got " + rows.size();
        assert playerIds.size() == 11 : "selected player IDs must be unique";
    }

    private static String squash(String text) {
        return text.replaceAll(" {2,}", " ");
    }

    /** Rows of the "STARTING XI ANDA" table as {slot, playerId, roleScoreText}. */
    private static List<String[]> selectedRows(String output) {
        List<String[]> rows = new ArrayList<>();
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "^(?:Kiper|Belakang|Tengah|Depan)?\\s+(\\w+)\\s+#(\\d+)\\s+.*?\\s+(N/A|\\d+\\.\\d+)(?:\\s+[█░]+)?$");
        for (String line : output.split("\\R")) {
            java.util.regex.Matcher match = pattern.matcher(line);
            if (match.matches()) {
                rows.add(new String[] {match.group(1), match.group(2), match.group(3)});
            }
        }
        return rows;
    }
}
