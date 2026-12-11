import java.util.List;
import java.util.Map;

public class StartingXITest {
    public static void main(String[] args) {
        treatsNullAsInvalidSlotWithoutThrowing();
        emptyXIAndSelectedResultsAreSnapshots();
        rejectsOccupiedInvalidAndDuplicateAssignmentsWithoutMutation();
        completesAtElevenDistinctPlayers();
        removeFreesTheSlotAndThePlayer();
        System.out.println("StartingXITest PASS");
    }

    private static void removeFreesTheSlotAndThePlayer() {
        StartingXI xi = new StartingXI(Formation.of("4-3-3"));
        Player first = player(1);
        assert xi.assign("GK", first);

        assert xi.remove("GK").orElseThrow() == first;
        assert xi.get("GK").isEmpty();
        assert xi.remove("GK").isEmpty();
        assert xi.remove(null).isEmpty();
        assert xi.remove("CAM").isEmpty() : "CAM is not a 4-3-3 slot";
        assert xi.assign("LB", first) : "A removed player can be selected again";
    }

    private static void treatsNullAsInvalidSlotWithoutThrowing() {
        StartingXI xi = new StartingXI(Formation.of("4-3-3"));

        assert !xi.assign(null, player(1));
        assert xi.get(null).isEmpty();
        assert xi.selected().isEmpty();
        assert !xi.isComplete();
    }

    private static void emptyXIAndSelectedResultsAreSnapshots() {
        StartingXI xi = new StartingXI(Formation.of("4-3-3"));
        List<Player> emptySnapshot = xi.selected();
        assert emptySnapshot.isEmpty();
        assert !xi.isComplete();

        Player first = player(1);
        assert xi.assign("GK", first);
        List<Player> selectedSnapshot = xi.selected();
        assert selectedSnapshot.equals(List.of(first));

        assert xi.assign("LB", player(2));
        assert selectedSnapshot.equals(List.of(first));
        assert emptySnapshot.isEmpty();
    }

    private static void rejectsOccupiedInvalidAndDuplicateAssignmentsWithoutMutation() {
        StartingXI xi = new StartingXI(Formation.of("4-3-3"));
        Player first = player(1);

        assert xi.assign("GK", first);
        assert xi.get("GK").orElseThrow() == first;
        assert !xi.assign("LB", player(1));
        assert !xi.assign("GK", player(2));
        assert !xi.assign("NOT_A_SLOT", player(3));
        assert xi.get("GK").orElseThrow() == first;
        assert xi.get("LB").isEmpty();
        assert xi.get("NOT_A_SLOT").isEmpty();
        assert xi.selected().equals(List.of(first));

        boolean rejectedMutation = false;
        try {
            xi.selected().clear();
        } catch (UnsupportedOperationException expected) {
            rejectedMutation = true;
        }
        assert rejectedMutation;
        assert xi.get("GK").orElseThrow() == first;
    }

    private static void completesAtElevenDistinctPlayers() {
        StartingXI xi = new StartingXI(Formation.of("4-2-3-1"));
        List<String> slots = Formation.of("4-2-3-1").slots();
        for (int i = 0; i < 10; i++) {
            assert xi.assign(slots.get(i), player(i));
        }

        assert !xi.isComplete();
        assert xi.selected().size() == 10;
        assert xi.assign(slots.get(10), player(10));
        assert xi.isComplete();
        assert xi.selected().size() == 11;
    }

    private static Player player(int id) {
        return new Player(id, "Player " + id, "TEST", 0, Map.of());
    }
}
