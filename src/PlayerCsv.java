import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class PlayerCsv {
    private static final List<String> REQUIRED_HEADERS = List.of("id", "name", "position", "minutes");
    private static final List<String> CATALOGUE_REQUIRED_HEADERS =
            List.of("player_id", "first_name", "second_name", "team", "season_minutes", "position_detail");
    private static final Map<String, String> CATALOGUE_METRICS = Map.ofEntries(
            Map.entry("season_goals", "goals"),
            Map.entry("season_xg", "xG"),
            Map.entry("season_saves", "saves"),
            Map.entry("season_clean_sheets", "cleanSheets"),
            Map.entry("opta_interceptions", "opta_interceptions"),
            Map.entry("opta_recoveries", "opta_recoveries"),
            Map.entry("opta_successful_op_crosses", "opta_successful_op_crosses"),
            Map.entry("opta_op_chances_created", "opta_op_chances_created"),
            Map.entry("opta_progressive_carries", "opta_progressive_carries"),
            Map.entry("opta_aerial_duels_won", "opta_aerial_duels_won"),
            Map.entry("opta_clearances", "opta_clearances"),
            Map.entry("opta_successful_passes", "opta_successful_passes"),
            Map.entry("opta_assists", "opta_assists"),
            Map.entry("opta_np_shots_on_target", "opta_np_shots_on_target"),
            Map.entry("opta_np_goals", "opta_np_goals"),
            Map.entry("opta_goals", "opta_goals"),
            Map.entry("opta_xg", "opta_xg"),
            Map.entry("opta_shots_on_target", "opta_shots_on_target"),
            Map.entry("opta_mins_played", "opta_mins_played"));
    private static final Map<String, String> CATALOGUE_POSITIONS = Map.of(
            "Goalkeeper", "GK",
            "Left-Back", "LB",
            "Right-Back", "RB",
            "Centre-Back", "CB",
            "Defensive Midfield", "DM",
            "Central Midfield", "CM",
            "Left Winger", "LW",
            "Right Winger", "RW",
            "Attacking Midfield", "CAM",
            "Centre-Forward", "ST");

    private PlayerCsv() {
    }

    public static List<Player> load(Path path) throws IOException {
        List<CsvRecord> records = readRecords(path);
        if (records.isEmpty()) {
            throw invalid(1, 1, "header", "missing CSV header");
        }

        CsvRecord header = records.get(0);
        Map<String, Integer> columns = new HashMap<>();
        for (int index = 0; index < header.fields.size(); index++) {
            String name = header.fields.get(index);
            if (name.isBlank()) {
                throw invalid(header.line, index + 1, "header", "empty column name");
            }
            if (columns.putIfAbsent(name, index) != null) {
                throw invalid(header.line, index + 1, name, "duplicate column name");
            }
        }
        for (String required : REQUIRED_HEADERS) {
            if (!columns.containsKey(required)) {
                throw invalid(header.line, header.fields.size() + 1, required, "missing required header");
            }
        }

        List<Player> players = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (int rowIndex = 1; rowIndex < records.size(); rowIndex++) {
            CsvRecord row = records.get(rowIndex);
            if (row.fields.size() != header.fields.size()) {
                int column = Math.min(row.fields.size(), header.fields.size()) + 1;
                String field = column <= header.fields.size() ? header.fields.get(column - 1) : "extra";
                throw invalid(row.line, column, field, "row has " + row.fields.size()
                        + " fields; expected " + header.fields.size());
            }

            int id = parseInteger(row, columns.get("id"), "id");
            if (id < 0) {
                throw invalid(row.line, columns.get("id") + 1, "id", "must not be negative");
            }
            String name = requiredValue(row, columns.get("name"), "name");
            String position = requiredValue(row, columns.get("position"), "position");
            int minutes = parseInteger(row, columns.get("minutes"), "minutes");
            if (minutes < 0) {
                throw invalid(row.line, columns.get("minutes") + 1, "minutes", "must not be negative");
            }
            if (!ids.add(id)) {
                throw invalid(row.line, columns.get("id") + 1, "id", "duplicate player ID " + id);
            }

            Map<String, Double> metrics = new HashMap<>();
            for (int column = 0; column < header.fields.size(); column++) {
                String field = header.fields.get(column);
                if (REQUIRED_HEADERS.contains(field)) {
                    continue;
                }
                String rawValue = row.fields.get(column);
                if (rawValue.isBlank()) {
                    continue;
                }
                double value;
                try {
                    value = Double.parseDouble(rawValue.trim());
                } catch (NumberFormatException exception) {
                    throw invalid(row.line, column + 1, field, "invalid numeric value");
                }
                if (!Double.isFinite(value)) {
                    throw invalid(row.line, column + 1, field, "must be finite");
                }
                metrics.put(field, value);
            }
            players.add(new Player(id, name, position, minutes, metrics));
        }
        return List.copyOf(players);
    }

    public static List<Player> loadCatalogue(Path path) throws IOException {
        List<CsvRecord> records = readRecords(path);
        if (records.isEmpty()) {
            throw invalid(1, 1, "header", "missing CSV header");
        }

        CsvRecord header = records.get(0);
        Map<String, Integer> columns = new HashMap<>();
        for (int index = 0; index < header.fields.size(); index++) {
            String name = header.fields.get(index);
            if (name.isBlank()) {
                throw invalid(header.line, index + 1, "header", "empty column name");
            }
            if (columns.putIfAbsent(name, index) != null) {
                throw invalid(header.line, index + 1, name, "duplicate column name");
            }
        }
        for (String required : CATALOGUE_REQUIRED_HEADERS) {
            if (!columns.containsKey(required)) {
                throw invalid(header.line, header.fields.size() + 1, required, "missing required header");
            }
        }

        List<Player> players = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (int rowIndex = 1; rowIndex < records.size(); rowIndex++) {
            CsvRecord row = records.get(rowIndex);
            if (row.fields.size() != header.fields.size()) {
                int column = Math.min(row.fields.size(), header.fields.size()) + 1;
                String field = column <= header.fields.size() ? header.fields.get(column - 1) : "extra";
                throw invalid(row.line, column, field, "row has " + row.fields.size()
                        + " fields; expected " + header.fields.size());
            }
            if (!"Man Utd".equals(row.fields.get(columns.get("team")))) {
                continue;
            }

            int id = parseInteger(row, columns.get("player_id"), "player_id");
            if (id < 0) {
                throw invalid(row.line, columns.get("player_id") + 1, "player_id", "must not be negative");
            }
            String firstName = row.fields.get(columns.get("first_name")).trim();
            String secondName = row.fields.get(columns.get("second_name")).trim();
            String name = firstName.isEmpty() ? secondName
                    : secondName.isEmpty() ? firstName : firstName + " " + secondName;
            if (name.isEmpty()) {
                throw invalid(row.line, columns.get("first_name") + 1, "first_name/second_name",
                        "both name values are blank");
            }
            String positionDetail = row.fields.get(columns.get("position_detail"));
            String normalizedPositionDetail = positionDetail.trim();
            String position = CATALOGUE_POSITIONS.getOrDefault(normalizedPositionDetail, "");
            boolean hasPositionTmColumn = columns.containsKey("position_tm");
            String positionTm = hasPositionTmColumn
                    ? row.fields.get(columns.get("position_tm")) : "";
            int minutes = parseInteger(row, columns.get("season_minutes"), "season_minutes");
            if (minutes < 0) {
                throw invalid(row.line, columns.get("season_minutes") + 1,
                        "season_minutes", "must not be negative");
            }
            if (!ids.add(id)) {
                throw invalid(row.line, columns.get("player_id") + 1,
                        "player_id", "duplicate player ID " + id);
            }

            Map<String, Double> metrics = new HashMap<>();
            for (Map.Entry<String, String> metric : CATALOGUE_METRICS.entrySet()) {
                Integer column = columns.get(metric.getKey());
                if (column == null || row.fields.get(column).isBlank()) {
                    continue;
                }
                double value;
                try {
                    value = Double.parseDouble(row.fields.get(column).trim());
                } catch (NumberFormatException exception) {
                    throw invalid(row.line, column + 1, metric.getKey(), "invalid numeric value");
                }
                if (!Double.isFinite(value)) {
                    throw invalid(row.line, column + 1, metric.getKey(), "must be finite");
                }
                if (value < 0.0) {
                    throw invalid(row.line, column + 1, metric.getKey(), "must not be negative");
                }
                metrics.put(metric.getValue(), value);
            }
            players.add(new Player(id, name, position, minutes, metrics, List.of(position),
                    Player.ScoringProfile.PL_CATALOGUE, positionDetail, positionTm,
                    hasPositionTmColumn, ""));
        }
        return List.copyOf(players);
    }

    static List<Player> applyCatalogueRoster(List<Player> catalogue, Path path) throws IOException {
        Map<Integer, Player> statsById = new HashMap<>();
        for (Player player : catalogue) {
            statsById.put(player.id(), player);
        }
        List<CsvRecord> records = readRecords(path);
        if (records.isEmpty()
                || !records.get(0).fields.equals(List.of("id", "catalogue_id", "name", "positions"))) {
            throw new IllegalArgumentException("Roster CSV must start with id,catalogue_id,name,positions");
        }
        List<Player> players = new ArrayList<>();
        Set<Integer> rosterIds = new HashSet<>();
        Set<Integer> catalogueIds = new HashSet<>();
        for (int index = 1; index < records.size(); index++) {
            CsvRecord row = records.get(index);
            if (row.fields.size() != 4) {
                throw invalid(row.line, 1, "roster", "expected four columns");
            }
            int id = parseInteger(row, 0, "id");
            if (id < 0 || !rosterIds.add(id)) {
                throw invalid(row.line, 1, "id", "must be nonnegative and unique");
            }
            Player stats = null;
            if (!row.fields.get(1).isBlank()) {
                int statsId = parseInteger(row, 1, "catalogue_id");
                stats = statsById.get(statsId);
                if (stats == null || !catalogueIds.add(statsId)) {
                    throw invalid(row.line, 2, "catalogue_id", "must identify an unused player in the snapshot");
                }
            }
            String name = requiredValue(row, 2, "name").trim();
            List<String> positions = List.of(requiredValue(row, 3, "positions").split("\\|", -1));
            if (!positions.stream().allMatch(CATALOGUE_POSITIONS::containsValue)) {
                throw invalid(row.line, 4, "positions", "expected supported tags separated by |");
            }
            players.add(Player.catalogueRosterEntry(id, name, positions, stats));
        }
        return List.copyOf(players);
    }

    static Optional<String> cataloguePositionTag(String rawLabel) {
        if (rawLabel == null || rawLabel.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(CATALOGUE_POSITIONS.get(rawLabel.trim()));
    }

    private static List<CsvRecord> readRecords(Path path) throws IOException {
        String text = Files.readString(path, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        return parse(text);
    }

    private static String requiredValue(CsvRecord row, int column, String field) {
        String value = row.fields.get(column);
        if (value.isBlank()) {
            throw invalid(row.line, column + 1, field, "required value is blank");
        }
        return value;
    }

    private static int parseInteger(CsvRecord row, int column, String field) {
        String value = row.fields.get(column);
        if (value.isBlank()) {
            throw invalid(row.line, column + 1, field, "required value is blank");
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw invalid(row.line, column + 1, field, "invalid integer value");
        }
    }

    private static List<CsvRecord> parse(String text) {
        List<CsvRecord> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        CsvState state = CsvState.FIELD_START;
        int line = 1;
        int recordLine = 1;
        boolean recordStarted = false;

        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (state == CsvState.QUOTED) {
                if (current == '"') {
                    state = CsvState.AFTER_QUOTE;
                } else if (current == '\r' || current == '\n') {
                    if (current == '\r' && index + 1 < text.length() && text.charAt(index + 1) == '\n') {
                        index++;
                    }
                    field.append('\n');
                    line++;
                } else {
                    field.append(current);
                }
                continue;
            }

            if (current == '\r' || current == '\n') {
                if (current == '\r' && index + 1 < text.length() && text.charAt(index + 1) == '\n') {
                    index++;
                }
                fields.add(field.toString());
                records.add(new CsvRecord(recordLine, List.copyOf(fields)));
                fields.clear();
                field.setLength(0);
                state = CsvState.FIELD_START;
                recordStarted = false;
                line++;
                recordLine = line;
                continue;
            }

            recordStarted = true;
            switch (state) {
                case FIELD_START -> {
                    if (current == ',') {
                        fields.add("");
                    } else if (current == '"') {
                        state = CsvState.QUOTED;
                    } else {
                        field.append(current);
                        state = CsvState.UNQUOTED;
                    }
                }
                case UNQUOTED -> {
                    if (current == ',') {
                        fields.add(field.toString());
                        field.setLength(0);
                        state = CsvState.FIELD_START;
                    } else if (current == '"') {
                        throw invalid(line, fields.size() + 1, "field", "quote inside unquoted value");
                    } else {
                        field.append(current);
                    }
                }
                case AFTER_QUOTE -> {
                    if (current == '"') {
                        field.append('"');
                        state = CsvState.QUOTED;
                    } else if (current == ',') {
                        fields.add(field.toString());
                        field.setLength(0);
                        state = CsvState.FIELD_START;
                    } else {
                        throw invalid(line, fields.size() + 1, "field", "unexpected character after closing quote");
                    }
                }
                case QUOTED -> throw new AssertionError("Quoted fields are handled before the state switch");
            }
        }

        if (state == CsvState.QUOTED) {
            throw invalid(recordLine, fields.size() + 1, "field", "unclosed quoted value");
        }
        if (recordStarted || !fields.isEmpty() || state != CsvState.FIELD_START) {
            fields.add(field.toString());
            records.add(new CsvRecord(recordLine, List.copyOf(fields)));
        }
        return records;
    }

    private static IllegalArgumentException invalid(int row, int column, String field, String detail) {
        return new IllegalArgumentException("row " + row + ", field " + field
                + " (column " + column + "): " + detail);
    }

    private enum CsvState {
        FIELD_START,
        UNQUOTED,
        QUOTED,
        AFTER_QUOTE
    }

    private static final class CsvRecord {
        private final int line;
        private final List<String> fields;

        private CsvRecord(int line, List<String> fields) {
            this.line = line;
            this.fields = fields;
        }
    }
}
