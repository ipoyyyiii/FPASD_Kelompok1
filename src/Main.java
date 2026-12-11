import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Scanner;
import java.util.Set;

public final class Main {
    private static final int MINIMUM_MINUTES = 270;
    private static final int TOP_CANDIDATE_COUNT = 3;

    private Main() {
    }

    public static void main(String[] args) {
        boolean catalogueMode = args != null && args.length == 2 && "--catalogue".equals(args[0]);
        if (args == null || !(args.length == 1 || catalogueMode)) {
            System.out.println("Usage: java Main <explicit-local-csv-path> | java Main --catalogue <local-players.csv>");
            System.out.println("No built-in or synthetic dataset is treated as real player data.");
            return;
        }

        try {
            Path csvPath = Path.of(catalogueMode ? args[1] : args[0]);
            List<Player> players = catalogueMode
                    ? PlayerCsv.loadCatalogue(csvPath)
                    : PlayerCsv.load(csvPath);
            Path roster = null;
            if (catalogueMode) {
                String name = csvPath.getFileName().toString();
                String stem = name.endsWith(".csv") ? name.substring(0, name.length() - 4) : name;
                Path sibling = csvPath.resolveSibling(stem + ".roster.csv");
                if (!Files.notExists(sibling)) {
                    players = PlayerCsv.applyCatalogueRoster(players, sibling);
                    roster = sibling;
                }
            }
            run(new Scanner(System.in), System.out, players, csvPath, catalogueMode, roster);
        } catch (IOException | IllegalArgumentException exception) {
            System.out.println("Could not load the user-specified CSV: " + exception.getMessage());
        }
    }

    public static void run(Scanner in, PrintStream out, List<Player> players) {
        run(in, out, players, null, false, null);
    }

    private static void run(Scanner in, PrintStream out, List<Player> players,
                            Path csvPath, boolean catalogueMode, Path roster) {
        Objects.requireNonNull(in, "in");
        Objects.requireNonNull(out, "out");
        Objects.requireNonNull(players, "players");
        List<Player> currentPlayers = List.copyOf(players);
        RoleScorer.requireSingleScoringProfile(currentPlayers);

        out.println("RED DEVIL TACTICAL LAB");
        out.printf(roster == null ? "%d players loaded%n" : "%d active squad players loaded%n",
                currentPlayers.size());
        boolean canReviewPositionTm = hasPositionTmColumn(currentPlayers);
        while (true) {
            out.println();
            out.println("Main menu");
            out.println("1. Build a Starting XI");
            out.println("2. View player database");
            out.println("3. Exit");
            if (canReviewPositionTm) {
                out.println("4. Review optional player positions");
            }
            out.println("5. Data & scoring info");
            out.println("6. View player stats by ID");
            String choice = readLine(in, out, "Choose an option: ");
            if (choice == null) {
                out.println("End of input. Exiting.");
                return;
            }

            switch (choice.trim()) {
                case "1" -> {
                    if (!buildStartingXI(in, out, currentPlayers)) {
                        return;
                    }
                }
                case "2" -> showDatabase(out, currentPlayers);
                case "3" -> {
                    out.println("Goodbye.");
                    return;
                }
                case "4" -> {
                    if (canReviewPositionTm) {
                        currentPlayers = reviewPositionTm(in, out, currentPlayers);
                    } else {
                        out.println("Invalid menu option. Choose one of the options above.");
                    }
                }
                case "5" -> showInfo(out, currentPlayers, csvPath, catalogueMode, roster);
                case "6" -> showPlayerStats(in, out, currentPlayers);
                default -> out.println("Invalid menu option. Choose one of the options above.");
            }
        }
    }

