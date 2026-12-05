import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class StartingXI {
    private final List<String> slots;
    private final Player[] players;

    public StartingXI(Formation formation) {
        this.slots = Objects.requireNonNull(formation, "formation").slots();
        this.players = new Player[slots.size()];
    }

    public boolean assign(String slot, Player player) {
        if (slot == null) {
            return false;
        }
        int slotIndex = slots.indexOf(slot);
        if (slotIndex < 0 || players[slotIndex] != null) {
            return false;
        }

        Objects.requireNonNull(player, "player");
        for (Player selected : players) {
            if (selected != null && selected.id() == player.id()) {
                return false;
            }
        }

        players[slotIndex] = player;
        return true;
    }

    public Optional<Player> get(String slot) {
        if (slot == null) {
            return Optional.empty();
        }
        int slotIndex = slots.indexOf(slot);
        return slotIndex < 0 ? Optional.empty() : Optional.ofNullable(players[slotIndex]);
    }

    public List<Player> selected() {
        List<Player> selected = new ArrayList<>();
        for (Player player : players) {
            if (player != null) {
                selected.add(player);
            }
        }
        return List.copyOf(selected);
    }

    public boolean isComplete() {
        for (Player player : players) {
            if (player == null) {
                return false;
            }
        }
        return true;
    }
}
