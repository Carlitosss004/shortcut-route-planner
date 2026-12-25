package dev.shortcut.ch;

import dev.shortcut.search.Labels;
import dev.shortcut.search.Route;
import java.util.Arrays;

/**
 * PHAST one-to-all distances (Delling et al., 2011): a tiny upward search from the source,
 * then a single linear sweep over all nodes in descending rank. Nodes are renumbered by
 * sweep position, so the sweep reads memory almost sequentially and needs no priority queue.
 */
public final class Phast {
    private final ContractionHierarchy ch;
    private final int[] position; // node -> sweep position
    private final int[] first;    // downward arcs, grouped by sweep position
    private final int[] tail;     // sweep position of the higher ranked tail
    private final int[] weight;
    private final Labels upward;

    public Phast(ContractionHierarchy ch) {
        this.ch = ch;
        int n = ch.nodeCount();
        position = new int[n];
        int[] order = new int[n];
        for (int v = 0; v < n; v++) {
            position[v] = n - 1 - ch.rank(v);
            order[position[v]] = v;
        }
        ContractionHierarchy.Side down = ch.down();
        first = new int[n + 1];
        tail = new int[down.head().length];
        weight = new int[down.head().length];
        int next = 0;
        for (int p = 0; p < n; p++) {
            int v = order[p];
            for (int a = down.first()[v]; a < down.first()[v + 1]; a++) {
                tail[next] = position[down.head()[a]];
                weight[next] = down.weight()[a];
                next++;
            }
            first[p + 1] = next;
        }
        upward = new Labels(n);
    }

    /** Distances from {@code source} to every node, indexed by node id. */
    public long[] distancesFrom(int source) {
        int n = ch.nodeCount();
        long[] swept = new long[n];
        Arrays.fill(swept, Route.UNREACHABLE);
        ContractionHierarchy.Side up = ch.up();
        upward.reset();
        upward.relax(source, 0, -1);
        while (!upward.queue.isEmpty()) {
            int u = upward.queue.poll();
            swept[position[u]] = upward.dist[u];
            for (int a = up.first()[u]; a < up.first()[u + 1]; a++) {
                upward.relax(up.head()[a], upward.dist[u] + up.weight()[a], u);
            }
        }
        for (int p = 0; p < n; p++) {
            long best = swept[p];
            for (int a = first[p], end = first[p + 1]; a < end; a++) {
                long above = swept[tail[a]];
                if (above != Route.UNREACHABLE) {
                    best = Math.min(best, above + weight[a]);
                }
            }
            swept[p] = best;
        }
        long[] result = new long[n];
        for (int v = 0; v < n; v++) {
            result[v] = swept[position[v]];
        }
        return result;
    }
}