    private static boolean buildStartingXI(Scanner in, PrintStream out, List<Player> players) {
        Formation formation = chooseFormation(in, out);
        if (formation == null) {
            return true;
        }

        out.println("Formation: " + formationName(formation));
        out.printf("Choose one player per slot. Default minimum: %d minutes.%n", MINIMUM_MINUTES);
        out.println("RS = Role Score. Estimated fit is separate and does not affect ranking.");
        if (players.stream().anyMatch(player -> player.confirmedPositionTmTag().isPresent())) {
            out.println("* = optional position, accepted for this session (unverified)");
        }
        warnAboutDefensiveMidfieldCoverage(out, formation, players);
        PlayerBST playerIndex = new PlayerBST();
        Set<Integer> knownIds = new HashSet<>();
        for (Player player : players) {
            Objects.requireNonNull(player, "player");
            if (!knownIds.add(player.id())) {
                throw new IllegalArgumentException("Duplicate player ID: " + player.id());
            }
            if (!player.hasMinutes()) {
                continue;
            }
            if (!playerIndex.insert(player)) {
                throw new IllegalArgumentException(
                        "Duplicate BST key (minutes, playerId): (" + player.minutes() + ", " + player.id() + ")");
            }
        }

        StartingXI startingXI = new StartingXI(formation);
        Map<String, OptionalDouble> selectedRoleScores = new HashMap<>();
        List<String> slots = formation.slots();
        for (int step = 0; step < slots.size(); step++) {
            String slot = slots.get(step);
            int minimumMinutes = MINIMUM_MINUTES;
            while (true) {
                Map<Integer, OptionalDouble> fullCohortScores =
                        RoleScorer.score(players, slot, minimumMinutes);
                List<CandidateOption> rankedCandidates = rankedCandidates(
                        formation, slot, playerIndex, fullCohortScores, minimumMinutes);
                List<CandidateOption> availableCandidates = withoutSelected(rankedCandidates, startingXI);

                out.printf("%nPick %d/%d%n", step + 1, slots.size());
                out.printf(Locale.ROOT, "Slot %s — %d eligible candidate(s) at cutoff %d minutes.%n",
                        slot, availableCandidates.size(), minimumMinutes);
                if (availableCandidates.isEmpty()) {
                    out.printf("No eligible unselected candidates can fill %s at cutoff %d minutes.%n",
                            slot, minimumMinutes);
                } else {
                    out.printf("Showing %d of %d candidates (highest RS first).%n",
                            Math.min(TOP_CANDIDATE_COUNT, availableCandidates.size()),
                            availableCandidates.size());
                    showCandidates(out, formation, slot, availableCandidates, TOP_CANDIDATE_COUNT,
                            startingXI, selectedRoleScores);
                }

                CandidateChoice choice = selectCandidate(
                        in, out, formation, slot, availableCandidates, startingXI, selectedRoleScores,
                        minimumMinutes);
                if (choice.lowerCutoff() > 0) {
                    minimumMinutes = choice.lowerCutoff();
                    continue;
                }
                if (choice.candidate() == null) {
                    return !choice.endOfInput();
                }
                CandidateOption selected = choice.candidate();
                if (!startingXI.assign(slot, selected.player())) {
                    out.println("That player is already selected or the slot is unavailable; choose another.");
                    continue;
                }
                selectedRoleScores.put(slot, selected.roleScore());
                if (selected.roleScore().isPresent()) {
                    out.printf(Locale.ROOT, "Selected %s for %s (RS %.1f).%n",
                            selected.player().name(), slot, selected.roleScore().getAsDouble());
                } else {
                    out.printf("Selected %s for %s (RS unavailable).%n",
                            selected.player().name(), slot);
                }
                break;
            }
        }

        reportStartingXI(out, formation, startingXI, selectedRoleScores);
        return true;
    }

    private static void warnAboutDefensiveMidfieldCoverage(
            PrintStream out, Formation formation, List<Player> players) {
        if (!formation.slots().contains("DM2")) {
            return;
        }
        long available = players.stream()
                .filter(player -> player.hasMinutes() && player.minutes() > 0 && formation.eligible(player, "DM2"))
                .limit(2)
                .count();
        if (available >= 2) {
            return;
        }
        out.printf("%n4-2-3-1 needs two different defensive midfielders. "
                + "Only %d available even at a 1-minute minimum.%n", available);
        players.stream()
                .filter(player -> player.hasMinutes() && player.minutes() > 0 && !formation.eligible(player, "DM2"))
                .filter(player -> player.positionTm().flatMap(PlayerCsv::cataloguePositionTag)
                        .filter("DM"::equals).isPresent())
                .findFirst()
                .ifPresent(player -> out.printf(
                        "Press M for the main menu, then option 4 to review #%d %s as an optional DM.%n",
                        player.id(), player.name()));
    }

