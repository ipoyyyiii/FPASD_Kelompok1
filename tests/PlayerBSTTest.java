import java.util.List;
import java.util.Map;

/**
 * Task 4 contract: order keys by (minutes, playerId), reject an exact duplicate
 * without replacement, and use an inclusive caller-supplied range minimum.
 * The PPT's 270-minute cutoff remains proposed and is not hard-coded here.
 */
public class PlayerBSTTest {
    public static void main(String[] args) {
        PlayerBST emptyTree = new PlayerBST();
        assert emptyTree.find(270, 1).isEmpty();
        assert emptyTree.atLeastMinutes(270).isEmpty();

        Player singleton = player(10, 500, "Singleton");
        PlayerBST singletonTree = new PlayerBST();
        assert singletonTree.insert(singleton);
        assert singletonTree.find(500, 10).orElseThrow() == singleton;
        assert singletonTree.find(499, 10).isEmpty();
        assert singletonTree.atLeastMinutes(500).equals(List.of(singleton));
        assert singletonTree.atLeastMinutes(501).isEmpty();

        Player at269 = player(3, 269, "At 269");
        Player at270First = player(1, 270, "At 270 first");
        Player at270Second = player(2, 270, "At 270 second");
        Player at271 = player(4, 271, "At 271");

        PlayerBST tree = new PlayerBST();
        assert tree.insert(at271);
        assert tree.insert(at270Second);
        assert tree.insert(at269);
        assert tree.insert(at270First);

        assert tree.find(270, 1).orElseThrow() == at270First;
        assert tree.find(270, 2).orElseThrow() == at270Second;
        assert tree.find(272, 4).isEmpty();

        Player duplicate = player(1, 270, "Must not replace original");
        assert !tree.insert(duplicate);
        assert tree.find(270, 1).orElseThrow() == at270First;

        assert tree.atLeastMinutes(270).equals(List.of(at270First, at270Second, at271));
        assert tree.atLeastMinutes(271).equals(List.of(at271));
        assert tree.atLeastMinutes(272).isEmpty();
        assert tree.atLeastMinutes(Integer.MIN_VALUE)
                .equals(List.of(at269, at270First, at270Second, at271));

        System.out.println("PlayerBSTTest PASS");
    }

    private static Player player(int id, int minutes, String name) {
        return new Player(id, name, "TEST", minutes, Map.of());
    }
}
