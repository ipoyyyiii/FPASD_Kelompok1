import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
    private static final String LAST_XI_OPTION = "5";
    private static final String REVIEW_OPTION = "6";
    private static final String EXPORT_DIR_PROPERTY = "rdtl.export.dir";
    private static final int CARD_CELL = 34;
    private static final int BANNER_WIDTH = 42;
    private static final int PITCH_CELL = 16;
    private static final int PITCH_WIDTH = PITCH_CELL * 4;
    private static final int POSITION_WIDTH = 12;
    private static final int MAX_PLAYER_LABEL = 36;
    private static final int REPORT_WIDTH = 72;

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
            ConsoleStyle.configureFromSystem();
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

        printBanner(out);
        out.printf(roster == null ? "%d players loaded%n" : "%d active squad players loaded%n",
                currentPlayers.size());
        boolean canReviewPositionTm = hasPositionTmColumn(currentPlayers);
        LastLineup[] lastLineup = new LastLineup[1];
        while (true) {
            out.println();
            out.println(sectionTitle("Main menu"));
            out.println("  1. Build a Starting XI");
            out.println("  2. View player database");
            out.println("  3. View player stats by ID");
            out.println("  4. Data & scoring info");
            out.println("  " + LAST_XI_OPTION + ". View last Starting XI"
                    + (lastLineup[0] == null ? "" : " (" + formationName(lastLineup[0].formation()) + ")"));
            if (canReviewPositionTm) {
                out.println("  " + REVIEW_OPTION + ". Review optional player positions");
            }
            out.println("  0. Exit");
            String choice = readLine(in, out, "Choose an option: ");
            if (choice == null) {
                out.println("End of input. Exiting.");
                return;
            }

            switch (choice.trim()) {
                case "1" -> {
                    if (!buildStartingXI(in, out, currentPlayers, lastLineup)) {
                        return;
                    }
                }
                case "2" -> {
                    showDatabase(out, currentPlayers);
                    pause(in, out);
                }
                case "3" -> {
                    if (showPlayerStats(in, out, currentPlayers)) {
                        pause(in, out);
                    }
                }
                case "4" -> {
                    showInfo(out, currentPlayers, csvPath, catalogueMode, roster);
                    pause(in, out);
                }
                case LAST_XI_OPTION -> showLastLineup(in, out, lastLineup[0]);
                case REVIEW_OPTION -> {
                    if (canReviewPositionTm) {
                        currentPlayers = reviewPositionTm(in, out, currentPlayers);
                    } else {
                        out.println("Invalid menu option. Choose one of the options above.");
                    }
                }
                case "0" -> {
                    out.println("Goodbye.");
                    return;
                }
                default -> out.println("Invalid menu option. Choose one of the options above.");
            }
        }
    }

    private static void printBanner(PrintStream out) {
        String line = ConsoleStyle.glyph("═", "=").repeat(BANNER_WIDTH);
        String side = ConsoleStyle.red(ConsoleStyle.glyph("║", "|"));
        out.println(ConsoleStyle.red(ConsoleStyle.glyph("╔", "+") + line + ConsoleStyle.glyph("╗", "+")));
        out.println(side + ConsoleStyle.bold(center("RED DEVIL TACTICAL LAB", BANNER_WIDTH)) + side);
        out.println(side + center("Manchester United Starting XI builder", BANNER_WIDTH) + side);
        out.println(ConsoleStyle.red(ConsoleStyle.glyph("╚", "+") + line + ConsoleStyle.glyph("╝", "+")));
    }

    private static String sectionTitle(String title) {
        int side = Math.max(2, (BANNER_WIDTH + 2 - title.length() - 2) / 2);
        String rule = ConsoleStyle.glyph("─", "-").repeat(side);
        return ConsoleStyle.red(rule) + " " + ConsoleStyle.bold(title) + " " + ConsoleStyle.red(rule);
    }

    private static String roleName(String slot) {
        return switch (slot) {
            case "GK" -> "Goalkeeper";
            case "LB" -> "Left-Back";
            case "RB" -> "Right-Back";
            case "LCB" -> "Left Centre-Back";
            case "RCB" -> "Right Centre-Back";
            case "DM", "DM1", "DM2" -> "Defensive Midfielder";
            case "LCM" -> "Left Central Midfielder";
            case "RCM" -> "Right Central Midfielder";
            case "LW" -> "Left Winger";
            case "RW" -> "Right Winger";
            case "CAM" -> "Attacking Midfielder";
            case "ST" -> "Striker";
            default -> slot;
        };
    }

    private static void pause(Scanner in, PrintStream out) {
        readLine(in, out, "\nPress Enter to return to the main menu...");
    }

    private static boolean buildStartingXI(Scanner in, PrintStream out, List<Player> players,
                                           LastLineup[] lastLineup) {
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
        int step = 0;
        String lastNotice = null;
        nextSlot:
        while (step < slots.size()) {
            String slot = slots.get(step);
            int minimumMinutes = MINIMUM_MINUTES;
            if (ConsoleStyle.interactive() && lastNotice != null) {
                // Redraw in place: the pitch already shows every earlier pick. The first pick is
                // not cleared so the formation intro and any coverage warning stay visible.
                out.print(ConsoleStyle.clearScreen());
                out.println(sectionTitle("Formation " + formationName(formation)));
                out.println(lastNotice);
            }
            out.println();
            printPitch(out, formation, startingXI, slot);
            while (true) {
                Map<Integer, OptionalDouble> fullCohortScores =
                        RoleScorer.score(players, slot, minimumMinutes);
                List<CandidateOption> rankedCandidates = rankedCandidates(
                        formation, slot, playerIndex, fullCohortScores, minimumMinutes);
                List<CandidateOption> availableCandidates = withoutSelected(rankedCandidates, startingXI);

                out.printf("%n%s%n", ConsoleStyle.bold(String.format("Pick %d/%d " + ConsoleStyle.glyph("—", "-") + " %s (%s)",
                        step + 1, slots.size(), slot, roleName(slot))));
                out.printf(Locale.ROOT, "Slot %s " + ConsoleStyle.glyph("—", "-") + " %d eligible candidate(s) at cutoff %d minutes.%n",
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
                        minimumMinutes, players, step > 0);
                if (choice.lowerCutoff() > 0) {
                    minimumMinutes = choice.lowerCutoff();
                    continue;
                }
                if (choice.back()) {
                    String previousSlot = slots.get(step - 1);
                    Player removed = startingXI.remove(previousSlot).orElseThrow();
                    selectedRoleScores.remove(previousSlot);
                    lastNotice = ConsoleStyle.yellow(String.format("Undid the %s pick (%s). Choose %s again.",
                            previousSlot, removed.name(), previousSlot));
                    out.println(lastNotice);
                    step--;
                    continue nextSlot;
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
                    lastNotice = String.format(Locale.ROOT, "Selected %s for %s (RS %.1f).",
                            selected.player().name(), slot, selected.roleScore().getAsDouble());
                } else {
                    lastNotice = String.format("Selected %s for %s (RS unavailable).",
                            selected.player().name(), slot);
                }
                lastNotice = ConsoleStyle.green(ConsoleStyle.glyph("✓", "OK") + " ") + lastNotice;
                out.println(lastNotice);
                step++;
                continue nextSlot;
            }
        }

        if (ConsoleStyle.interactive()) {
            out.print(ConsoleStyle.clearScreen());
        }
        reportStartingXI(out, formation, startingXI, selectedRoleScores);
        lastLineup[0] = new LastLineup(formation, startingXI, Map.copyOf(selectedRoleScores), LocalDateTime.now());
        out.println();
        out.println(ConsoleStyle.dim("Tip: choose " + LAST_XI_OPTION
                + " in the main menu to view this XI again or save it to a text file."));
        return true;
    }

    private static void showLastLineup(Scanner in, PrintStream out, LastLineup lineup) {
        if (lineup == null) {
            out.println(ConsoleStyle.yellow("No Starting XI has been built in this session yet. Choose 1 to build one."));
            return;
        }
        reportStartingXI(out, lineup.formation(), lineup.startingXI(), lineup.roleScores());
        String answer = readLine(in, out, "\nS = save to a text file, Enter = back to main menu: ");
        if (answer == null || !"S".equalsIgnoreCase(answer.trim())) {
            return;
        }
        try {
            Path saved = exportLineup(lineup);
            out.println(ConsoleStyle.green(ConsoleStyle.glyph("✓", "OK") + " Saved to " + saved));
        } catch (IOException exception) {
            out.println(ConsoleStyle.yellow("Could not save the file: " + exception.getMessage()));
        }
        pause(in, out);
    }

    /** Writes the plain-text report (no colour codes) to hasil/ or the rdtl.export.dir folder. */
    private static Path exportLineup(LastLineup lineup) throws IOException {
        String report = ConsoleStyle.plain(() -> {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            PrintStream text = new PrintStream(bytes, true, StandardCharsets.UTF_8);
            text.println("Red Devil Tactical Lab - Starting XI");
            text.println("Built: " + lineup.builtAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            reportStartingXI(text, lineup.formation(), lineup.startingXI(), lineup.roleScores());
            return bytes.toString(StandardCharsets.UTF_8);
        });
        Path folder = Path.of(System.getProperty(EXPORT_DIR_PROPERTY, "hasil"));
        Files.createDirectories(folder);
        String stamp = lineup.builtAt().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path file = folder.resolve("starting-xi-" + formationName(lineup.formation()) + "-" + stamp + ".txt");
        Files.writeString(file, report, StandardCharsets.UTF_8);
        return file.toAbsolutePath().normalize();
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
                        "Press M for the main menu, then option %s to review #%d %s as an optional DM.%n",
                        REVIEW_OPTION, player.id(), player.name()));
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

    /** "4-3-3    GK | LB LCB RCB RB | DM | LCM RCM | LW ST RW", read from the back line forward. */
    private static String formationOutline(Formation formation) {
        List<String> lines = new ArrayList<>();
        List<List<String>> rows = formation.pitchRows();
        for (int index = rows.size() - 1; index >= 0; index--) {
            lines.add(String.join(" ", rows.get(index)));
        }
        return String.format("%-8s %s", formationName(formation), ConsoleStyle.dim(String.join(" | ", lines)));
    }

    private static Formation chooseFormation(Scanner in, PrintStream out) {
        while (true) {
            out.println();
            out.println(sectionTitle("Choose formation"));
            out.println("  1. " + formationOutline(Formation.of("4-3-3")));
            out.println("  2. " + formationOutline(Formation.of("4-2-3-1")));
            out.println("  M. Return to main menu");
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
                return CandidateChoice.inputEnded();
            }
            String trimmed = choice.trim();
            if ("M".equalsIgnoreCase(trimmed)) {
                out.println("Returning to the main menu; this incomplete draft is discarded.");
                return CandidateChoice.mainMenu();
            }
            try {
                int minimumMinutes = Integer.parseInt(trimmed);
                if (minimumMinutes >= 1 && minimumMinutes < currentMinimumMinutes) {
                    return new CandidateChoice(null, false, minimumMinutes, false);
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
        List<Player> shownPlayers = new ArrayList<>();
        for (int index = 0; index < shown; index++) {
            shownPlayers.add(availableCandidates.get(index).player());
        }
        int labelWidth = playerLabelWidth(shownPlayers);
        out.println(ConsoleStyle.dim(String.format("  %-" + labelWidth + "s %-" + POSITION_WIDTH + "s %5s  %s",
                "Player", "Position", "Min", "Role Score")));
        for (int index = 0; index < shown; index++) {
            showCandidate(out, formation, slot, availableCandidates.get(index),
                    startingXI, selectedRoleScores, labelWidth);
        }
    }

    private static String playerLabel(Player player) {
        return "#" + player.id() + " " + player.name();
    }

    /** Width of the "#id name" column so every row in one table lines up. */
    private static int playerLabelWidth(List<Player> players) {
        int width = "Player".length();
        for (Player player : players) {
            width = Math.max(width, playerLabel(player).length());
        }
        return Math.min(width, MAX_PLAYER_LABEL);
    }

    private static void showCandidate(
            PrintStream out, Formation formation, String slot, CandidateOption candidate,
            StartingXI startingXI, Map<String, OptionalDouble> selectedRoleScores, int labelWidth) {
        Player player = candidate.player();
        out.printf("  %-" + labelWidth + "s %-" + POSITION_WIDTH + "s %5d  %s%n",
                fitColumn(playerLabel(player), labelWidth),
                fitColumn(candidatePositionLabel(player), POSITION_WIDTH),
                player.minutes(), ConsoleStyle.roleScoreCell(candidate.roleScore()));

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
            StartingXI startingXI, Map<String, OptionalDouble> selectedRoleScores, int minimumMinutes,
            List<Player> allPlayers, boolean canGoBack) {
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
            if (canGoBack) {
                actions.add("B (undo last pick)");
            }
            String prompt = actions.isEmpty() ? "M (main menu): "
                    : String.join(", ", actions) + ", or M (main menu): ";
            String choice = readLine(in, out, prompt);
            if (choice == null) {
                out.println("End of input. This draft is incomplete and is not reported as an XI.");
                return CandidateChoice.inputEnded();
            }
            String trimmed = choice.trim();
            if (canLower && "L".equalsIgnoreCase(trimmed)) {
                return readLowerCutoff(in, out, minimumMinutes);
            }
            if (canGoBack && "B".equalsIgnoreCase(trimmed)) {
                return new CandidateChoice(null, false, 0, true);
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
                return CandidateChoice.mainMenu();
            }

            int playerId;
            try {
                playerId = Integer.parseInt(trimmed.startsWith("#") ? trimmed.substring(1) : trimmed);
            } catch (NumberFormatException exception) {
                out.println(ConsoleStyle.yellow(availableCandidates.isEmpty() ? "Choose one of the options above."
                        : "Enter a listed player ID or use an option above."));
                continue;
            }
            if (isSelected(startingXI, playerId)) {
                out.println(ConsoleStyle.yellow("That player is already selected; choose a different player."));
                continue;
            }
            CandidateOption candidate = findCandidate(
                    showAll ? availableCandidates : topCandidates(availableCandidates),
                    playerId);
            if (candidate != null) {
                return new CandidateChoice(candidate, false, 0, false);
            }
            if (!showAll && findCandidate(availableCandidates, playerId) != null) {
                out.println(ConsoleStyle.yellow(
                        "That ID is eligible but not among the displayed candidates; enter A to list all."));
            } else {
                out.println(ConsoleStyle.yellow(
                        whyNotSelectable(formation, slot, allPlayers, playerId, minimumMinutes, canLower)));
            }
        }
    }

    /** Explains why a typed ID cannot fill the slot, instead of a generic rejection. */
    private static String whyNotSelectable(Formation formation, String slot, List<Player> allPlayers,
                                           int playerId, int minimumMinutes, boolean canLower) {
        Player player = null;
        for (Player candidate : allPlayers) {
            if (candidate.id() == playerId) {
                player = candidate;
                break;
            }
        }
        if (player == null) {
            return "That player ID is not among the displayed candidates (no player has ID " + playerId + ").";
        }
        String who = "#" + player.id() + " " + player.name() + " (" + candidatePositionLabel(player) + ")";
        if (!formation.eligible(player, slot)) {
            return who + " cannot play " + slot + ". This slot accepts: "
                    + String.join(", ", formation.allowedPositions(slot)) + ".";
        }
        if (!player.hasMinutes()) {
            return who + " has no recorded minutes, so cannot be picked for an XI.";
        }
        if (player.minutes() < minimumMinutes) {
            return who + " has " + player.minutes() + " minutes, below the current cutoff of "
                    + minimumMinutes + " minutes." + (canLower ? " Enter L to lower the cutoff." : "");
        }
        return "That player ID is not among the displayed candidates.";
    }

    private static void printPitch(PrintStream out, Formation formation, StartingXI startingXI,
                                   String currentSlot) {
        String edge = ConsoleStyle.green("|");
        String border = ConsoleStyle.green("+" + "-".repeat(PITCH_WIDTH + 2) + "+");
        out.println(border);
        boolean firstRow = true;
        for (List<String> row : formation.pitchRows()) {
            if (!firstRow) {
                out.println(edge + " " + " ".repeat(PITCH_WIDTH) + " " + edge);
            }
            firstRow = false;
            // Pad from the plain cell widths so colour codes never shift the alignment.
            int used = row.size() * PITCH_CELL;
            String leftPad = " ".repeat((PITCH_WIDTH - used) / 2);
            String rightPad = " ".repeat(PITCH_WIDTH - used - (PITCH_WIDTH - used) / 2);
            StringBuilder labels = new StringBuilder(leftPad);
            StringBuilder names = new StringBuilder(leftPad);
            for (String slot : row) {
                boolean current = slot.equals(currentSlot);
                String label = center(current ? ">" + slot + "<" : slot, PITCH_CELL);
                Optional<Player> player = startingXI.get(slot);
                String name = center(player.map(selected -> pitchName(selected.name()))
                        .orElse(current ? "?" : "-"), PITCH_CELL);
                if (current) {
                    labels.append(ConsoleStyle.yellow(label));
                    names.append(ConsoleStyle.yellow(name));
                } else {
                    labels.append(ConsoleStyle.dim(label));
                    names.append(player.isPresent() ? ConsoleStyle.bold(name) : ConsoleStyle.dim(name));
                }
            }
            out.println(edge + " " + labels + rightPad + " " + edge);
            out.println(edge + " " + names + rightPad + " " + edge);
        }
        out.println(border);
    }

    private static String pitchName(String name) {
        String clean = name.replaceAll("\\p{Cntrl}", " ").trim();
        int width = PITCH_CELL - 2;
        if (clean.length() <= width) {
            return clean;
        }
        return fitColumn(clean.substring(clean.lastIndexOf(' ') + 1), width);
    }

    private static String center(String text, int width) {
        String fitted = text.length() > width ? fitColumn(text, width) : text;
        int left = (width - fitted.length()) / 2;
        return " ".repeat(left) + fitted + " ".repeat(width - fitted.length() - left);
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
        out.println(ConsoleStyle.red("=".repeat(REPORT_WIDTH)));
        out.println(ConsoleStyle.bold("STARTING XI ANDA"));
        out.printf("Formasi %s | 11/11 pemain berbeda | Dipilih manual%n", formationName(formation));
        out.println(ConsoleStyle.red("=".repeat(REPORT_WIDTH)));
        printPitch(out, formation, startingXI, null);
        out.println();

        // 4-2-3-1 lists CAM before the wingers so each line group stays together.
        List<String> displaySlots = formation.slots().contains("CAM")
                ? List.of("GK", "LB", "LCB", "RCB", "RB", "DM1", "DM2", "CAM", "LW", "RW", "ST")
                : formation.slots();
        List<Player> lineup = new ArrayList<>();
        for (String slot : displaySlots) {
            lineup.add(startingXI.get(slot).orElseThrow());
        }
        int labelWidth = playerLabelWidth(lineup);
        String row = "%-8s %-5s %-" + labelWidth + "s %-" + POSITION_WIDTH + "s %s%n";
        out.print(ConsoleStyle.dim(String.format(row, "Lini", "Slot", "Pemain", "Posisi", "Role Score")));
        out.println("-".repeat(REPORT_WIDTH));
        String previousLine = "";
        double total = 0.0;
        int scored = 0;
        for (String slot : displaySlots) {
            Player player = startingXI.get(slot).orElseThrow();
            OptionalDouble score = selectedRoleScores.getOrDefault(slot, OptionalDouble.empty());
            if (score.isPresent()) {
                total += score.getAsDouble();
                scored++;
            }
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
                    fitColumn(playerLabel(player), labelWidth),
                    fitColumn(candidatePositionLabel(player), POSITION_WIDTH), reportScoreCell(score));
            previousLine = line;
        }
        out.println("-".repeat(REPORT_WIDTH));
        if (scored == 0) {
            out.println("Rata-rata RS: N/A (tidak ada pemain dengan Role Score)");
        } else {
            double average = total / scored;
            out.println("Rata-rata RS: " + ConsoleStyle.byScore(average, String.format(Locale.ROOT, "%.1f", average))
                    + String.format(" (%d dari 11 pemain memiliki skor)", scored));
        }
        out.println(ConsoleStyle.dim("Role Score: estimasi kecocokan pemain untuk posisi yang dipilih."));
        out.println(ConsoleStyle.dim("N/A: data tidak cukup untuk menghitung skor; bukan berarti nol."));

        out.println();
        out.println(ConsoleStyle.bold("KONEKSI ANTARPOSISI - BFS"));
        out.println("-".repeat(REPORT_WIDTH));
        Map<String, OptionalDouble> graphScores = new HashMap<>();
        for (String slot : formation.slots()) {
            graphScores.put(slot, selectedRoleScores.getOrDefault(slot, OptionalDouble.empty()));
        }
        TacticalGraph graph = TacticalGraph.fromScores(formation, graphScores);
        int goalkeeper = formation.slots().indexOf("GK");
        int striker = formation.slots().indexOf("ST");
        List<Integer> reachableVertices = graph.bfs(goalkeeper);
        Set<Integer> reachable = new HashSet<>(reachableVertices);
        String reachText = String.format("%d/11 posisi, termasuk GK", reachable.size());
        out.println("Terjangkau dari kiper : " + (reachable.size() == formation.slots().size()
                ? ConsoleStyle.green(reachText + " " + ConsoleStyle.glyph("✓", "OK")) : ConsoleStyle.yellow(reachText)));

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
            out.println(ConsoleStyle.yellow("Tidak terjangkau:"));
            for (String slot : unreachableSlots) {
                out.println("- " + slot);
            }
            out.println("Koneksi dapat terputus karena skor N/A atau estimasi di bawah ambang 40.");
        }

        out.println();
        out.println(ConsoleStyle.bold("RUTE BIAYA MINIMUM - DIJKSTRA"));
        out.println("-".repeat(REPORT_WIDTH));
        Optional<TacticalGraph.PathResult> route = graph.shortestPath(goalkeeper, striker);
        if (route.isEmpty()) {
            out.println(ConsoleStyle.yellow("Rute GK -> ST tidak ditemukan dalam model estimasi ini."));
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
                out.printf("%d. %-4s %s%n", step++, slot, playerLabel(startingXI.get(slot).orElseThrow()));
            }
            out.printf(Locale.ROOT, "%nTotal biaya model: %s%n",
                    ConsoleStyle.bold(String.format(Locale.ROOT, "%.1f", path.cost())));
            out.println("Biaya = jumlah (100 - estimasi kompatibilitas) sepanjang rute.");
            out.println("Dijkstra memilih rute dengan total biaya paling rendah.");
        }
        out.println();
        out.println(ConsoleStyle.dim("Catatan: simulasi koneksi, bukan prediksi alur umpan atau chemistry nyata."));
    }

    /** Report score cell: "50.0  █████░░░░░", coloured by band, or "N/A" when unscored. */
    private static String reportScoreCell(OptionalDouble score) {
        if (score.isEmpty()) {
            return ConsoleStyle.dim("N/A");
        }
        double value = score.getAsDouble();
        String number = String.format(Locale.ROOT, "%-5s", String.format(Locale.ROOT, "%.1f", value));
        return ConsoleStyle.byScore(value, number + " " + ConsoleStyle.bar(value));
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
        String row = "%-7s %-31s %-12s %5s %5s %5s %5s %3s";
        out.println(ConsoleStyle.dim(String.format(row, "ID", "Player", "Position", "Min", "Goals", "xG",
                "Saves", "CS")));
        out.println("-".repeat(80));
        Map<String, List<Player>> groups = new java.util.LinkedHashMap<>();
        for (String group : List.of("Goalkeepers", "Defenders", "Midfielders", "Forwards", "Other")) {
            groups.put(group, new ArrayList<>());
        }
        for (Player player : players) {
            groups.get(positionGroup(player.position())).add(player);
        }
        boolean first = true;
        for (Map.Entry<String, List<Player>> group : groups.entrySet()) {
            if (group.getValue().isEmpty()) {
                continue;
            }
            if (!first) {
                out.println();
            }
            first = false;
            out.println(ConsoleStyle.red(group.getKey() + " (" + group.getValue().size() + ")"));
            for (Player player : group.getValue()) {
                String line = String.format(row, "#" + player.id(), fitColumn(player.name(), 31),
                        fitColumn(candidatePositionLabel(player), 12),
                        player.hasMinutes() ? Integer.toString(player.minutes()) : "-",
                        metricText(player, "goals"), metricText(player, "xG"),
                        metricText(player, "saves"), metricText(player, "cleanSheets"));
                boolean played = player.hasMinutes() && player.minutes() > 0;
                out.println(played ? line : ConsoleStyle.dim(line));
            }
        }
        out.println("-".repeat(80));
        out.println("CS = clean sheets | - = unavailable");
        out.println(ConsoleStyle.dim("Players without minutes are greyed out in colour mode and cannot join an XI."));
        out.println("For more stats, choose 3 from the main menu and enter a player ID.");
        if (players.stream().anyMatch(player -> player.confirmedPositionTmTag().isPresent())) {
            out.println("* = optional position, accepted for this session (unverified)");
        }
    }

    /** Database section for a primary position tag; wide midfielders sit with the wingers they cover. */
    private static String positionGroup(String position) {
        return switch (position.trim().toUpperCase(Locale.ROOT)) {
            case "GK" -> "Goalkeepers";
            case "LB", "RB", "CB", "LCB", "RCB", "LWB", "RWB" -> "Defenders";
            case "DM", "CDM", "CM", "LCM", "RCM", "CAM", "AM" -> "Midfielders";
            case "LW", "RW", "LM", "RM", "ST", "CF" -> "Forwards";
            default -> "Other";
        };
    }

    /** Returns true when a player's stats were printed. */
    private static boolean showPlayerStats(Scanner in, PrintStream out, List<Player> players) {
        if (players.isEmpty()) {
            out.println("No players found in the loaded file.");
            return false;
        }
        while (true) {
            String input = readLine(in, out, "Player ID (or M for main menu): ");
            if (input == null || "M".equalsIgnoreCase(input.trim())) {
                return false;
            }
            String id = input.trim();
            if (id.startsWith("#")) {
                id = id.substring(1);
            }
            for (Player player : players) {
                if (Integer.toString(player.id()).equals(id)) {
                    printPlayerStats(out, player);
                    return true;
                }
            }
            out.println("No player with that ID.");
        }
    }

    private static void printPlayerStats(PrintStream out, Player player) {
        int inner = CARD_CELL * 2 + 1;
        String vertical = ConsoleStyle.glyph("│", "|");
        String horizontal = ConsoleStyle.glyph("─", "-").repeat(inner + 2);
        String top = ConsoleStyle.glyph("┌", "+") + horizontal + ConsoleStyle.glyph("┐", "+");
        String divider = ConsoleStyle.glyph("├", "+") + horizontal + ConsoleStyle.glyph("┤", "+");
        String bottom = ConsoleStyle.glyph("└", "+") + horizontal + ConsoleStyle.glyph("┘", "+");

        String name = "#" + player.id() + " " + player.name();
        String position = "Position: " + (player.positions().stream().allMatch(String::isBlank)
                ? "unavailable" : candidatePositionLabel(player));
        int nameWidth = Math.max(1, inner - position.length() - 1);
        out.println();
        out.println(ConsoleStyle.red(top));
        out.println(cardLine(vertical, ConsoleStyle.bold(padRight(fitColumn(name, nameWidth), nameWidth))
                + " " + position, nameWidth + 1 + position.length(), inner));

        boolean catalogue = player.scoringProfile() == Player.ScoringProfile.PL_CATALOGUE;
        List<String> season = new ArrayList<>();
        season.add((catalogue ? "FPL season minutes" : "Minutes") + ": "
                + (player.hasMinutes() ? Integer.toString(player.minutes()) : "unavailable"));
        season.add(statCell(player, "Goals", "goals"));
        season.add(statCell(player, "Expected goals (xG)", "xG"));
        season.add(statCell(player, "Saves", "saves"));
        season.add(statCell(player, "Clean sheets", "cleanSheets"));
        printCardSection(out, catalogue ? "FPL season totals" : "Season totals", season,
                vertical, divider, inner);

        if (catalogue) {
            List<String> opta = List.of(
                    statCell(player, "Opta minutes", "opta_mins_played"),
                    statCell(player, "Goals", "opta_goals"),
                    statCell(player, "Expected goals (xG)", "opta_xg"),
                    statCell(player, "Shots on target", "opta_shots_on_target"),
                    statCell(player, "Non-penalty goals", "opta_np_goals"),
                    statCell(player, "Non-penalty shots on target", "opta_np_shots_on_target"),
                    statCell(player, "Assists", "opta_assists"),
                    statCell(player, "Open-play chances created", "opta_op_chances_created"),
                    statCell(player, "Successful open-play crosses", "opta_successful_op_crosses"),
                    statCell(player, "Successful passes", "opta_successful_passes"),
                    statCell(player, "Progressive carries", "opta_progressive_carries"),
                    statCell(player, "Aerial duels won", "opta_aerial_duels_won"),
                    statCell(player, "Interceptions", "opta_interceptions"),
                    statCell(player, "Recoveries", "opta_recoveries"),
                    statCell(player, "Clearances", "opta_clearances"));
            printCardSection(out, "Opta totals from the catalogue", opta, vertical, divider, inner);
        }
        out.println(ConsoleStyle.red(bottom));
    }

    /** One card section: a heading, then "Label: value" cells two per line. */
    private static void printCardSection(PrintStream out, String heading, List<String> cells,
                                         String vertical, String divider, int inner) {
        out.println(ConsoleStyle.red(divider));
        out.println(cardLine(vertical, ConsoleStyle.bold(heading), heading.length(), inner));
        for (int index = 0; index < cells.size(); index += 2) {
            String left = padRight(cells.get(index), CARD_CELL);
            String right = index + 1 < cells.size() ? cells.get(index + 1) : "";
            String text = left + " " + right;
            out.println(cardLine(vertical, text, text.length(), inner));
        }
    }

    /** Pads by visible length so colour codes inside the text never break the right border. */
    private static String cardLine(String vertical, String text, int visibleLength, int inner) {
        String border = ConsoleStyle.red(vertical);
        return border + " " + text + " ".repeat(Math.max(0, inner - visibleLength)) + " " + border;
    }

    private static String statCell(Player player, String label, String metric) {
        String value = metricText(player, metric);
        String cell = label + ": " + (value.equals("-") ? "unavailable" : value);
        return fitColumn(cell, CARD_CELL);
    }

    private static String padRight(String text, int width) {
        return text.length() >= width ? text : text + " ".repeat(width - text.length());
    }

    private static String fitColumn(String text, int width) {
        String line = text.replaceAll("\\p{Cntrl}", " ");
        return line.length() <= width ? line : line.substring(0, width - ConsoleStyle.glyph("…", "~").length())
                + ConsoleStyle.glyph("…", "~");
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
        boolean catalogue = catalogueMode || (!players.isEmpty()
                && players.get(0).scoringProfile() == Player.ScoringProfile.PL_CATALOGUE);
        out.println();
        out.println(sectionTitle("Data & scoring notes"));

        List<String> source = new ArrayList<>();
        if (csvPath != null) {
            source.add("CSV argument: " + csvPath);
        }
        if (roster != null) {
            source.add("Active roster and supported positions: " + roster);
        }
        source.add("Provenance: caller-supplied players; source and snapshot are unverified.");
        if (catalogue) {
            source.add("Input: caller-supplied CSV expected in pl-catalogue players.csv format.");
            source.add("Its file identity, source, season, capture date, and reuse rights are not verified.");
            source.add("The imported fields are not a comprehensive stat set. Blank or unsupported inputs remain missing.");
        }
        printInfoSection(out, "Data source", source);

        List<String> squad = new ArrayList<>();
        if (roster != null) {
            squad.add("A player without snapshot minutes appears in the database but is not eligible for an XI.");
        }
        if (catalogue) {
            if (roster != null) {
                squad.add("Listed roster positions count for lineup eligibility; a slash separates supported positions.");
            } else if (hasPositionTmColumn(players)) {
                squad.add("Positions are proposed exact translations of position_detail labels.");
                squad.add("These labels do not verify player versatility or slot eligibility.");
                squad.add("Raw position_tm labels are retained as unverified catalogue source labels.");
                squad.add("Review and confirm them per player (option " + REVIEW_OPTION + ") to add eligibility.");
            } else {
                squad.add("No position_tm labels are available for review in the loaded player list.");
            }
        }
        printInfoSection(out, "Squad & positions", squad);

        List<String> scoring = new ArrayList<>();
        scoring.add("Role Scores and position mappings are provisional. Missing stats stay unavailable.");
        if (catalogue) {
            scoring.add("Proposed catalogue Role Score profile: mixed FPL goalkeeper and Opta outfield fields.");
            scoring.add("FPL season_minutes remains the eligibility cutoff (default " + MINIMUM_MINUTES + " minutes).");
            scoring.add("Per-90 rates: GK uses season_minutes; outfield per-90 uses opta_mins_played only "
                    + "(no FPL-minute fallback).");
            scoring.add("ST uses total opta_goals/opta_xg/opta_shots_on_target (penalties included).");
            scoring.add("By contrast, opta_np_goals and opta_np_shots_on_target are explicitly non-penalty fields.");
            scoring.add("Catalogue field definitions and weights are provisional; scores are not official ratings.");
            scoring.add("Opta provider semantics and reuse rights are unverified.");
        } else {
            scoring.add("Canonical Role Score profile remains in effect for canonical CSV and synthetic players.");
        }
        printInfoSection(out, "Role Score (RS)", scoring);

        printInfoSection(out, "Compatibility graph", List.of(
                "Estimated fit is a model output; it does not measure on-field chemistry.",
                "Graph: average the two role scores; include a link at 40 or above, with cost 100 minus the estimate."));
    }

    private static void printInfoSection(PrintStream out, String heading, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        out.println();
        out.println(ConsoleStyle.bold(heading));
        for (String item : items) {
            out.println("  " + ConsoleStyle.glyph("•", "-") + " " + item);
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

    private record LastLineup(Formation formation, StartingXI startingXI,
                              Map<String, OptionalDouble> roleScores, LocalDateTime builtAt) {
    }

    private record CandidateChoice(CandidateOption candidate, boolean endOfInput, int lowerCutoff, boolean back) {
        static CandidateChoice inputEnded() {
            return new CandidateChoice(null, true, 0, false);
        }

        static CandidateChoice mainMenu() {
            return new CandidateChoice(null, false, 0, false);
        }
    }

    private record CandidateOption(Player player, OptionalDouble roleScore) {
    }
}