    private static List<Player> reviewPositionTm(Scanner in, PrintStream out, List<Player> players) {
        List<Player> reviewed = new ArrayList<>(players);
        out.println("\nOptional positions");
        out.println("The position_tm column meaning and actual player versatility are unverified.");
        out.println("A confirmation adds eligibility for this in-memory session only; the input CSV is unchanged.");
        for (int index = 0; index < reviewed.size(); index++) {
            Player player = reviewed.get(index);
            if (!player.positionTmColumnPresent()) {
                continue;
            }

            Optional<String> rawLabel = player.positionTm();
            Optional<String> mappedTag = rawLabel.flatMap(PlayerCsv::cataloguePositionTag);
            out.printf("#%d %s | position_detail=%s (tag %s) | position_tm=%s (mapped %s)%n",
                    player.id(), player.name(), sourceLabel(player.positionDetail()),
                    sourceTag(player.position()), rawLabel.map(Main::sourceLabel).orElse("blank"),
                    mappedTag.orElse("unsupported"));

            if (mappedTag.isEmpty()) {
                out.println("No extra candidate: position_tm is blank or has no supported mapping.");
                continue;
            }
            String tag = mappedTag.orElseThrow();
            if (hasPosition(player, tag)) {
                out.println("No extra candidate: mapped tag is already in this player's positions.");
                continue;
            }

            while (true) {
                String answer = readLine(in, out,
                        "Add mapped " + tag + " to #" + player.id() + " " + player.name() + "? [y/N]: ");
                if (answer == null) {
                    out.println("End of input. Review stopped; no confirmation was inferred.");
                    return List.copyOf(reviewed);
                }
                String trimmed = answer.trim();
                if (trimmed.isEmpty()) {
                    out.println("Alternative declined by default for #" + player.id() + ".");
                    break;
                }
                if ("n".equalsIgnoreCase(trimmed) || "no".equalsIgnoreCase(trimmed)) {
                    out.println("Alternative declined for #" + player.id() + ".");
                    break;
                }
                if ("y".equalsIgnoreCase(trimmed) || "yes".equalsIgnoreCase(trimmed)) {
                    reviewed.set(index, player.withConfirmedPositionTmTag(tag));
                    out.println("User confirmed extra eligible tag " + tag + " for #" + player.id()
                            + "; this does not verify the source label or player versatility.");
                    break;
                }
                out.println("Invalid response. Enter Y or N (default N).");
            }
        }
        out.println("Position-label review finished; the source CSV was not changed.");
        return List.copyOf(reviewed);
    }

