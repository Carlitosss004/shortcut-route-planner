package dev.shortcut;

import dev.shortcut.graph.Graph;
import java.util.Random;

/** Graph factories shared by the tests. */
public final class TestGraphs {
    private TestGraphs() {}

    /**
     * Unstructured random digraph, deliberately nasty: parallel arcs, self loops, zero
     * weights, many ties and unreachable pairs.
     */
    public static Graph random(int nodes, int arcs, int maxWeight, long seed) {
        Random r = new Random(seed);
        Graph.Builder b = Graph.builder();
        for (int v = 0; v < nodes; v++) {
            b.addNode(r.nextInt(1000), r.nextInt(1000));
        }
        for (int i = 0; i < arcs; i++) {
            b.addArc(r.nextInt(nodes), r.nextInt(nodes), r.nextInt(maxWeight + 1));
        }
        return b.build();
    }

    /** Checks that {@code path} is a walk in {@code g} from s to t and returns its length. */
    public static long length(Graph g, int[] path, int s, int t) {
        if (path.length == 0 || path[0] != s || path[path.length - 1] != t) {
            throw new AssertionError("path does not join " + s + " and " + t);
        }
        long total = 0;
        for (int i = 1; i < path.length; i++) {
            int w = g.arcWeight(path[i - 1], path[i]);
            if (w < 0) {
                throw new AssertionError("no arc " + path[i - 1] + " -> " + path[i]);
            }
            total += w;
        }
        return total;
    }
}
