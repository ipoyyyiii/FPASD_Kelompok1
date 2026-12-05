import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public class TacticalGraphTest {
    public static void main(String[] args) {
        findsReachableVerticesAndMinimumCostRoute();
        handlesUnreachableAndIdenticalEndpoints();
        rejectsUnrepresentableReachablePathCost();
        findsFinitePathWhenAnotherRouteOverflows();
        keepsDisconnectedVerticesUnreachableAfterOverflow();
        handlesSingletonGraph();
        supportsZeroCostEdges();
        handlesZeroCostCycle();
        rejectsMalformedVerticesAndCosts();
        buildsFormationModelsInSlotOrder();
        appliesEstimatedScoreThresholdAndMissingData();
        distinguishesPresentZeroFromMissingRoleScores();
        missingGoalkeeperScoreCreatesNoGraphEdges();
        rejectsInvalidModelScores();
        System.out.println("TacticalGraphTest PASS");
    }

    private static void findsReachableVerticesAndMinimumCostRoute() {
        TacticalGraph graph = sampleGraph();

        assert graph.bfs(0).equals(List.of(0, 1, 2));
        Optional<TacticalGraph.PathResult> route = graph.shortestPath(0, 2);
        assert route.isPresent();
        assert route.orElseThrow().vertices().equals(List.of(0, 1, 2));
        assert route.orElseThrow().cost() == 5.0;
        assertPath(graph.shortestPath(2, 0), List.of(2, 1, 0), 5.0);
    }

    private static void handlesUnreachableAndIdenticalEndpoints() {
        TacticalGraph graph = sampleGraph();

        assert graph.bfs(3).equals(List.of(3));
        assert graph.shortestPath(0, 3).isEmpty();
        assertPath(graph.shortestPath(0, 0), List.of(0), 0.0);
        assertPath(graph.shortestPath(3, 3), List.of(3), 0.0);
    }

    private static void rejectsUnrepresentableReachablePathCost() {
        TacticalGraph graph = new TacticalGraph(3);
        graph.addUndirectedEdge(0, 1, Double.MAX_VALUE);
        graph.addUndirectedEdge(1, 2, Double.MAX_VALUE);

        expectArithmeticException(() -> graph.shortestPath(0, 2));
    }

    private static void findsFinitePathWhenAnotherRouteOverflows() {
        TacticalGraph graph = new TacticalGraph(3);
        graph.addUndirectedEdge(0, 1, Double.MAX_VALUE);
        graph.addUndirectedEdge(1, 2, Double.MAX_VALUE);
        graph.addUndirectedEdge(0, 2, Double.MAX_VALUE);

        assertPath(graph.shortestPath(0, 2), List.of(0, 2), Double.MAX_VALUE);
    }

    private static void keepsDisconnectedVerticesUnreachableAfterOverflow() {
        TacticalGraph graph = new TacticalGraph(4);
        graph.addUndirectedEdge(0, 1, Double.MAX_VALUE);
        graph.addUndirectedEdge(1, 2, Double.MAX_VALUE);

        assert graph.shortestPath(0, 3).isEmpty();
    }

    private static void handlesSingletonGraph() {
        TacticalGraph graph = new TacticalGraph(1);

        assert graph.bfs(0).equals(List.of(0));
        assertPath(graph.shortestPath(0, 0), List.of(0), 0.0);
    }

    private static void supportsZeroCostEdges() {
        TacticalGraph graph = new TacticalGraph(3);
        graph.addUndirectedEdge(0, 1, 0.0);
        graph.addUndirectedEdge(1, 2, 1.0);
        graph.addUndirectedEdge(0, 2, 3.0);

        assertPath(graph.shortestPath(0, 2), List.of(0, 1, 2), 1.0);
        assert graph.shortestPath(0, 1).orElseThrow().cost() == 0.0;
    }

    private static void handlesZeroCostCycle() {
        TacticalGraph graph = new TacticalGraph(3);
        graph.addUndirectedEdge(0, 1, 0.0);
        graph.addUndirectedEdge(1, 2, 0.0);
        graph.addUndirectedEdge(2, 0, 0.0);

        assert graph.bfs(0).equals(List.of(0, 1, 2));
        assertPath(graph.shortestPath(0, 2), List.of(0, 2), 0.0);
    }

    private static void rejectsMalformedVerticesAndCosts() {
        expectIllegalArgument(() -> new TacticalGraph(-1));

        TacticalGraph graph = new TacticalGraph(4);
        expectIllegalArgument(() -> graph.addUndirectedEdge(-1, 0, 1.0));
        expectIllegalArgument(() -> graph.addUndirectedEdge(0, 4, 1.0));
        expectIllegalArgument(() -> graph.bfs(-1));
        expectIllegalArgument(() -> graph.bfs(4));
        expectIllegalArgument(() -> graph.shortestPath(-1, 0));
        expectIllegalArgument(() -> graph.shortestPath(0, 4));

        expectIllegalArgument(() -> graph.addUndirectedEdge(0, 1, -0.1));
        expectIllegalArgument(() -> graph.addUndirectedEdge(0, 1, Double.NaN));
        expectIllegalArgument(() -> graph.addUndirectedEdge(0, 1, Double.POSITIVE_INFINITY));
        expectIllegalArgument(() -> graph.addUndirectedEdge(0, 1, Double.NEGATIVE_INFINITY));
        assert graph.bfs(0).equals(List.of(0));
        assert graph.shortestPath(0, 1).isEmpty();

        TacticalGraph empty = new TacticalGraph(0);
        expectIllegalArgument(() -> empty.bfs(0));
        expectIllegalArgument(() -> empty.shortestPath(0, 0));
    }

    private static void buildsFormationModelsInSlotOrder() {
        for (String formationName : List.of("4-3-3", "4-2-3-1")) {
            Formation formation = Formation.of(formationName);
            TacticalGraph graph = TacticalGraph.fromScores(formation, scores(formation, 50.0));
            int goalkeeper = formation.slots().indexOf("GK");
            int striker = formation.slots().indexOf("ST");

            assert graph.bfs(goalkeeper).contains(striker) : formationName;
            TacticalGraph.PathResult route = graph.shortestPath(goalkeeper, striker).orElseThrow();
            assert route.vertices().get(0) == goalkeeper : formationName;
            assert route.vertices().get(route.vertices().size() - 1) == striker : formationName;
            assert route.cost() == (route.vertices().size() - 1) * 50.0 : formationName;

            for (int first = 0; first < formation.slots().size(); first++) {
                for (int second = first + 1; second < formation.slots().size(); second++) {
                    Optional<TacticalGraph.PathResult> path = graph.shortestPath(first, second);
                    if (formation.adjacent(formation.slots().get(first), formation.slots().get(second))) {
                        assert path.isPresent() && path.orElseThrow().cost() == 50.0
                                : formationName + " adjacent " + first + "-" + second;
                    } else {
                        assert path.isEmpty() || path.orElseThrow().cost() >= 100.0
                                : formationName + " nonadjacent " + first + "-" + second;
                    }
                }
            }
        }

        Formation formation = Formation.of("4-3-3");
        Map<String, OptionalDouble> disconnectedScores = scores(formation, 50.0);
        disconnectedScores.put("ST", OptionalDouble.empty());
        TacticalGraph disconnected = TacticalGraph.fromScores(formation, disconnectedScores);
        int goalkeeper = formation.slots().indexOf("GK");
        int striker = formation.slots().indexOf("ST");
        assert !disconnected.bfs(goalkeeper).contains(striker);
        assert disconnected.shortestPath(goalkeeper, striker).isEmpty();
    }

    private static void appliesEstimatedScoreThresholdAndMissingData() {
        Formation formation = Formation.of("4-3-3");
        Map<String, OptionalDouble> boundaryScores = emptyScores(formation);
        boundaryScores.put("GK", OptionalDouble.of(40.0));
        boundaryScores.put("LCB", OptionalDouble.of(40.0));
        boundaryScores.put("RCB", OptionalDouble.of(38.0));

        TacticalGraph boundary = TacticalGraph.fromScores(formation, boundaryScores);
        int goalkeeper = formation.slots().indexOf("GK");
        int leftCentreBack = formation.slots().indexOf("LCB");
        int rightCentreBack = formation.slots().indexOf("RCB");
        assert boundary.bfs(goalkeeper).equals(List.of(goalkeeper, leftCentreBack));
        assertPath(boundary.shortestPath(goalkeeper, leftCentreBack), List.of(goalkeeper, leftCentreBack), 60.0);
        assert boundary.shortestPath(goalkeeper, rightCentreBack).isEmpty();

        Map<String, OptionalDouble> missingScores = scores(formation, 50.0);
        missingScores.put("LCB", OptionalDouble.empty());
        TacticalGraph missing = TacticalGraph.fromScores(formation, missingScores);
        assert missing.shortestPath(
                formation.slots().indexOf("GK"), formation.slots().indexOf("LCB")).isEmpty();

        TacticalGraph absent = TacticalGraph.fromScores(
                formation, Map.of("GK", OptionalDouble.of(50.0)));
        assert absent.shortestPath(
                formation.slots().indexOf("GK"), formation.slots().indexOf("LCB")).isEmpty();
    }

    private static void distinguishesPresentZeroFromMissingRoleScores() {
        Formation formation = Formation.of("4-3-3");
        Map<String, OptionalDouble> roleScores = emptyScores(formation);
        roleScores.put("GK", OptionalDouble.of(0.0));
        roleScores.put("LCB", OptionalDouble.of(80.0));

        TacticalGraph graph = TacticalGraph.fromScores(formation, roleScores);
        int goalkeeper = formation.slots().indexOf("GK");
        int leftCentreBack = formation.slots().indexOf("LCB");
        int rightCentreBack = formation.slots().indexOf("RCB");

        assertPath(graph.shortestPath(goalkeeper, leftCentreBack),
                List.of(goalkeeper, leftCentreBack), 60.0);
        assert graph.shortestPath(goalkeeper, rightCentreBack).isEmpty();
    }

    private static void missingGoalkeeperScoreCreatesNoGraphEdges() {
        Formation formation = Formation.of("4-3-3");
        Map<String, OptionalDouble> roleScores = scores(formation, 100.0);
        roleScores.put("GK", OptionalDouble.empty());
        TacticalGraph graph = TacticalGraph.fromScores(formation, roleScores);
        int goalkeeper = formation.slots().indexOf("GK");
        int leftCentreBack = formation.slots().indexOf("LCB");

        assert graph.bfs(goalkeeper).equals(List.of(goalkeeper));
        assert graph.shortestPath(goalkeeper, leftCentreBack).isEmpty();
    }

    private static void rejectsInvalidModelScores() {
        Formation formation = Formation.of("4-3-3");
        for (double score : List.of(-0.1, 100.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            expectIllegalArgument(() -> TacticalGraph.fromScores(
                    formation, Map.of("GK", OptionalDouble.of(score))));
        }
        expectIllegalArgument(() -> TacticalGraph.fromScores(formation, Map.of("NOT_A_SLOT", OptionalDouble.empty())));

        Map<String, OptionalDouble> nullScore = new HashMap<>();
        nullScore.put("GK", null);
        expectIllegalArgument(() -> TacticalGraph.fromScores(formation, nullScore));
    }

    private static Map<String, OptionalDouble> scores(Formation formation, double score) {
        Map<String, OptionalDouble> scores = new HashMap<>();
        for (String slot : formation.slots()) {
            scores.put(slot, OptionalDouble.of(score));
        }
        return scores;
    }

    private static Map<String, OptionalDouble> emptyScores(Formation formation) {
        Map<String, OptionalDouble> scores = new HashMap<>();
        for (String slot : formation.slots()) {
            scores.put(slot, OptionalDouble.empty());
        }
        return scores;
    }

    private static TacticalGraph sampleGraph() {
        TacticalGraph graph = new TacticalGraph(4);
        graph.addUndirectedEdge(0, 1, 2.0);
        graph.addUndirectedEdge(1, 2, 3.0);
        graph.addUndirectedEdge(0, 2, 9.0);
        return graph;
    }

    private static void assertPath(
            Optional<TacticalGraph.PathResult> actual, List<Integer> vertices, double cost) {
        assert actual.isPresent();
        assert actual.orElseThrow().vertices().equals(vertices);
        assert actual.orElseThrow().cost() == cost;
    }

    private static void expectIllegalArgument(Runnable action) {
        boolean rejected = false;
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assert rejected;
    }

    private static void expectArithmeticException(Runnable action) {
        boolean rejected = false;
        try {
            action.run();
        } catch (ArithmeticException expected) {
            rejected = true;
        }
        assert rejected;
    }
}