    private static boolean hasPositionTmColumn(List<Player> players) {
        for (Player player : players) {
            if (player.positionTmColumnPresent()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasPosition(Player player, String tag) {
        for (String position : player.positions()) {
            if (position.trim().equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private static String sourceLabel(String value) {
        if (value.isBlank()) {
            return "blank";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n") + "\"";
    }

    private static String sourceTag(String value) {
        return value.isBlank() ? "blank" : value;
    }

    private static String candidatePositionLabel(Player player) {
        String primary = player.position().isBlank() ? "-" : player.position();
        return player.confirmedPositionTmTag().map(tag -> primary + "+" + tag + "*")
                .orElseGet(() -> player.positions().size() == 1 ? primary
                        : String.join("/", player.positions().stream().filter(tag -> !tag.isBlank()).toList()));
    }

    private static Formation chooseFormation(Scanner in, PrintStream out) {
        while (true) {
            out.println();
            out.println("Choose formation");
            out.println("1. 4-3-3");
            out.println("2. 4-2-3-1");
            out.println("M. Return to main menu");
            String choice = readLine(in, out, "Choose a formation: ");
            if (choice == null) {
                out.println("End of input. Formation was not selected.");
                return null;
            }
            switch (choice.trim()) {
                case "1" -> {
                    return Formation.of("4-3-3");
                }
                case "2" -> {
                    return Formation.of("4-2-3-1");
                }
                case "M", "m" -> {
                    return null;
                }
                default -> out.println("Invalid formation option. Enter 1, 2, or M.");
            }
        }
    }

    private static List<CandidateOption> rankedCandidates(
            Formation formation, String slot, PlayerBST playerIndex,
            Map<Integer, OptionalDouble> fullCohortScores, int minimumMinutes) {
        List<Candidate> scored = new ArrayList<>();
        List<CandidateOption> unscored = new ArrayList<>();
        for (Player player : playerIndex.atLeastMinutes(minimumMinutes)) {
            if (!formation.eligible(player, slot)) {
                continue;
            }
            OptionalDouble score = fullCohortScores.get(player.id());
            if (score != null && score.isPresent()) {
                scored.add(new Candidate(player, score.getAsDouble()));
            } else {
                unscored.add(new CandidateOption(player, OptionalDouble.empty()));
            }
        }
        List<CandidateOption> ordered = new ArrayList<>();
        for (Candidate candidate : CandidateMergeSort.sort(scored)) {
            ordered.add(new CandidateOption(candidate.player(), OptionalDouble.of(candidate.roleScore())));
        }
        ordered.addAll(unscored);
        return List.copyOf(ordered);
    }

    private static CandidateChoice readLowerCutoff(Scanner in, PrintStream out, int currentMinimumMinutes) {
        out.println("Low-minute stats can be less reliable.");
        while (true) {
            String choice = readLine(in, out, "New minimum minutes (1-" + (currentMinimumMinutes - 1)
                    + ", or M for main menu): ");
            if (choice == null) {
                out.println("End of input. This draft is incomplete and is not reported as an XI.");
                return new CandidateChoice(null, true, 0);
            }
            String trimmed = choice.trim();
            if ("M".equalsIgnoreCase(trimmed)) {
                out.println("Returning to the main menu; this incomplete draft is discarded.");
                return new CandidateChoice(null, false, 0);
            }
            try {
                int minimumMinutes = Integer.parseInt(trimmed);
                if (minimumMinutes >= 1 && minimumMinutes < currentMinimumMinutes) {
                    return new CandidateChoice(null, false, minimumMinutes);
                }
            } catch (NumberFormatException ignored) {
                // Invalid input is retried below.
            }
            out.println("Invalid cutoff choice. Enter a whole number in range.");
        }
    }

    private static List<CandidateOption> withoutSelected(
            List<CandidateOption> rankedCandidates, StartingXI startingXI) {
        List<CandidateOption> available = new ArrayList<>();
        for (CandidateOption candidate : rankedCandidates) {
            boolean selected = false;
            for (Player player : startingXI.selected()) {
                if (candidate.player().id() == player.id()) {
                    selected = true;
                    break;
                }
            }
            if (!selected) {
                available.add(candidate);
            }
        }
        return List.copyOf(available);
    }

    private static void showCandidates(
            PrintStream out, Formation formation, String slot, List<CandidateOption> availableCandidates,
            int count, StartingXI startingXI, Map<String, OptionalDouble> selectedRoleScores) {
        int shown = Math.min(count, availableCandidates.size());
        for (int index = 0; index < shown; index++) {
            showCandidate(out, formation, slot, availableCandidates.get(index),
                    startingXI, selectedRoleScores);
        }
    }

    private static void showCandidate(
            PrintStream out, Formation formation, String slot, CandidateOption candidate,
            StartingXI startingXI, Map<String, OptionalDouble> selectedRoleScores) {
        Player player = candidate.player();
        if (candidate.roleScore().isPresent()) {
            out.printf(Locale.ROOT, "  #%d %s (%s, %d minutes) — RS %.1f%n",
                    player.id(), player.name(), candidatePositionLabel(player), player.minutes(),
                    candidate.roleScore().getAsDouble());
        } else {
            out.printf("  #%d %s (%s, %d minutes) — RS unavailable%n",
                    player.id(), player.name(), candidatePositionLabel(player), player.minutes());
        }

        List<String> estimates = new ArrayList<>();
        for (String selectedSlot : formation.slots()) {
            Optional<Player> teammate = startingXI.get(selectedSlot);
            if (teammate.isEmpty() || !formation.adjacent(slot, selectedSlot)) {
                continue;
            }
            OptionalDouble teammateScore = selectedRoleScores.getOrDefault(selectedSlot, OptionalDouble.empty());
            String value = "unavailable";
            if (candidate.roleScore().isPresent() && teammateScore.isPresent()) {
                double estimate = (candidate.roleScore().getAsDouble() + teammateScore.getAsDouble()) / 2.0;
                value = String.format(Locale.ROOT, "%.1f", estimate);
            }
            estimates.add(selectedSlot + " (#" + teammate.orElseThrow().id() + ") " + value);
        }
        if (!estimates.isEmpty()) {
            out.println("    Estimated fit: " + String.join(" | ", estimates));
        }
    }

    private static CandidateChoice selectCandidate(
            Scanner in, PrintStream out, Formation formation, String slot,
            List<CandidateOption> availableCandidates,
            StartingXI startingXI, Map<String, OptionalDouble> selectedRoleScores, int minimumMinutes) {
        boolean showAll = false;
        boolean canLower = availableCandidates.size() < TOP_CANDIDATE_COUNT && minimumMinutes > 1;
        while (true) {
            List<String> actions = new ArrayList<>();
            if (!availableCandidates.isEmpty()) {
                actions.add("Player ID");
            }
            if (!showAll && availableCandidates.size() > TOP_CANDIDATE_COUNT) {
                actions.add("A (show all)");
            }
            if (canLower) {
                actions.add("L (lower minutes)");
            }
            String prompt = actions.isEmpty() ? "M (main menu): "
                    : String.join(", ", actions) + ", or M (main menu): ";
            String choice = readLine(in, out, prompt);
            if (choice == null) {
                out.println("End of input. This draft is incomplete and is not reported as an XI.");
                return new CandidateChoice(null, true, 0);
            }
            String trimmed = choice.trim();
            if (canLower && "L".equalsIgnoreCase(trimmed)) {
                return readLowerCutoff(in, out, minimumMinutes);
            }
            if ("A".equalsIgnoreCase(trimmed) && !availableCandidates.isEmpty()) {
                showAll = true;
                out.println("All eligible unselected candidates (highest RS first):");
                showCandidates(out, formation, slot, availableCandidates, availableCandidates.size(),
                        startingXI, selectedRoleScores);
                continue;
            }
            if ("M".equalsIgnoreCase(trimmed)) {
                out.println("Returning to the main menu; this incomplete draft is discarded.");
                return new CandidateChoice(null, false, 0);
            }

            int playerId;
            try {
                playerId = Integer.parseInt(trimmed.startsWith("#") ? trimmed.substring(1) : trimmed);
            } catch (NumberFormatException exception) {
                out.println(availableCandidates.isEmpty() ? "Choose one of the options above."
                        : "Enter a listed player ID or use an option above.");
                continue;
            }
            if (isSelected(startingXI, playerId)) {
                out.println("That player is already selected; choose a different player.");
                continue;
            }
            CandidateOption candidate = findCandidate(
                    showAll ? availableCandidates : topCandidates(availableCandidates),
                    playerId);
            if (candidate != null) {
                return new CandidateChoice(candidate, false, 0);
            }
            if (!showAll && findCandidate(availableCandidates, playerId) != null) {
                out.println("That ID is eligible but not among the displayed candidates; enter A to list all.");
            } else {
                out.println("That player ID is not among the displayed candidates.");
            }
        }
    }

    private static List<CandidateOption> topCandidates(List<CandidateOption> availableCandidates) {
        return availableCandidates.subList(0, Math.min(TOP_CANDIDATE_COUNT, availableCandidates.size()));
    }

    private static CandidateOption findCandidate(List<CandidateOption> candidates, int playerId) {
        for (CandidateOption candidate : candidates) {
            if (candidate.player().id() == playerId) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isSelected(StartingXI startingXI, int playerId) {
        for (Player player : startingXI.selected()) {
            if (player.id() == playerId) {
                return true;
            }
        }
        return false;
    }

    private static void reportStartingXI(
            PrintStream out, Formation formation, StartingXI startingXI,
            Map<String, OptionalDouble> selectedRoleScores) {
        if (!startingXI.isComplete()) {
            out.println("Starting XI is incomplete; graph analysis was not run.");
            return;
        }

        out.println();
        out.println("=".repeat(72));
        out.println("STARTING XI ANDA");
        out.printf("Formasi %s | 11/11 pemain berbeda | Dipilih manual%n", formationName(formation));
        out.println("=".repeat(72));
        String row = "%-10s %-6s %-8s %-30s %12s%n";
        out.printf(row, "Lini", "Posisi", "ID", "Pemain", "Role Score");
        out.println("-".repeat(72));
        String previousLine = "";
        List<String> displaySlots = formation.slots().contains("CAM")
                ? List.of("GK", "LB", "LCB", "RCB", "RB", "DM1", "DM2", "CAM", "LW", "RW", "ST")
                : formation.slots();
        for (String slot : displaySlots) {
            Player player = startingXI.get(slot).orElseThrow();
            OptionalDouble score = selectedRoleScores.getOrDefault(slot, OptionalDouble.empty());
            String scoreText = score.isPresent()
                    ? String.format(Locale.ROOT, "%.1f", score.getAsDouble())
                    : "N/A";
            String line = switch (slot) {
                case "GK" -> "Kiper";
                case "LB", "LCB", "RCB", "RB" -> "Belakang";
                case "DM", "DM1", "DM2", "LCM", "RCM", "CAM" -> "Tengah";
                default -> "Depan";
            };
            if (!line.equals(previousLine) && !previousLine.isEmpty()) {
                out.println();
            }
            out.printf(row, line.equals(previousLine) ? "" : line, slot,
                    "#" + player.id(), fitColumn(player.name(), 30), scoreText);
            previousLine = line;
        }
        out.println("-".repeat(72));
        out.println("Role Score: estimasi kecocokan pemain untuk posisi yang dipilih.");
        out.println("N/A: data tidak cukup untuk menghitung skor; bukan berarti nol.");

        out.println();
        out.println("KONEKSI ANTARPOSISI - BFS");
        out.println("-".repeat(72));
        Map<String, OptionalDouble> graphScores = new HashMap<>();
        for (String slot : formation.slots()) {
            graphScores.put(slot, selectedRoleScores.getOrDefault(slot, OptionalDouble.empty()));
        }
        TacticalGraph graph = TacticalGraph.fromScores(formation, graphScores);
        int goalkeeper = formation.slots().indexOf("GK");
        int striker = formation.slots().indexOf("ST");
        List<Integer> reachableVertices = graph.bfs(goalkeeper);
        Set<Integer> reachable = new HashSet<>(reachableVertices);
        out.printf("Terjangkau dari kiper : %d/11 posisi, termasuk GK%n", reachable.size());

        List<String> unreachableSlots = new ArrayList<>();
        for (int index = 0; index < formation.slots().size(); index++) {
            if (!reachable.contains(index)) {
                unreachableSlots.add(formatSlot(formation, startingXI, index));
            }
        }
        if (unreachableSlots.isEmpty()) {
            out.println("Tidak terjangkau     : Tidak ada");
            out.println("Seluruh posisi terhubung ke kiper dalam model estimasi ini.");
        } else {
            out.println("Tidak terjangkau:");
            for (String slot : unreachableSlots) {
                out.println("- " + slot);
            }
            out.println("Koneksi dapat terputus karena skor N/A atau estimasi di bawah ambang 40.");
        }

        out.println();
        out.println("RUTE BIAYA MINIMUM - DIJKSTRA");
        out.println("-".repeat(72));
        Optional<TacticalGraph.PathResult> route = graph.shortestPath(goalkeeper, striker);
        if (route.isEmpty()) {
            out.println("Rute GK -> ST tidak ditemukan dalam model estimasi ini.");
        } else {
            TacticalGraph.PathResult path = route.orElseThrow();
            List<String> slots = new ArrayList<>();
            for (int vertex : path.vertices()) {
                slots.add(formation.slots().get(vertex));
            }
            out.println(String.join(" -> ", slots));
            out.println();
            int step = 1;
            for (int vertex : path.vertices()) {
                String slot = formation.slots().get(vertex);
                out.printf("%d. %-4s %s%n", step++, slot, startingXI.get(slot).orElseThrow().name());
            }
            out.printf(Locale.ROOT, "%nTotal biaya model: %.1f%n", path.cost());
            out.println("Biaya = jumlah (100 - estimasi kompatibilitas) sepanjang rute.");
            out.println("Dijkstra memilih rute dengan total biaya paling rendah.");
        }
        out.println();
        out.println("Catatan: simulasi koneksi, bukan prediksi alur umpan atau chemistry nyata.");
    }

    private static String formatSlot(Formation formation, StartingXI startingXI, int index) {
        String slot = formation.slots().get(index);
        Player player = startingXI.get(slot).orElseThrow();
        return slot + " (#" + player.id() + " " + player.name() + ")";
    }

    private static void showDatabase(PrintStream out, List<Player> players) {
        out.printf("%nPlayer database (%d players)%n", players.size());
        if (players.isEmpty()) {
            out.println("No players found in the loaded file.");
            return;
        }
        String row = "%-7s %-31s %-12s %5s %5s %5s %5s %3s%n";
        out.printf(row, "ID", "Player", "Position", "Min", "Goals", "xG", "Saves", "CS");
        out.println("-".repeat(80));
        for (Player player : players) {
            out.printf(row, "#" + player.id(), fitColumn(player.name(), 31),
                    fitColumn(candidatePositionLabel(player), 12),
                    player.hasMinutes() ? Integer.toString(player.minutes()) : "-",
                    metricText(player, "goals"), metricText(player, "xG"),
                    metricText(player, "saves"), metricText(player, "cleanSheets"));
        }
        out.println("CS = clean sheets | - = unavailable");
        out.println("For more stats, choose 6 from the main menu and enter a player ID.");
        if (players.stream().anyMatch(player -> player.confirmedPositionTmTag().isPresent())) {
            out.println("* = optional position, accepted for this session (unverified)");
        }
    }

    private static void showPlayerStats(Scanner in, PrintStream out, List<Player> players) {
        if (players.isEmpty()) {
            out.println("No players found in the loaded file.");
            return;
        }
        while (true) {
            String input = readLine(in, out, "Player ID (or M for main menu): ");
            if (input == null || "M".equalsIgnoreCase(input.trim())) {
                return;
            }
            String id = input.trim();
            if (id.startsWith("#")) {
                id = id.substring(1);
            }
            for (Player player : players) {
                if (Integer.toString(player.id()).equals(id)) {
                    printPlayerStats(out, player);
                    return;
                }
            }
            out.println("No player with that ID.");
        }
    }

    private static void printPlayerStats(PrintStream out, Player player) {
        out.printf("%n#%d %s%n", player.id(), player.name());
        out.println("Position: " + (player.positions().stream().allMatch(String::isBlank)
                ? "unavailable" : candidatePositionLabel(player)));
        boolean catalogue = player.scoringProfile() == Player.ScoringProfile.PL_CATALOGUE;
        out.println(catalogue ? "\nFPL season totals" : "\nSeason totals");
        out.printf("%s: %s%n", catalogue ? "FPL season minutes" : "Minutes",
                player.hasMinutes() ? Integer.toString(player.minutes()) : "unavailable");
        printStat(out, player, "Goals", "goals");
        printStat(out, player, "Expected goals (xG)", "xG");
        printStat(out, player, "Saves", "saves");
        printStat(out, player, "Clean sheets", "cleanSheets");
        if (catalogue) {
            out.println("\nOpta totals from the catalogue");
            printStat(out, player, "Opta minutes", "opta_mins_played");
            printStat(out, player, "Goals", "opta_goals");
            printStat(out, player, "Expected goals (xG)", "opta_xg");
            printStat(out, player, "Shots on target", "opta_shots_on_target");
            printStat(out, player, "Non-penalty goals", "opta_np_goals");
            printStat(out, player, "Non-penalty shots on target", "opta_np_shots_on_target");
            printStat(out, player, "Assists", "opta_assists");
            printStat(out, player, "Open-play chances created", "opta_op_chances_created");
            printStat(out, player, "Successful open-play crosses", "opta_successful_op_crosses");
            printStat(out, player, "Successful passes", "opta_successful_passes");
            printStat(out, player, "Progressive carries", "opta_progressive_carries");
            printStat(out, player, "Aerial duels won", "opta_aerial_duels_won");
            printStat(out, player, "Interceptions", "opta_interceptions");
            printStat(out, player, "Recoveries", "opta_recoveries");
            printStat(out, player, "Clearances", "opta_clearances");
        }
    }

    private static void printStat(PrintStream out, Player player, String label, String metric) {
        String value = metricText(player, metric);
        out.printf("%s: %s%n", label, value.equals("-") ? "unavailable" : value);
    }

    private static String fitColumn(String text, int width) {
        String line = text.replaceAll("\\p{Cntrl}", " ");
        return line.length() <= width ? line : line.substring(0, width - 1) + "…";
    }

    private static String metricText(Player player, String metric) {
        OptionalDouble value = player.metric(metric);
        if (value.isEmpty()) {
            return "-";
        }
        String text = Double.toString(value.getAsDouble());
        if (text.endsWith(".0")) {
            text = text.substring(0, text.length() - 2);
        }
        return text;
    }

    private static void showInfo(PrintStream out, List<Player> players, Path csvPath,
                                 boolean catalogueMode, Path roster) {
        out.println("\nData & scoring notes");
        if (csvPath != null) {
            out.println("CSV argument: " + csvPath);
        }
        if (roster != null) {
            out.println("Active roster and supported positions: " + roster);
            out.println("A player without snapshot minutes appears in the database but is not eligible for an XI.");
        }
        out.println("Provenance: caller-supplied players; source and snapshot are unverified.");
        out.println("Role Scores and position mappings are provisional. Missing stats stay unavailable.");
        out.println("Estimated fit is a model output; it does not measure on-field chemistry.");
        out.println("Graph: average the two role scores; include a link at 40 or above, with cost 100 minus the estimate.");
        boolean catalogue = catalogueMode || (!players.isEmpty()
                && players.get(0).scoringProfile() == Player.ScoringProfile.PL_CATALOGUE);
        if (catalogue) {
            out.println("Input: caller-supplied CSV expected in pl-catalogue players.csv format; "
                    + "file identity, source, season, capture date, and reuse rights are not verified.");
            out.println("The imported fields are not a comprehensive stat set. Blank or unsupported inputs remain missing.");
            if (roster != null) {
                out.println("Listed roster positions count for lineup eligibility; a slash separates supported positions.");
            } else if (hasPositionTmColumn(players)) {
                out.println("Positions use proposed exact translations of position_detail labels; these do not verify "
                        + "player versatility or slot eligibility.");
                out.println("Raw position_tm labels are retained as unverified catalogue source labels; "
                        + "review and confirm them per player to add eligibility.");
            } else {
                out.println("No position_tm labels are available for review in the loaded player list.");
            }
            out.println("Proposed catalogue Role Score profile: mixed FPL goalkeeper and Opta outfield fields.");
            out.println("FPL season_minutes remains the eligibility cutoff; GK per-90 uses it, while outfield per-90 "
                    + "uses opta_mins_played only (no FPL-minute fallback).");
            out.println("ST uses total opta_goals/opta_xg/opta_shots_on_target, not non-penalty substitutes; "
                    + "opta_np_goals and opta_np_shots_on_target are explicitly non-penalty fields.");
            out.println("Catalogue field definitions and weights are provisional; Opta provider semantics and reuse "
                    + "rights are unverified; scores are not official ratings.");
        } else {
            out.println("Canonical Role Score profile remains in effect for canonical CSV and synthetic players.");
        }
    }

    private static String readLine(Scanner in, PrintStream out, String prompt) {
        out.print(prompt);
        out.flush();
        return in.hasNextLine() ? in.nextLine() : null;
    }

    private static String formationName(Formation formation) {
        return formation.slots().contains("DM")
                ? "4-3-3" : "4-2-3-1";
    }

    private record CandidateChoice(CandidateOption candidate, boolean endOfInput, int lowerCutoff) {
    }

    private record CandidateOption(Player player, OptionalDouble roleScore) {
    }
}
