package dev.shortcut.graph;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.shortcut.TestGraphs;
import dev.shortcut.io.Dimacs;
import dev.shortcut.search.Dijkstra;
import dev.shortcut.search.Route;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

class GraphTest {
    @Test
    void sccMatchesMutualReachability() {
        for (int seed = 0; seed < 30; seed++) {
            Graph g = TestGraphs.random(40, 55, 5, seed);
            int[] component = StronglyConnected.components(g);
            Dijkstra dijkstra = new Dijkstra(g);
            long[][] d = new long[40][];
            for (int v = 0; v < 40; v++) {
                d[v] = dijkstra.oneToAll(v);
            }
            for (int u = 0; u < 40; u++) {
                for (int v = 0; v < 40; v++) {
                    boolean mutual = d[u][v] != Route.UNREACHABLE && d[v][u] != Route.UNREACHABLE;
                    assertEquals(mutual, component[u] == component[v], "seed " + seed);
                }
            }
        }
    }

    @Test
    void sccHandlesVeryDeepGraphsWithoutRecursion() {
        Graph.Builder b = Graph.builder();
        int n = 200_000;
        for (int v = 0; v < n; v++) {
            b.addNode(v, 0);
        }
        for (int v = 0; v < n; v++) {
            b.addArc(v, (v + 1) % n, 1);
        }
        assertEquals(n, StronglyConnected.largest(b.build()).nodeCount());
    }

    @Test
    void generatorIsDeterministicAndStronglyConnected() {
        Graph a = RoadNetworkGenerator.generate(30, 20, 5);
        Graph b = RoadNetworkGenerator.generate(30, 20, 5);
        assertArrayEquals(a.out().head(), b.out().head());
        assertArrayEquals(a.out().weight(), b.out().weight());
        assertTrue(a.nodeCount() > 500);
        for (int c : StronglyConnected.components(a)) {
            assertEquals(0, c);
        }
    }

    @Test
    void builderRejectsBadArcs() {
        Graph.Builder b = Graph.builder();
        b.addNode(0, 0);
        assertThrows(IllegalArgumentException.class, () -> b.addArc(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> b.addArc(0, 0, -1));
    }

    @Test
    void dimacsRoundTrip() throws IOException {
        Graph g = RoadNetworkGenerator.generate(10, 10, 2);
        StringWriter gr = new StringWriter();
        StringWriter co = new StringWriter();
        Dimacs.write(g, gr, co);
        Graph back = Dimacs.read(new StringReader(gr.toString()), new StringReader(co.toString()));
        assertArrayEquals(g.out().first(), back.out().first());
        assertArrayEquals(g.out().head(), back.out().head());
        assertArrayEquals(g.out().weight(), back.out().weight());
        assertEquals(Math.round(g.x(3)), back.x(3));
    }

    @Test
    void dimacsReportsMalformedInput() {
        for (String bad : new String[] {"", "a 1 2 3\n", "p sp 2 1\na 1 9 3\n", "p sp 2 1\na 1\n"}) {
            assertThrows(IOException.class,
                    () -> Dimacs.read(new StringReader(bad), new StringReader("")), bad);
        }
    }
}
