import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Formation {
    private static final Map<String, Set<String>> ALLOWED_POSITIONS = Map.ofEntries(
            Map.entry("GK", Set.of("GK")),
            Map.entry("LB", Set.of("LB", "LWB")),
            Map.entry("RB", Set.of("RB", "RWB")),
            Map.entry("LCB", Set.of("CB", "LCB")),
            Map.entry("RCB", Set.of("CB", "RCB")),
            Map.entry("DM", Set.of("DM", "CDM")),
            Map.entry("DM1", Set.of("DM", "CDM")),
            Map.entry("DM2", Set.of("DM", "CDM")),
            Map.entry("LCM", Set.of("CM", "LCM", "RCM")),
            Map.entry("RCM", Set.of("CM", "LCM", "RCM")),
            Map.entry("LW", Set.of("LW", "LM")),
            Map.entry("RW", Set.of("RW", "RM")),
            Map.entry("CAM", Set.of("CAM", "AM")),
            Map.entry("ST", Set.of("ST", "CF")));

    private static final Formation FOUR_THREE_THREE = new Formation(
            List.of("GK", "LB", "LCB", "RCB", "RB", "DM", "LCM", "RCM", "LW", "ST", "RW"),
            Set.of(pair("GK", "LCB"), pair("GK", "RCB"), pair("LB", "LCB"),
                    pair("LCB", "RCB"), pair("RCB", "RB"), pair("LB", "LW"),
                    pair("RB", "RW"), pair("LCB", "DM"), pair("RCB", "DM"),
                    pair("DM", "LCM"), pair("DM", "RCM"), pair("LCM", "LW"),
                    pair("LCM", "ST"), pair("RCM", "ST"), pair("RCM", "RW"),
                    pair("LW", "ST"), pair("ST", "RW")),
            List.of(List.of("LW", "ST", "RW"), List.of("LCM", "RCM"), List.of("DM"),
                    List.of("LB", "LCB", "RCB", "RB"), List.of("GK")));
    private static final Formation FOUR_TWO_THREE_ONE = new Formation(
            List.of("GK", "LB", "LCB", "RCB", "RB", "DM1", "DM2", "LW", "CAM", "RW", "ST"),
            Set.of(pair("GK", "LCB"), pair("GK", "RCB"), pair("LB", "LCB"),
                    pair("LCB", "RCB"), pair("RCB", "RB"), pair("LB", "LW"),
                    pair("RB", "RW"), pair("LCB", "DM1"), pair("LCB", "DM2"),
                    pair("RCB", "DM1"), pair("RCB", "DM2"), pair("DM1", "DM2"),
                    pair("DM1", "CAM"), pair("DM2", "CAM"), pair("LW", "CAM"),
                    pair("CAM", "RW"), pair("CAM", "ST"), pair("LW", "ST"),
                    pair("RW", "ST")),
            List.of(List.of("ST"), List.of("LW", "CAM", "RW"), List.of("DM1", "DM2"),
                    List.of("LB", "LCB", "RCB", "RB"), List.of("GK")));

    private final List<String> slots;
    private final Set<String> adjacentPairs;
    private final List<List<String>> pitchRows;

    private Formation(List<String> slots, Set<String> adjacentPairs, List<List<String>> pitchRows) {
        this.slots = List.copyOf(slots);
        this.adjacentPairs = Set.copyOf(adjacentPairs);
        this.pitchRows = pitchRows.stream().map(List::copyOf).toList();
    }

    public static Formation of(String name) {
        if ("4-3-3".equals(name)) {
            return FOUR_THREE_THREE;
        }
        if ("4-2-3-1".equals(name)) {
            return FOUR_TWO_THREE_ONE;
        }
        throw new IllegalArgumentException("Unknown formation: " + name);
    }

    public List<String> slots() {
        return slots;
    }

    /** Slots grouped by pitch line, attack first, each line ordered left to right. */
    public List<List<String>> pitchRows() {
        return pitchRows;
    }

    /** Position tags that may fill the slot, sorted for display. */
    public List<String> allowedPositions(String slot) {
        if (slot == null || !slots.contains(slot)) {
            throw new IllegalArgumentException("Unknown slot: " + slot);
        }
        return ALLOWED_POSITIONS.get(slot).stream().sorted().toList();
    }

    public boolean eligible(Player player, String slot) {
        if (slot == null || !slots.contains(slot)) {
            throw new IllegalArgumentException("Unknown slot: " + slot);
        }
        Set<String> allowedPositions = ALLOWED_POSITIONS.get(slot);
        for (String position : player.positions()) {
            if (allowedPositions.contains(position.trim().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public boolean adjacent(String slot1, String slot2) {
        if (slot1 == null || !slots.contains(slot1)) {
            throw new IllegalArgumentException("Unknown slot: " + slot1);
        }
        if (slot2 == null || !slots.contains(slot2)) {
            throw new IllegalArgumentException("Unknown slot: " + slot2);
        }
        return adjacentPairs.contains(pair(slot1, slot2));
    }

    private static String pair(String first, String second) {
        return first.compareTo(second) < 0 ? first + "-" + second : second + "-" + first;
    }
}
