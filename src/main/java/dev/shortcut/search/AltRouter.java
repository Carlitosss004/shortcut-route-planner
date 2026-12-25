package dev.shortcut.search;

import dev.shortcut.graph.Csr;
import dev.shortcut.graph.Graph;
import java.util.Arrays;

/**
 * ALT: A* with Landmarks and the Triangle inequality (Goldberg and Harrelson, 2005).
 * Landmarks are picked by farthest-point selection. The bound is admissible but, when some
 * landmark distances are infinite, not necessarily consistent, so nodes may be reopened.
 */
public final class AltRouter implements Router {
    private final Graph graph;
    private final long[][] fromLandmark;
    private final long[][] toLandmark;
    private final Labels labels;

    public AltRouter(Graph graph, int landmarks) {
        this.graph = graph;
        this.labels = new Labels(graph.nodeCount());
        int k = Math.min(landmarks, graph.nodeCount());
        fromLandmark = new long[k][];
        toLandmark = new long[k][];
        Dijkstra dijkstra = new Dijkstra(graph);
        long[] nearest = new long[graph.nodeCount()];
        Arrays.fill(nearest, Route.UNREACHABLE);
        int next = 0;
        for (int i = 0; i < k; i++) {
            fromLandmark[i] = dijkstra.oneToAll(next);
            toLandmark[i] = dijkstra.allToOne(next);
            for (int v = 0; v < nearest.length; v++) {
                nearest[v] = Math.min(nearest[v], fromLandmark[i][v]);
            }
            for (int v = 0; v < nearest.length; v++) {
                if (nearest[v] > nearest[next]) {
                    next = v;
                }
            }
        }
    }

    /** Lower bound on the distance from {@code v} to {@code target}. */
    public long lowerBound(int v, int target) {
        long bound = 0;
        for (int i = 0; i < fromLandmark.length; i++) {
            long vl = toLandmark[i][v];
            long tl = toLandmark[i][target];
            if (vl != Route.UNREACHABLE && tl != Route.UNREACHABLE) {
                bound = Math.max(bound, vl - tl);
            }
            long lt = fromLandmark[i][target];
            long lv = fromLandmark[i][v];
            if (lt != Route.UNREACHABLE && lv != Route.UNREACHABLE) {
                bound = Math.max(bound, lt - lv);
            }
        }
        return bound;
    }

    @Override
    public Route route(int source, int target) {
        labels.reset();
        labels.relax(source, 0, -1);
        Csr out = graph.out();
        int settled = 0;
        while (!labels.queue.isEmpty()) {
            int u = labels.queue.poll();
            settled++;
            if (u == target) {
                return new Route(labels.dist[u], Dijkstra.Paths.walk(labels.parent, source, u), settled);
            }
            for (int a = out.first()[u]; a < out.first()[u + 1]; a++) {
                int v = out.head()[a];
                long d = labels.dist[u] + out.weight()[a];
                if (d < labels.dist[v]) {
                    labels.relax(v, d, u, d + lowerBound(v, target));
                }
            }
        }
        return Route.none(settled);
    }
}
