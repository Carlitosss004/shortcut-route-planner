package dev.shortcut.search;

import dev.shortcut.util.IndexedHeap;
import dev.shortcut.util.IntList;
import java.util.Arrays;

/**
 * Reusable state of one Dijkstra search: tentative distances, parents and the queue.
 * Resetting costs time proportional to the previous search, not to the graph size.
 */
public final class Labels {
    public final long[] dist;
    public final int[] parent;
    public final IndexedHeap queue;
    private final IntList touched = new IntList();

    public Labels(int nodes) {
        dist = new long[nodes];
        parent = new int[nodes];
        queue = new IndexedHeap(nodes);
        Arrays.fill(dist, Route.UNREACHABLE);
    }

    public void reset() {
        for (int i = 0; i < touched.size(); i++) {
            dist[touched.get(i)] = Route.UNREACHABLE;
        }
        touched.clear();
        queue.clear();
    }

    /** Lowers the label of {@code v} if {@code d} improves it, queueing it with {@code priority}. */
    public boolean relax(int v, long d, int from, long priority) {
        if (d >= dist[v]) {
            return false;
        }
        if (dist[v] == Route.UNREACHABLE) {
            touched.add(v);
        }
        dist[v] = d;
        parent[v] = from;
        queue.set(v, priority);
        return true;
    }

    public boolean relax(int v, long d, int from) {
        return relax(v, d, from, d);
    }

    /** Ids of all nodes that received a label since the last reset. */
    public int[] touched() {
        return touched.toArray();
    }
}
