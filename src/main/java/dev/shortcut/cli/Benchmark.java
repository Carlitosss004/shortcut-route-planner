package dev.shortcut.cli;

import dev.shortcut.ch.ChQuery;
import dev.shortcut.ch.ContractionHierarchy;
import dev.shortcut.ch.Contractor;
import dev.shortcut.ch.ManyToMany;
import dev.shortcut.ch.Phast;
import dev.shortcut.graph.Graph;
import dev.shortcut.search.AltRouter;
import dev.shortcut.search.BidirectionalDijkstra;
import dev.shortcut.search.Dijkstra;
import dev.shortcut.search.Route;
import dev.shortcut.search.Router;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/** Times every engine on the same random queries and checks that all answers agree. */
final class Benchmark {
    private Benchmark() {}

    static void run(Graph g, int queries, long seed, PrintStream out) {
        out.printf(Locale.ROOT, "graph: %,d nodes, %,d arcs%n", g.nodeCount(), g.arcCount());
        long start = System.nanoTime();
        ContractionHierarchy ch = Contractor.build(g);
        out.printf(Locale.ROOT, "contraction: %.2f s, %,d shortcuts%n",
                seconds(start), ch.shortcutCount());
        start = System.nanoTime();
        AltRouter alt = new AltRouter(g, 16);
        out.printf(Locale.ROOT, "ALT preprocessing (16 landmarks): %.2f s%n%n", seconds(start));

        Random random = new Random(seed);
        int[][] pairs = new int[queries][];
        for (int i = 0; i < queries; i++) {
            pairs[i] = new int[] {random.nextInt(g.nodeCount()), random.nextInt(g.nodeCount())};
        }
        out.printf("%d random point-to-point queries, path included%n", queries);
        out.printf("%-24s %12s %12s %10s%n", "engine", "mean ms", "settled", "speed-up");
        long[] truth = new long[queries];
        double base = measure(out, "Dijkstra", new Dijkstra(g), pairs, truth, true, 0);
        measure(out, "Bidirectional Dijkstra", new BidirectionalDijkstra(g), pairs, truth, false, base);
        measure(out, "ALT", alt, pairs, truth, false, base);
        measure(out, "CH without stalling", new ChQuery(ch, false), pairs, truth, false, base);
        measure(out, "CH", new ChQuery(ch), pairs, truth, false, base);

        int size = Math.min(200, g.nodeCount());
        int[] sources = random.ints(size, 0, g.nodeCount()).toArray();
        int[] targets = random.ints(size, 0, g.nodeCount()).toArray();
        ChQuery query = new ChQuery(ch);
        start = System.nanoTime();
        long[][] pairwise = new long[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                pairwise[i][j] = query.distance(sources[i], targets[j]);
            }
        }
        double pairwiseSeconds = seconds(start);
        start = System.nanoTime();
        long[][] table = ManyToMany.table(ch, sources, targets);
        double tableSeconds = seconds(start);
        require(Arrays.deepEquals(pairwise, table), "many-to-many disagrees with CH queries");
        out.printf(Locale.ROOT, "%n%dx%d distance table: %.1f ms with buckets, %.1f ms pairwise%n",
                size, size, tableSeconds * 1000, pairwiseSeconds * 1000);

        int trees = 20;
        Dijkstra dijkstra = new Dijkstra(g);
        Phast phast = new Phast(ch);
        double dijkstraSeconds = 0;
        double phastSeconds = 0;
        for (int i = 0; i < trees; i++) {
            int source = sources[i % size];
            start = System.nanoTime();
            long[] expected = dijkstra.oneToAll(source);
            dijkstraSeconds += seconds(start);
            start = System.nanoTime();
            long[] actual = phast.distancesFrom(source);
            phastSeconds += seconds(start);
            require(Arrays.equals(expected, actual), "PHAST disagrees with Dijkstra");
        }
        out.printf(Locale.ROOT, "one-to-all (mean of %d): %.2f ms PHAST, %.2f ms Dijkstra%n",
                trees, phastSeconds * 1000 / trees, dijkstraSeconds * 1000 / trees);
        out.println("all engines returned identical distances");
    }

    private static double measure(PrintStream out, String name, Router router, int[][] pairs,
                                  long[] truth, boolean record, double baseline) {
        // Warm up the JIT before timing.
        for (int i = 0; i < Math.min(pairs.length, 200); i++) {
            router.route(pairs[i][0], pairs[i][1]);
        }
        long settled = 0;
        long[] answers = new long[pairs.length];
        long start = System.nanoTime();
        for (int i = 0; i < pairs.length; i++) {
            Route route = router.route(pairs[i][0], pairs[i][1]);
            answers[i] = route.distance();
            settled += route.settled();
        }
        double ms = seconds(start) * 1000 / pairs.length;
        if (record) {
            System.arraycopy(answers, 0, truth, 0, answers.length);
        }
        require(Arrays.equals(truth, answers), name + " disagrees with Dijkstra");
        String speedUp = baseline == 0 ? "1x" : String.format(Locale.ROOT, "%.0fx", baseline / ms);
        out.printf(Locale.ROOT, "%-24s %12.3f %,12d %10s%n",
                name, ms, settled / pairs.length, speedUp);
        return ms;
    }

    private static double seconds(long start) {
        return (System.nanoTime() - start) / 1e9;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
