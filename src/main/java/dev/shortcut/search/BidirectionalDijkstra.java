package dev.shortcut.search;

import dev.shortcut.graph.Csr;
import dev.shortcut.graph.Graph;
import dev.shortcut.util.IntList;

/** Simultaneous forward and backward search, stopping when the queues prove optimality. */
public final class BidirectionalDijkstra implements Router {
    private final Graph graph;
    private final Labels forward;
    private final Labels backward;
    private long best;
    private int meet;

    public BidirectionalDijkstra(Graph graph) {
        this.graph = graph;
        this.forward = new Labels(graph.nodeCount());
        this.backward = new Labels(graph.nodeCount());
    }

    @Override
    public Route route(int source, int target) {
        forward.reset();
        backward.reset();
        best = Route.UNREACHABLE;
        meet = -1;
        forward.relax(source, 0, -1);
        backward.relax(target, 0, -1);
        if (source == target) {
            return new Route(0, new int[] {source}, 0);
        }
        int settled = 0;
        // Once one side is exhausted every path has been seen by the other side's scans.
        while (!forward.queue.isEmpty() && !backward.queue.isEmpty()
                && forward.queue.minKey() + backward.queue.minKey() < best) {
            if (forward.queue.minKey() <= backward.queue.minKey()) {
                step(graph.out(), forward, backward);
            } else {
                step(graph.in(), backward, forward);
            }
            settled++;
        }
        if (meet < 0) {
            return Route.none(settled);
        }
        IntList path = new IntList();
        int[] head = Dijkstra.Paths.walk(forward.parent, source, meet);
        for (int v : head) {
            path.add(v);
        }
        for (int v = meet; v != target; ) {
            v = backward.parent[v];
            path.add(v);
        }
        return new Route(best, path.toArray(), settled);
    }

    private void step(Csr arcs, Labels mine, Labels other) {
        int u = mine.queue.poll();
        for (int a = arcs.first()[u]; a < arcs.first()[u + 1]; a++) {
            int v = arcs.head()[a];
            long d = mine.dist[u] + arcs.weight()[a];
            mine.relax(v, d, u);
            if (other.dist[v] != Route.UNREACHABLE && d + other.dist[v] < best) {
                // d >= mine.dist[v], so re-read the label to keep path and length consistent.
                best = mine.dist[v] + other.dist[v];
                meet = v;
            }
        }
    }
}
