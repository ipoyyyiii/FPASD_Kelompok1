import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

public final class Player {
    public enum ScoringProfile {
        CANONICAL,
        PL_CATALOGUE
    }

    private final int id;
    private final String name;
    private final String position;
    private final String positionDetail;
    private final String positionTm;
    private final boolean positionTmColumnPresent;
    private final String confirmedPositionTmTag;
    private final List<String> positions;
    private final Integer minutes;
    private final Map<String, Double> metrics;
    private final ScoringProfile scoringProfile;

    public Player(int id, String name, String position, int minutes, Map<String, Double> metrics) {
        this(id, name, position, minutes, metrics, List.of(position), ScoringProfile.CANONICAL,
                position, "", false, "");
    }

    public Player(
            int id, String name, String position, int minutes,
            Map<String, Double> metrics, List<String> positions) {
        this(id, name, position, minutes, metrics, positions, ScoringProfile.CANONICAL,
                position, "", false, "");
    }

    public Player(
            int id, String name, String position, int minutes,
            Map<String, Double> metrics, List<String> positions, ScoringProfile scoringProfile) {
        this(id, name, position, minutes, metrics, positions, scoringProfile,
                position, "", false, "");
    }

    Player(
            int id, String name, String position, Integer minutes,
            Map<String, Double> metrics, List<String> positions, ScoringProfile scoringProfile,
            String positionDetail, String positionTm, boolean positionTmColumnPresent,
            String confirmedPositionTmTag) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        this.position = Objects.requireNonNull(position, "position");
        this.positionDetail = Objects.requireNonNull(positionDetail, "positionDetail");
        this.positionTm = Objects.requireNonNull(positionTm, "positionTm");
        this.positionTmColumnPresent = positionTmColumnPresent;
        this.confirmedPositionTmTag = Objects.requireNonNull(
                confirmedPositionTmTag, "confirmedPositionTmTag");
        LinkedHashSet<String> explicitPositions = new LinkedHashSet<>();
        explicitPositions.add(this.position);
        for (String positionTag : Objects.requireNonNull(positions, "positions")) {
            explicitPositions.add(Objects.requireNonNull(positionTag, "position tag"));
        }
        this.positions = List.copyOf(explicitPositions);
        this.minutes = minutes;
        this.metrics = Map.copyOf(Objects.requireNonNull(metrics, "metrics"));
        this.scoringProfile = Objects.requireNonNull(scoringProfile, "scoringProfile");
    }

    static Player catalogueRosterEntry(int id, String name, List<String> positions, Player stats) {
        return new Player(id, name, positions.get(0), stats == null ? null : stats.minutes,
                stats == null ? Map.of() : stats.metrics, positions, ScoringProfile.PL_CATALOGUE,
                "", "", false, "");
    }

    public int id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String position() {
        return position;
    }

    public String positionDetail() {
        return positionDetail;
    }

    public Optional<String> positionTm() {
        return positionTm.isBlank() ? Optional.empty() : Optional.of(positionTm);
    }

    public boolean positionTmColumnPresent() {
        return positionTmColumnPresent;
    }

    public Optional<String> confirmedPositionTmTag() {
        return confirmedPositionTmTag.isEmpty()
                ? Optional.empty() : Optional.of(confirmedPositionTmTag);
    }

    public List<String> positions() {
        return positions;
    }

    public Player withConfirmedPositionTmTag(String positionTag) {
        Objects.requireNonNull(positionTag, "positionTag");
        String mappedTag = positionTmColumnPresent
                ? PlayerCsv.cataloguePositionTag(positionTm).orElse("")
                : "";
        if (mappedTag.isEmpty() || !mappedTag.equals(positionTag)) {
            throw new IllegalArgumentException("Tag must match this player's supported position_tm label.");
        }
        for (String existing : positions) {
            if (existing.trim().equalsIgnoreCase(positionTag.trim())) {
                return this;
            }
        }
        LinkedHashSet<String> updatedPositions = new LinkedHashSet<>(positions);
        updatedPositions.add(positionTag);
        return new Player(id, name, position, minutes, metrics, List.copyOf(updatedPositions),
                scoringProfile, positionDetail, positionTm, positionTmColumnPresent, positionTag);
    }

    public int minutes() {
        if (!hasMinutes()) {
            throw new IllegalStateException("Season minutes unavailable for player #" + id);
        }
        return minutes;
    }

    public boolean hasMinutes() {
        return minutes != null;
    }

    public OptionalDouble metric(String name) {
        Double value = metrics.get(name);
        return value == null ? OptionalDouble.empty() : OptionalDouble.of(value);
    }

    public ScoringProfile scoringProfile() {
        return scoringProfile;
    }
}
