import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/** Manual graph: BFS is O(V + E); linear-scan Dijkstra is O(V^2 + E). */
public final class TacticalGraph {
    private final List<List<Edge>> adjacency;

    public TacticalGraph(int vertexCount) {
        if (vertexCount < 0) {
            throw new IllegalArgumentException("vertexCount cannot be negative");
        }
        adjacency = new ArrayList<>(vertexCount);
        for (int i = 0; i < vertexCount; i++) {
            adjacency.add(new ArrayList<>());
        }
    }

    /**
     * Builds the proposed estimate in formation slot order: mean endpoint Role
     * Scores, edges at 40 or above, and cost 100 minus the estimate. This is not
     * observed player chemistry; absent scores create no edge.
     */
    public static TacticalGraph fromScores(
            Formation formation, Map<String, OptionalDouble> roleScores) {
        Objects.requireNonNull(formation, "formation");
        Objects.requireNonNull(roleScores, "roleScores");
        List<String> slots = formation.slots();
        double[] scores = new double[slots.size()];
        boolean[] available = new boolean[slots.size()];

        for (Map.Entry<String, OptionalDouble> entry : roleScores.entrySet()) {
            String slot = entry.getKey();
            int index = slots.indexOf(slot);
            if (index < 0) {
                throw new IllegalArgumentException("Unknown slot: " + slot);
            }
            OptionalDouble score = entry.getValue();
            if (score == null) {
                throw new IllegalArgumentException("Score cannot be null for slot: " + slot);
            }
            if (score.isPresent()) {
                double value = score.getAsDouble();
                if (!Double.isFinite(value) || value < 0.0 || value > 100.0) {
                    throw new IllegalArgumentException("Role Score must be finite and in [0, 100]: " + slot);
                }
                scores[index] = value;
                available[index] = true;
            }
        }

        TacticalGraph graph = new TacticalGraph(slots.size());
        for (int first = 0; first < slots.size(); first++) {
            for (int second = first + 1; second < slots.size(); second++) {
                if (available[first] && available[second]
                        && formation.adjacent(slots.get(first), slots.get(second))) {
                    double estimate = (scores[first] + scores[second]) / 2.0;
                    if (estimate >= 40.0) {
                        graph.addUndirectedEdge(first, second, 100.0 - estimate);
                    }
                }
            }
        }
        return graph;
    }

    /**
     * Adds an undirected edge. Repeated calls create parallel edges; self-loops
     * are allowed and are stored twice, once for each direction.
     */
    public void addUndirectedEdge(int u, int v, double cost) {
        checkVertex(u);
        checkVertex(v);
        if (!Double.isFinite(cost) || cost < 0.0) {
            throw new IllegalArgumentException("edge cost must be finite and nonnegative");
        }

        adjacency.get(u).add(new Edge(v, cost));
        adjacency.get(v).add(new Edge(u, cost));
    }

    public List<Integer> bfs(int start) {
        checkVertex(start);
        boolean[] visited = new boolean[adjacency.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> order = new ArrayList<>();
        visited[start] = true;
        queue.add(start);

        while (!queue.isEmpty()) {
            int vertex = queue.remove();
            order.add(vertex);
            for (Edge edge : adjacency.get(vertex)) {
                if (!visited[edge.vertex]) {
                    visited[edge.vertex] = true;
                    queue.add(edge.vertex);
                }
            }
        }
        return List.copyOf(order);
    }

    /**
     * Returns the minimum-cost path, or empty if disconnected. Throws if the
     * reachable minimum cost cannot be represented as a finite double.
     */
    public Optional<PathResult> shortestPath(int start, int end) {
        checkVertex(start);
        checkVertex(end);

        int count = adjacency.size();
        double[] distance = new double[count];
        int[] previous = new int[count];
        boolean[] visited = new boolean[count];
        for (int i = 0; i < count; i++) {
            distance[i] = Double.POSITIVE_INFINITY;
            previous[i] = -1;
        }
        distance[start] = 0.0;

        for (int i = 0; i < count; i++) {
            int current = -1;
            double minimum = Double.POSITIVE_INFINITY;
            for (int vertex = 0; vertex < count; vertex++) {
                if (!visited[vertex] && distance[vertex] < minimum) {
                    current = vertex;
                    minimum = distance[vertex];
                }
            }
            if (current == -1 || current == end) {
                break;
            }

            visited[current] = true;
            for (Edge edge : adjacency.get(current)) {
                if (!visited[edge.vertex]) {
                    double candidate = distance[current] + edge.cost;
                    if (Double.isFinite(candidate) && candidate < distance[edge.vertex]) {
                        distance[edge.vertex] = candidate;
                        previous[edge.vertex] = current;
                    }
                }
            }
        }

        if (distance[end] == Double.POSITIVE_INFINITY) {
            if (bfs(start).contains(end)) {
                throw new ArithmeticException("reachable path cost exceeds the finite double range");
            }
            return Optional.empty();
        }

        List<Integer> reversePath = new ArrayList<>();
        for (int vertex = end; vertex != -1; vertex = previous[vertex]) {
            reversePath.add(vertex);
            if (vertex == start) {
                break;
            }
        }
        List<Integer> path = new ArrayList<>(reversePath.size());
        for (int i = reversePath.size() - 1; i >= 0; i--) {
            path.add(reversePath.get(i));
        }
        return Optional.of(new PathResult(path, distance[end]));
    }

    private void checkVertex(int vertex) {
        if (vertex < 0 || vertex >= adjacency.size()) {
            throw new IllegalArgumentException("vertex is outside the graph: " + vertex);
        }
    }

    public static final class PathResult {
        private final List<Integer> vertices;
        private final double cost;

        private PathResult(List<Integer> vertices, double cost) {
            this.vertices = List.copyOf(vertices);
            this.cost = cost;
        }

        public List<Integer> vertices() {
            return vertices;
        }

        public double cost() {
            return cost;
        }
    }

    private static final class Edge {
        private final int vertex;
        private final double cost;

        private Edge(int vertex, double cost) {
            this.vertex = vertex;
            this.cost = cost;
        }
    }
}
