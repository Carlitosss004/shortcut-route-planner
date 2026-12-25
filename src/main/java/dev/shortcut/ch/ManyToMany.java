package dev.shortcut.ch;

import dev.shortcut.search.Labels;
import dev.shortcut.search.Route;
import dev.shortcut.util.IntList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Distance tables with the bucket algorithm (Knopp et al., 2007). Each target runs one
 * backward upward search and leaves {@code (target, distance)} entries at the nodes it
 * reaches; each source then runs one forward search and joins against those buckets.
 * The cost is {@code |S| + |T|} searches instead of {@code |S| x |T|}.
 */
public final class ManyToMany {
    private record Entry(int column, long distance) {}

    private interface Visitor {
        void visit(int node, long distance);
    }

    private ManyToMany() {}

    /** {@code result[i][j]} is the distance from {@code sources[i]} to {@code targets[j]}. */
    public static long[][] table(ContractionHierarchy ch, int[] sources, int[] targets) {
        Labels labels = new Labels(ch.nodeCount());
        List<List<Entry>> buckets = new ArrayList<>(ch.nodeCount());
        for (int v = 0; v < ch.nodeCount(); v++) {
            buckets.add(null);
        }
        for (int j = 0; j < targets.length; j++) {
            int column = j;
            climb(labels, ch.down(), targets[j], (node, distance) -> {
                if (buckets.get(node) == null) {
                    buckets.set(node, new ArrayList<>());
                }
                buckets.get(node).add(new Entry(column, distance));
            });
        }
        long[][] result = new long[sources.length][targets.length];
        for (int i = 0; i < sources.length; i++) {
            long[] row = result[i];
            Arrays.fill(row, Route.UNREACHABLE);
            climb(labels, ch.up(), sources[i], (node, distance) -> {
                List<Entry> bucket = buckets.get(node);
                if (bucket != null) {
                    for (Entry e : bucket) {
                        row[e.column()] = Math.min(row[e.column()], distance + e.distance());
                    }
                }
            });
        }
        return result;
    }

    private static void climb(Labels labels, ContractionHierarchy.Side side, int start,
                              Visitor visitor) {
        labels.reset();
        labels.relax(start, 0, -1);
        IntList settled = new IntList();
        while (!labels.queue.isEmpty()) {
            int u = labels.queue.poll();
            settled.add(u);
            for (int a = side.first()[u]; a < side.first()[u + 1]; a++) {
                labels.relax(side.head()[a], labels.dist[u] + side.weight()[a], u);
            }
        }
        for (int i = 0; i < settled.size(); i++) {
            visitor.visit(settled.get(i), labels.dist[settled.get(i)]);
        }
    }
}
