import java.util.Objects;

public final class Candidate {
    private final Player player;
    private final double roleScore;

    public Candidate(Player player, double roleScore) {
        this.player = Objects.requireNonNull(player, "player");
        if (!Double.isFinite(roleScore) || roleScore < 0.0 || roleScore > 100.0) {
            throw new IllegalArgumentException("roleScore must be finite and between 0 and 100");
        }
        this.roleScore = roleScore;
    }

    public Player player() {
        return player;
    }

    public double roleScore() {
        return roleScore;
    }
}
