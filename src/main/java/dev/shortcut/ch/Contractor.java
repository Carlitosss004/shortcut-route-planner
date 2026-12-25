package dev.shortcut.ch;

import dev.shortcut.graph.Csr;
import dev.shortcut.graph.Graph;
import dev.shortcut.search.Labels;
import dev.shortcut.util.IndexedHeap;
import dev.shortcut.util.IntList;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds a contraction hierarchy (Geisberger et al., 2008).
 *
 * <p>Nodes are removed from the graph one at a time, least important first. Removing {@code v}
 * must preserve all distances among the remaining nodes, so for every in-neighbour {@code u}
 * and out-neighbour {@code w} a shortcut {@code u -> w} is added unless a local "witness"
 * search finds a path around {@code v} that is at least as short. The witness search is
 * bounded: giving up early only adds a redundant shortcut, never a wrong answer.
 */
public final class Contractor {

    /** Tuning knobs; the defaults suit road networks. */
    public record Options(int witnessSettleLimit, int edgeDifferenceWeight,
                          int deletedNeighbourWeight, int levelWeight) {
        public static final Options DEFAULT = new Options(60, 4, 2, 1);

        public Options withWitnessSettleLimit(int limit) {
            return new Options(limit, edgeDifferenceWeight, deletedNeighbourWeight, levelWeight);
        }
    }

    private static final class Arc {
        final int other;
        int weight;
        int middle;

        Arc(int other, int weight, int middle) {
            this.other = other;
            this.weight = weight;
            this.middle = middle;
        }
    }

    private record Shortcut(int from, int to, int weight) {}

    private final Options options;
    private final int n;
    // The shrinking "core" graph: only arcs between not-yet-contracted nodes.
    private final List<List<Arc>> out;
    private final List<List<Arc>> in;
    // Arcs frozen at the moment their lower endpoint was contracted.
    private final List<List<Arc>> frozenUp;
    private final List<List<Arc>> frozenDown;
    private final Labels witness;
    private final int[] deletedNeighbours;
    private final int[] level;

    private Contractor(Graph graph, Options options) {
        this.options = options;
        this.n = graph.nodeCount();
        out = emptyLists(n);
        in = emptyLists(n);
        frozenUp = emptyLists(n);
        frozenDown = emptyLists(n);
        witness = new Labels(n);
        deletedNeighbours = new int[n];
        level = new int[n];
        Csr arcs = graph.out();
        for (int u = 0; u < n; u++) {
            for (int a = arcs.first()[u]; a < arcs.first()[u + 1]; a++) {
                // Self loops never lie on a shortest path when weights are non-negative.
                if (arcs.head()[a] != u) {
                    upsert(u, arcs.head()[a], arcs.weight()[a], -1);
                }
            }
        }
    }

    public static ContractionHierarchy build(Graph graph) {
        return build(graph, Options.DEFAULT);
    }

    public static ContractionHierarchy build(Graph graph, Options options) {
        return new Contractor(graph, options).run();
    }

    private ContractionHierarchy run() {
        IndexedHeap order = new IndexedHeap(n);
        for (int v = 0; v < n; v++) {
            order.set(v, priority(v, shortcutsFor(v).size()));
        }
        int[] rank = new int[n];
        int next = 0;
        while (!order.isEmpty()) {
            int v = order.poll();
            // Lazy update: the stored priority may be stale, so re-evaluate before committing.
            List<Shortcut> shortcuts = shortcutsFor(v);
            long current = priority(v, shortcuts.size());
            if (current > order.minKey()) {
                order.set(v, current);
                continue;
            }
            rank[v] = next++;
            for (int neighbour : contract(v, shortcuts)) {
                order.set(neighbour, priority(neighbour, shortcutsFor(neighbour).size()));
            }
        }
        return new ContractionHierarchy(rank, freeze(frozenUp), freeze(frozenDown));
    }

    private long priority(int v, int shortcuts) {
        int edgeDifference = shortcuts - in.get(v).size() - out.get(v).size();
        return (long) options.edgeDifferenceWeight() * edgeDifference
                + (long) options.deletedNeighbourWeight() * deletedNeighbours[v]
                + (long) options.levelWeight() * level[v];
    }

