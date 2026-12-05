import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Manual binary search tree ordered by the lexicographic key (minutes, playerId).
 * Equal keys are rejected without replacing the existing player.
 * Operations are O(n) in the worst case when insertion order skews the tree.
 */
public final class PlayerBST {
    private Node root;

    public boolean insert(Player player) {
        Objects.requireNonNull(player, "player");
        if (!player.hasMinutes()) {
            throw new IllegalArgumentException("BST requires recorded minutes for player #" + player.id());
        }
        if (root == null) {
            root = new Node(player);
            return true;
        }

        Node current = root;
        while (true) {
            int comparison = compare(player, current.player);
            if (comparison == 0) {
                return false;
            }
            if (comparison < 0) {
                if (current.left == null) {
                    current.left = new Node(player);
                    return true;
                }
                current = current.left;
            } else {
                if (current.right == null) {
                    current.right = new Node(player);
                    return true;
                }
                current = current.right;
            }
        }
    }

    public Optional<Player> find(int minutes, int playerId) {
        Node current = root;
        while (current != null) {
            int comparison = compare(minutes, playerId, current.player);
            if (comparison == 0) {
                return Optional.of(current.player);
            }
            current = comparison < 0 ? current.left : current.right;
        }
        return Optional.empty();
    }

    /**
     * Returns players with minutes greater than or equal to the supplied minimum.
     * The proposed 270-minute cutoff is a caller choice, not a hidden BST rule.
     */
    public List<Player> atLeastMinutes(int minimum) {
        List<Player> players = new ArrayList<>();
        collectAtLeast(root, minimum, players);
        return players;
    }

    private void collectAtLeast(Node node, int minimum, List<Player> players) {
        if (node == null) {
            return;
        }
        if (node.player.minutes() >= minimum) {
            collectAtLeast(node.left, minimum, players);
            players.add(node.player);
            collectAtLeast(node.right, minimum, players);
        } else {
            collectAtLeast(node.right, minimum, players);
        }
    }

    private int compare(Player left, Player right) {
        return compare(left.minutes(), left.id(), right);
    }

    private int compare(int minutes, int playerId, Player player) {
        int minuteComparison = Integer.compare(minutes, player.minutes());
        return minuteComparison != 0 ? minuteComparison : Integer.compare(playerId, player.id());
    }

    private static final class Node {
        private final Player player;
        private Node left;
        private Node right;

        private Node(Player player) {
            this.player = player;
        }
    }
}
