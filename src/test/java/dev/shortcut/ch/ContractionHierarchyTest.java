package dev.shortcut.ch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.shortcut.TestGraphs;
import dev.shortcut.graph.Graph;
import dev.shortcut.graph.RoadNetworkGenerator;
import dev.shortcut.search.Dijkstra;
import dev.shortcut.search.Route;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ContractionHierarchyTest {
    /** Checks distances and unpacked paths of every engine built on the hierarchy. */
    private static void verify(Graph g, ContractionHierarchy ch, int[] sources, String label) {
        Dijkstra truth = new Dijkstra(g);
        ChQuery stalling = new ChQuery(ch, true);
        ChQuery plain = new ChQuery(ch, false);
        Phast phast = new Phast(ch);
        int[] all = IntStream.range(0, g.nodeCount()).toArray();
        long[][] table = ManyToMany.table(ch, sources, all);
        for (int i = 0; i < sources.length; i++) {
            int s = sources[i];
            long[] expected = truth.oneToAll(s);
            assertArrayEquals(expected, phast.distancesFrom(s), label + " PHAST from " + s);
            assertArrayEquals(expected, table[i], label + " table from " + s);
            for (int t = 0; t < g.nodeCount(); t++) {
                for (ChQuery q : new ChQuery[] {stalling, plain}) {
                    Route r = q.route(s, t);
                    assertEquals(expected[t], r.distance(), label + " " + s + "->" + t);
                    assertEquals(expected[t], q.distance(s, t));
                    if (r.found()) {
                        assertEquals(expected[t], TestGraphs.length(g, r.path(), s, t),
                                label + " path " + s + "->" + t);
                    }
                }
            }
        }
    }

    @Test
    void exactOnManyRandomDigraphs() {
        for (int seed = 0; seed < 150; seed++) {
            int n = 2 + seed % 40;
            int maxWeight = new int[] {0, 1, 4, 10_000}[seed % 4];
            Graph g = TestGraphs.random(n, n * (1 + seed % 5), maxWeight, seed);
            verify(g, Contractor.build(g), IntStream.range(0, n).toArray(), "seed " + seed);
        }
    }

    @Test
    void exactOnRoadNetworks() {
        Graph g = RoadNetworkGenerator.generate(40, 40, 3);
        int[] sources = new Random(1).ints(25, 0, g.nodeCount()).toArray();
        verify(g, Contractor.build(g), sources, "road");
    }

    @Test
    void stingyWitnessSearchStaysExactButAddsShortcuts() {
        Graph g = RoadNetworkGenerator.generate(25, 25, 4);
        ContractionHierarchy stingy =
                Contractor.build(g, Contractor.Options.DEFAULT.withWitnessSettleLimit(1));
        ContractionHierarchy normal = Contractor.build(g);
        assertTrue(stingy.shortcutCount() > normal.shortcutCount());
        verify(g, stingy, new int[] {0, 7, 99, 300}, "stingy");
    }

    @Test
    void ranksAreAPermutationAndArcsOnlyClimb() {
        Graph g = RoadNetworkGenerator.generate(20, 20, 8);
        ContractionHierarchy ch = Contractor.build(g);
        int[] ranks = IntStream.range(0, g.nodeCount()).map(ch::rank).sorted().toArray();
        assertArrayEquals(IntStream.range(0, g.nodeCount()).toArray(), ranks);
        for (ContractionHierarchy.Side side : new ContractionHierarchy.Side[] {ch.up(), ch.down()}) {
            for (int v = 0; v < g.nodeCount(); v++) {
                for (int a = side.first()[v]; a < side.first()[v + 1]; a++) {
                    assertTrue(ch.rank(side.head()[a]) > ch.rank(v));
                }
            }
        }
    }

    @Test
    void exploresFarLessThanDijkstra() {
        Graph g = RoadNetworkGenerator.generate(80, 80, 1);
        ChQuery query = new ChQuery(Contractor.build(g));
        Dijkstra dijkstra = new Dijkstra(g);
        Random r = new Random(2);
        long ch = 0;
        long plain = 0;
        for (int i = 0; i < 100; i++) {
            int s = r.nextInt(g.nodeCount());
            int t = r.nextInt(g.nodeCount());
            ch += query.route(s, t).settled();
            plain += dijkstra.route(s, t).settled();
        }
        assertTrue(ch * 8 < plain, ch + " vs " + plain);
    }

    @Test
    void handlesTrivialGraphs() {
        assertEquals(0, Contractor.build(Graph.builder().build()).nodeCount());
        Graph.Builder b = Graph.builder();
        b.addNode(0, 0);
        b.addArc(0, 0, 3);
        Route r = new ChQuery(Contractor.build(b.build())).route(0, 0);
        assertEquals(0, r.distance());
        assertArrayEquals(new int[] {0}, r.path());
    }

    @Test
    void serializationRoundTripsAndDetectsDamage() throws IOException {
        Graph g = RoadNetworkGenerator.generate(15, 15, 6);
        ContractionHierarchy ch = Contractor.build(g);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ChSerializer.write(ch, bytes);
        byte[] data = bytes.toByteArray();
        ContractionHierarchy back = ChSerializer.read(new ByteArrayInputStream(data));
        verify(g, back, new int[] {0, 50}, "reloaded");

        byte[] flipped = data.clone();
        flipped[data.length - 9] ^= 1; // inside the last array
        assertThrows(IOException.class,
                () -> ChSerializer.read(new ByteArrayInputStream(flipped)));
        byte[] truncated = java.util.Arrays.copyOf(data, data.length / 2);
        assertThrows(IOException.class,
                () -> ChSerializer.read(new ByteArrayInputStream(truncated)));
        assertThrows(IOException.class,
                () -> ChSerializer.read(new ByteArrayInputStream(new byte[16])));
    }
}
