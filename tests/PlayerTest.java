import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

public class PlayerTest {
    public static void main(String[] args) {
        Map<String, Double> testMetrics = new HashMap<>();
        testMetrics.put("testMetric", 0.0);
        Player player = new Player(1, "Test Player", "ST", 270, testMetrics);
        testMetrics.put("testMetric", 5.0);

        assert player.id() == 1;
        assert player.name().equals("Test Player");
        assert player.position().equals("ST");
        assert player.minutes() == 270;
        assert player.metric("testMetric").equals(OptionalDouble.of(0.0));
        assert player.metric("missingMetric").isEmpty();
        assert player.positions().equals(List.of("ST"));

        List<String> suppliedPositions = new ArrayList<>(List.of("DM", "DM"));
        Player multiPositionPlayer = new Player(
                2, "Versatile Player", "CM", 900, Map.of(), suppliedPositions);
        suppliedPositions.add("GK");
        assert multiPositionPlayer.position().equals("CM");
        assert multiPositionPlayer.positions().containsAll(List.of("CM", "DM"));
        assert multiPositionPlayer.positions().size() == 2;
        assert !multiPositionPlayer.positions().contains("GK");

        boolean rejectedMutation = false;
        try {
            multiPositionPlayer.positions().add("GK");
        } catch (UnsupportedOperationException expected) {
            rejectedMutation = true;
        }
        assert rejectedMutation;

        List<String> positionsWithNull = new ArrayList<>();
        positionsWithNull.add("DM");
        positionsWithNull.add(null);
        boolean rejectedNullPosition = false;
        try {
            new Player(3, "Invalid Player", "CM", 900, Map.of(), positionsWithNull);
        } catch (NullPointerException expected) {
            rejectedNullPosition = true;
        }
        assert rejectedNullPosition;

        System.out.println("PlayerTest PASS");
    }
}