    /** Removes {@code v} from the core and returns its former neighbours. */
    private int[] contract(int v, List<Shortcut> shortcuts) {
        frozenUp.set(v, out.get(v));
        frozenDown.set(v, in.get(v));
        IntList neighbours = new IntList();
        for (Arc arc : out.get(v)) {
            in.get(arc.other).removeIf(x -> x.other == v);
            neighbours.add(arc.other);
        }
        for (Arc arc : in.get(v)) {
            out.get(arc.other).removeIf(x -> x.other == v);
            if (indexOf(out.get(v), arc.other) < 0) { // two-way roads are already listed
                neighbours.add(arc.other);
            }
        }
        for (int i = 0; i < neighbours.size(); i++) {
            int u = neighbours.get(i);
            deletedNeighbours[u]++;
            level[u] = Math.max(level[u], level[v] + 1);
        }
        for (Shortcut s : shortcuts) {
            upsert(s.from(), s.to(), s.weight(), v);
        }
        return neighbours.toArray();
    }

    /** The shortcuts that contracting {@code v} would require right now. */
    private List<Shortcut> shortcutsFor(int v) {
        List<Shortcut> result = new ArrayList<>();
        List<Arc> outgoing = out.get(v);
        if (outgoing.isEmpty()) {
            return result;
        }
        long longestOut = 0;
        for (Arc arc : outgoing) {
            longestOut = Math.max(longestOut, arc.weight);
        }
        for (Arc first : in.get(v)) {
            int u = first.other;
            searchWitnesses(u, v, first.weight + longestOut);
            for (Arc second : outgoing) {
                int w = second.other;
                long via = (long) first.weight + second.weight;
                // A tentative label is still the length of a real path, hence a valid witness.
                if (w != u && witness.dist[w] > via) {
                    result.add(new Shortcut(u, w, Math.toIntExact(via)));
                }
            }
        }
        return result;
    }

    private void searchWitnesses(int source, int excluded, long limit) {
        witness.reset();
        witness.relax(source, 0, -1);
        int settled = 0;
        while (!witness.queue.isEmpty()
                && witness.queue.minKey() <= limit
                && settled++ < options.witnessSettleLimit()) {
            int u = witness.queue.poll();
            for (Arc arc : out.get(u)) {
                if (arc.other != excluded) {
                    witness.relax(arc.other, witness.dist[u] + arc.weight, u);
                }
            }
        }
    }

    /** Adds {@code u -> w} or lowers the existing arc; the core never holds parallel arcs. */
    private void upsert(int u, int w, int weight, int middle) {
        int at = indexOf(out.get(u), w);
        if (at < 0) {
            out.get(u).add(new Arc(w, weight, middle));
            in.get(w).add(new Arc(u, weight, middle));
            return;
        }
        Arc forward = out.get(u).get(at);
        if (weight < forward.weight) {
            Arc backward = in.get(w).get(indexOf(in.get(w), u));
            forward.weight = backward.weight = weight;
            forward.middle = backward.middle = middle;
        }
    }

    private static int indexOf(List<Arc> arcs, int other) {
        for (int i = 0; i < arcs.size(); i++) {
            if (arcs.get(i).other == other) {
                return i;
            }
        }
        return -1;
    }

    private static List<List<Arc>> emptyLists(int n) {
        List<List<Arc>> lists = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            lists.add(new ArrayList<>(4));
        }
        return lists;
    }

    private static ContractionHierarchy.Side freeze(List<List<Arc>> lists) {
        int[] first = new int[lists.size() + 1];
        for (int v = 0; v < lists.size(); v++) {
            first[v + 1] = first[v] + lists.get(v).size();
        }
        int total = first[lists.size()];
        int[] head = new int[total];
        int[] weight = new int[total];
        int[] middle = new int[total];
        int i = 0;
        for (List<Arc> list : lists) {
            for (Arc arc : list) {
                head[i] = arc.other;
                weight[i] = arc.weight;
                middle[i] = arc.middle;
                i++;
            }
        }
        return new ContractionHierarchy.Side(first, head, weight, middle);
    }
}
