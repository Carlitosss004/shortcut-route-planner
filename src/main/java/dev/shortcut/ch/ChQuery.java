package dev.shortcut.ch;

import dev.shortcut.search.Labels;
import dev.shortcut.search.Route;
import dev.shortcut.search.Router;
import dev.shortcut.util.IntList;

/**
 * Bidirectional upward search over a {@link ContractionHierarchy}, with stall-on-demand:
 * a node whose label is provably too long (a higher ranked node offers a shorter way down
 * to it) is not expanded. One instance per thread.
 */
public final class ChQuery implements Router {
    private final ContractionHierarchy ch;
    private final Labels forward;
    private final Labels backward;
    private final boolean stalling;
    private long best;
    private int meet;
    private int settled;

    public ChQuery(ContractionHierarchy ch) {
        this(ch, true);
    }

    public ChQuery(ContractionHierarchy ch, boolean stalling) {
        this.ch = ch;
        this.stalling = stalling;
        this.forward = new Labels(ch.nodeCount());
        this.backward = new Labels(ch.nodeCount());
    }

    @Override
    public long distance(int source, int target) {
        search(source, target);
        return best;
    }

    @Override
    public Route route(int source, int target) {
        search(source, target);
        if (meet < 0) {
            return Route.none(settled);
        }
        IntList climb = new IntList(); // meet, ..., source
        for (int v = meet; v != source; v = forward.parent[v]) {
            climb.add(v);
        }
        climb.add(source);
        IntList path = new IntList();
        path.add(source);
        for (int i = climb.size() - 1; i > 0; i--) {
            ch.unpack(climb.get(i), climb.get(i - 1), path);
        }
        for (int v = meet; v != target; v = backward.parent[v]) {
            ch.unpack(v, backward.parent[v], path);
        }
        return new Route(best, path.toArray(), settled);
    }

    /** Nodes labelled by the last query in either direction (for visualisation). */
    public int[] lastSearchSpace() {
        IntList all = new IntList();
        for (int v : forward.touched()) {
            all.add(v);
        }
        for (int v : backward.touched()) {
            all.add(v);
        }
        return all.toArray();
    }

    private void search(int source, int target) {
        forward.reset();
        backward.reset();
        best = Route.UNREACHABLE;
        meet = -1;
        settled = 0;
        forward.relax(source, 0, -1);
        backward.relax(target, 0, -1);
        // Unlike plain bidirectional Dijkstra, each side may stop only on its own minimum.
        while (true) {
            long f = forward.queue.minKey();
            long b = backward.queue.minKey();
            if (Math.min(f, b) >= best) {
                return;
            }
            if (f <= b) {
                step(forward, backward, ch.up(), ch.down());
            } else {
                step(backward, forward, ch.down(), ch.up());
            }
        }
    }

    private void step(Labels mine, Labels other,
                      ContractionHierarchy.Side climb, ContractionHierarchy.Side opposite) {
        int u = mine.queue.poll();
        settled++;
        long d = mine.dist[u];
        if (other.dist[u] != Route.UNREACHABLE && d + other.dist[u] < best) {
            best = d + other.dist[u];
            meet = u;
        }
        if (stalling) {
            for (int a = opposite.first()[u]; a < opposite.first()[u + 1]; a++) {
                long above = mine.dist[opposite.head()[a]];
                if (above != Route.UNREACHABLE && above + opposite.weight()[a] < d) {
                    return;
                }
            }
        }
        for (int a = climb.first()[u]; a < climb.first()[u + 1]; a++) {
            mine.relax(climb.head()[a], d + climb.weight()[a], u);
        }
    }
}
