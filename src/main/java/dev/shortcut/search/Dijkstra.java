package dev.shortcut.search;

import dev.shortcut.graph.Csr;
import dev.shortcut.graph.Graph;
import dev.shortcut.util.IntList;

/** Textbook Dijkstra with early exit. It is the ground truth the faster engines are tested against. */
public final class Dijkstra implements Router {
    private final Graph graph;
    private final Labels labels;

    public Dijkstra(Graph graph) {
        this.graph = graph;
        this.labels = new Labels(graph.nodeCount());
    }

    @Override
    public Route route(int source, int target) {
        int settled = search(graph.out(), source, target);
        if (labels.dist[target] == Route.UNREACHABLE) {
            return Route.none(settled);
        }
        return new Route(labels.dist[target], Paths.walk(labels.parent, source, target), settled);
    }

    /** Distances from {@code source} to every node. */
    public long[] oneToAll(int source) {
        search(graph.out(), source, -1);
        return labels.dist.clone();
    }

    /** Distances from every node to {@code target}. */
    public long[] allToOne(int target) {
        search(graph.in(), target, -1);
        return labels.dist.clone();
    }

    /** Nodes labelled by the most recent search (for visualisation). */
    public int[] lastSearchSpace() {
        return labels.touched();
    }

    private int search(Csr arcs, int source, int target) {
        labels.reset();
        labels.relax(source, 0, -1);
        int settled = 0;
        while (!labels.queue.isEmpty()) {
            int u = labels.queue.poll();
            settled++;
            if (u == target) {
                break;
            }
            for (int a = arcs.first()[u]; a < arcs.first()[u + 1]; a++) {
                labels.relax(arcs.head()[a], labels.dist[u] + arcs.weight()[a], u);
            }
        }
        return settled;
    }

    /** Path reconstruction from parent pointers. */
    static final class Paths {
        static int[] walk(int[] parent, int source, int target) {
            IntList reversed = new IntList();
            for (int v = target; v != source; v = parent[v]) {
                reversed.add(v);
            }
            reversed.add(source);
            int[] path = new int[reversed.size()];
            for (int i = 0; i < path.length; i++) {
                path[i] = reversed.get(path.length - 1 - i);
            }
            return path;
        }
    }
}
