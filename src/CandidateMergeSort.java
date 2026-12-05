import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class CandidateMergeSort {
    private CandidateMergeSort() {
    }

    public static List<Candidate> sort(List<Candidate> candidates) {
        List<Candidate> sorted = new ArrayList<>(Objects.requireNonNull(candidates, "candidates"));
        for (Candidate candidate : sorted) {
            Objects.requireNonNull(candidate, "candidate");
        }
        if (sorted.size() < 2) {
            return sorted;
        }

        Candidate[] buffer = new Candidate[sorted.size()];
        mergeSort(sorted, buffer, 0, sorted.size() - 1);
        return sorted;
    }

    private static void mergeSort(List<Candidate> candidates, Candidate[] buffer, int start, int end) {
        if (start >= end) {
            return;
        }
        int middle = start + (end - start) / 2;
        mergeSort(candidates, buffer, start, middle);
        mergeSort(candidates, buffer, middle + 1, end);
        merge(candidates, buffer, start, middle, end);
    }

    private static void merge(List<Candidate> candidates, Candidate[] buffer, int start, int middle, int end) {
        int left = start;
        int right = middle + 1;
        int next = start;

        while (left <= middle && right <= end) {
            if (compare(candidates.get(left), candidates.get(right)) <= 0) {
                buffer[next++] = candidates.get(left++);
            } else {
                buffer[next++] = candidates.get(right++);
            }
        }
        while (left <= middle) {
            buffer[next++] = candidates.get(left++);
        }
        while (right <= end) {
            buffer[next++] = candidates.get(right++);
        }
        for (int i = start; i <= end; i++) {
            candidates.set(i, buffer[i]);
        }
    }

    private static int compare(Candidate left, Candidate right) {
        int scoreComparison = left.roleScore() == right.roleScore()
                ? 0
                : Double.compare(right.roleScore(), left.roleScore());
        if (scoreComparison != 0) {
            return scoreComparison;
        }

        Player leftPlayer = left.player();
        Player rightPlayer = right.player();
        int minutesComparison = Integer.compare(rightPlayer.minutes(), leftPlayer.minutes());
        if (minutesComparison != 0) {
            return minutesComparison;
        }
        int nameComparison = leftPlayer.name().compareTo(rightPlayer.name());
        if (nameComparison != 0) {
            return nameComparison;
        }
        return Integer.compare(leftPlayer.id(), rightPlayer.id());
    }
}
