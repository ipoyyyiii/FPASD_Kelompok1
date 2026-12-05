import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FormationTest {
    public static void main(String[] args) {
        List<String> fourThreeThree = List.of("GK", "LB", "LCB", "RCB", "RB",
                "DM", "LCM", "RCM", "LW", "ST", "RW");
        List<String> fourTwoThreeOne = List.of("GK", "LB", "LCB", "RCB", "RB",
                "DM1", "DM2", "LW", "CAM", "RW", "ST");

        assertFormation("4-3-3", fourThreeThree);
        assertFormation("4-2-3-1", fourTwoThreeOne);
        assertPositionEligibility();
        assertMultiplePositionEligibility();
        assertAdjacency();

        boolean rejectedUnknownFormation = false;
        try {
            Formation.of("4-4-2");
        } catch (IllegalArgumentException expected) {
            rejectedUnknownFormation = true;
        }
        assert rejectedUnknownFormation;

        System.out.println("FormationTest PASS");
    }

    private static void assertAdjacency() {
        Map<String, Set<String>> expectedPairs = Map.of(
                "4-3-3", Set.of(
                        pair("GK", "LCB"), pair("GK", "RCB"), pair("LB", "LCB"),
                        pair("LCB", "RCB"), pair("RCB", "RB"), pair("LB", "LW"),
                        pair("RB", "RW"), pair("LCB", "DM"), pair("RCB", "DM"),
                        pair("DM", "LCM"), pair("DM", "RCM"), pair("LCM", "LW"),
                        pair("LCM", "ST"), pair("RCM", "ST"), pair("RCM", "RW"),
                        pair("LW", "ST"), pair("ST", "RW")),
                "4-2-3-1", Set.of(
                        pair("GK", "LCB"), pair("GK", "RCB"), pair("LB", "LCB"),
                        pair("LCB", "RCB"), pair("RCB", "RB"), pair("LB", "LW"),
                        pair("RB", "RW"), pair("LCB", "DM1"), pair("LCB", "DM2"),
                        pair("RCB", "DM1"), pair("RCB", "DM2"), pair("DM1", "DM2"),
                        pair("DM1", "CAM"), pair("DM2", "CAM"), pair("LW", "CAM"),
                        pair("CAM", "RW"), pair("CAM", "ST"), pair("LW", "ST"),
                        pair("RW", "ST")));

        for (String formationName : expectedPairs.keySet()) {
            Formation formation = Formation.of(formationName);
            List<String> slots = formation.slots();
            for (int first = 0; first < slots.size(); first++) {
                assert !formation.adjacent(slots.get(first), slots.get(first));
                for (int second = first + 1; second < slots.size(); second++) {
                    String slot1 = slots.get(first);
                    String slot2 = slots.get(second);
                    boolean expected = expectedPairs.get(formationName).contains(pair(slot1, slot2));
                    assert formation.adjacent(slot1, slot2) == expected : formationName + " " + slot1 + "-" + slot2;
                    assert formation.adjacent(slot2, slot1) == expected : formationName + " " + slot2 + "-" + slot1;
                }
            }
            expectInvalidAdjacency(formation, "GK", "NOT_A_SLOT");
            expectInvalidAdjacency(formation, null, "GK");
            expectInvalidAdjacency(formation, "GK", null);
        }
    }

    private static String pair(String first, String second) {
        return first.compareTo(second) < 0 ? first + "-" + second : second + "-" + first;
    }

    private static void expectInvalidAdjacency(Formation formation, String first, String second) {
        boolean rejected = false;
        try {
            formation.adjacent(first, second);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assert rejected : "Expected invalid adjacency slots to be rejected: " + first + ", " + second;
    }

    private static void assertFormation(String name, List<String> expectedSlots) {
        List<String> slots = Formation.of(name).slots();
        assert slots.equals(expectedSlots);
        assert slots.size() == 11;
        assert new HashSet<>(slots).size() == 11;

        boolean rejectedMutation = false;
        try {
            slots.add("EXTRA");
        } catch (UnsupportedOperationException expected) {
            rejectedMutation = true;
        }
        assert rejectedMutation;
    }

    private static void assertPositionEligibility() {
        Map<String, List<String>> allowedPositions = Map.ofEntries(
                Map.entry("GK", List.of("GK")),
                Map.entry("LB", List.of("LB", "LWB")),
                Map.entry("RB", List.of("RB", "RWB")),
                Map.entry("LCB", List.of("CB", "LCB")),
                Map.entry("RCB", List.of("CB", "RCB")),
                Map.entry("DM", List.of("DM", "CDM")),
                Map.entry("DM1", List.of("DM", "CDM")),
                Map.entry("DM2", List.of("DM", "CDM")),
                Map.entry("LCM", List.of("CM", "LCM", "RCM")),
                Map.entry("RCM", List.of("CM", "LCM", "RCM")),
                Map.entry("LW", List.of("LW", "LM")),
                Map.entry("RW", List.of("RW", "RM")),
                Map.entry("CAM", List.of("CAM", "AM")),
                Map.entry("ST", List.of("ST", "CF")));

        for (String formationName : List.of("4-3-3", "4-2-3-1")) {
            Formation formation = Formation.of(formationName);
            for (String slot : formation.slots()) {
                for (String position : allowedPositions.get(slot)) {
                    assert formation.eligible(player(position), slot)
                            : formationName + " should accept " + position + " at " + slot;
                    assert formation.eligible(player(position.toLowerCase()), slot)
                            : formationName + " should ignore position-tag case";
                }
                assert !formation.eligible(player("OTHER"), slot);
            }
            assert !formation.eligible(player("CF"), "LW");
            expectInvalidSlot(formation, "NOT_A_SLOT");
            expectInvalidSlot(formation, null);
        }
        assert !Formation.of("4-2-3-1").eligible(player("CM"), "CAM");
    }

    private static Player player(String position) {
        return new Player(1, "Synthetic", position, 900, Map.of());
    }

    private static void assertMultiplePositionEligibility() {
        Formation formation = Formation.of("4-3-3");
        Player centralAndDefensiveMidfielder =
                player(1, "Same Name", "CM", List.of("CM", "DM", "DM"));
        Player centralMidfielderWithSameName =
                player(2, "Same Name", "CM", List.of("CM"));
        Player leftBackAndWinger = player(3, "Synthetic LB/LW", "LB", List.of("LB", "LW"));
        Player defensiveMidfielderOnly = player(4, "Synthetic DM", "DM", List.of("DM"));
        Player unknown = player(5, "Synthetic Unknown", "OTHER", List.of("OTHER", "UNMAPPED"));

        assert formation.eligible(centralAndDefensiveMidfielder, "LCM");
        assert formation.eligible(centralAndDefensiveMidfielder, "DM");
        assert !formation.eligible(centralAndDefensiveMidfielder, "LW");
        assert !formation.eligible(centralMidfielderWithSameName, "DM");
        assert formation.eligible(leftBackAndWinger, "LB");
        assert formation.eligible(leftBackAndWinger, "LW");
        assert !formation.eligible(leftBackAndWinger, "RB");
        assert !formation.eligible(defensiveMidfielderOnly, "LCM");
        for (String slot : formation.slots()) {
            assert !formation.eligible(unknown, slot) : "Unknown tags must not qualify for " + slot;
        }
    }

    private static Player player(int id, String name, String position, List<String> positions) {
        return new Player(id, name, position, 900, Map.of(), positions);
    }

    private static void expectInvalidSlot(Formation formation, String slot) {
        boolean rejected = false;
        try {
            formation.eligible(player("ST"), slot);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assert rejected : "Expected invalid slot to be rejected: " + slot;
    }
}
