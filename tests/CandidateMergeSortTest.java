import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CandidateMergeSortTest {
    public static void main(String[] args) {
        emptyAndSingleInputsAreReturnedWithoutMutation();
        reverseOrderedScoresSortDescending();
        tiesUseMinutesThenNameThenPlayerIdAndRetainIdenticalNames();
        signedZeroScoresTieBeforeMinutesNameAndId();
        comparatorEqualCandidatesRetainInputOrder();
        compatibilityDoesNotAffectRanking();
        roleScoreMustBeFiniteAndWithinZeroToOneHundred();
        System.out.println("CandidateMergeSortTest PASS");
    }

    private static void emptyAndSingleInputsAreReturnedWithoutMutation() {
        List<Candidate> empty = new ArrayList<>();
        List<Candidate> sortedEmpty = CandidateMergeSort.sort(empty);
        assert sortedEmpty.isEmpty();
        assert sortedEmpty != empty;

        Candidate only = candidate(1, "Solo", 900, 55.0);
        List<Candidate> single = new ArrayList<>(List.of(only));
        List<Candidate> original = new ArrayList<>(single);
        List<Candidate> sortedSingle = CandidateMergeSort.sort(single);
        assert sortedSingle != single;
        assert sortedSingle.equals(original);
        assert single.equals(original);
    }

    private static void reverseOrderedScoresSortDescending() {
        List<Candidate> candidates = new ArrayList<>(List.of(
                candidate(1, "Low", 900, 0.0),
                candidate(2, "Middle", 900, 50.0),
                candidate(3, "High", 900, 100.0)));
        List<Candidate> original = new ArrayList<>(candidates);

        List<Candidate> sorted = CandidateMergeSort.sort(candidates);

        assert ids(sorted).equals(List.of(3, 2, 1));
        assert candidates.equals(original);
    }

    private static void tiesUseMinutesThenNameThenPlayerIdAndRetainIdenticalNames() {
        List<Candidate> candidates = new ArrayList<>(List.of(
                candidate(20, "Zulu", 1200, 87.0),
                candidate(21, "Beta", 1500, 87.0),
                candidate(22, "Alpha", 1500, 87.0),
                candidate(7, "Alpha", 1500, 87.0),
                candidate(3, "Aardvark", 1400, 87.0)));
        List<Candidate> original = new ArrayList<>(candidates);

        List<Candidate> sorted = CandidateMergeSort.sort(candidates);

        assert ids(sorted).equals(List.of(7, 22, 21, 3, 20));
        assert candidates.equals(original);
        assert sorted.size() == candidates.size();
    }

    private static void signedZeroScoresTieBeforeMinutesNameAndId() {
        List<Candidate> candidates = new ArrayList<>(List.of(
                candidate(9, "Zulu", 1000, 0.0),
                candidate(4, "Alpha", 1200, -0.0),
                candidate(6, "Alpha", 1200, 0.0),
                candidate(5, "Beta", 1200, -0.0),
                candidate(2, "Aardvark", 1100, 0.0)));

        List<Candidate> sorted = CandidateMergeSort.sort(candidates);

        assert ids(sorted).equals(List.of(4, 6, 5, 2, 9));
    }

    private static void comparatorEqualCandidatesRetainInputOrder() {
        Candidate first = candidate(12, "Same", 900, 42.0);
        Candidate second = candidate(12, "Same", 900, 42.0);
        List<Candidate> sorted = CandidateMergeSort.sort(List.of(first, second));

        assert sorted.get(0) == first;
        assert sorted.get(1) == second;
    }

    private static void compatibilityDoesNotAffectRanking() {
        Candidate higherIdWithHighDummyCompatibility = new Candidate(
                new Player(31, "Same", "TEST", 500, Map.of("pairCompatibility", 100.0)), 80.0);
        Candidate lowerIdWithLowDummyCompatibility = new Candidate(
                new Player(30, "Same", "TEST", 500, Map.of("pairCompatibility", 0.0)), 80.0);

        List<Candidate> sorted = CandidateMergeSort.sort(List.of(
                higherIdWithHighDummyCompatibility, lowerIdWithLowDummyCompatibility));

        assert ids(sorted).equals(List.of(30, 31));
    }

    private static void roleScoreMustBeFiniteAndWithinZeroToOneHundred() {
        assert new Candidate(player(1, "Zero", 0), 0.0).roleScore() == 0.0;
        assert new Candidate(player(2, "Hundred", 0), 100.0).roleScore() == 100.0;
        assertInvalidScore(-0.01);
        assertInvalidScore(100.01);
        assertInvalidScore(Double.NaN);
        assertInvalidScore(Double.POSITIVE_INFINITY);
        assertInvalidScore(Double.NEGATIVE_INFINITY);
    }

    private static void assertInvalidScore(double score) {
        boolean rejected = false;
        try {
            new Candidate(player(99, "Invalid", 0), score);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assert rejected : "Expected invalid score to be rejected: " + score;
    }

    private static Candidate candidate(int id, String name, int minutes, double score) {
        return new Candidate(player(id, name, minutes), score);
    }

    private static Player player(int id, String name, int minutes) {
        return new Player(id, name, "TEST", minutes, Map.of());
    }

    private static List<Integer> ids(List<Candidate> candidates) {
        List<Integer> result = new ArrayList<>();
        for (Candidate candidate : candidates) {
            result.add(candidate.player().id());
        }
        return result;
    }
}
