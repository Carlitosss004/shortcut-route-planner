package dev.shortcut.search;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.shortcut.TestGraphs;
import dev.shortcut.graph.Graph;
import java.util.List;
import org.junit.jupiter.api.Test;

class BaselineRoutersTest {
    @Test
    void dijkstraOnAHandMadeGraph() {
        Graph.Builder b = Graph.builder();
        for (int i = 0; i < 5; i++) {
            b.addNode(i, 0);
        }
        b.addArc(0, 1, 4).addArc(0, 2, 1).addArc(2, 1, 2).addArc(1, 3, 1).addArc(2, 3, 7);
        Dijkstra d = new Dijkstra(b.build());
        Route r = d.route(0, 3);
        assertEquals(4, r.distance());
        assertArrayEquals(new int[] {0, 2, 1, 3}, r.path());
        assertEquals(false, d.route(0, 4).found());
        assertArrayEquals(new int[] {2}, d.route(2, 2).path());
    }

    @Test
    void bidirectionalAndAltAgreeWithDijkstraOnEveryPair() {
        for (int seed = 0; seed < 25; seed++) {
            Graph g = TestGraphs.random(35, 30 + seed * 5, seed % 2 == 0 ? 3 : 1000, seed);
            Dijkstra truth = new Dijkstra(g);
            List<Router> routers = List.of(new BidirectionalDijkstra(g), new AltRouter(g, 4));
            for (int s = 0; s < 35; s++) {
                for (int t = 0; t < 35; t++) {
                    long expected = truth.distance(s, t);
                    for (Router router : routers) {
                        Route r = router.route(s, t);
                        String where = router.getClass().getSimpleName() + " seed " + seed
                                + " " + s + "->" + t;
                        assertEquals(expected, r.distance(), where);
                        if (r.found()) {
                            assertEquals(expected, TestGraphs.length(g, r.path(), s, t), where);
                        }
                    }
                }
            }
        }
    }

    @Test
    void landmarkBoundNeverOverestimates() {
        Graph g = TestGraphs.random(60, 150, 50, 11);
        AltRouter alt = new AltRouter(g, 6);
        Dijkstra truth = new Dijkstra(g);
        for (int s = 0; s < 60; s++) {
            long[] d = truth.oneToAll(s);
            for (int t = 0; t < 60; t++) {
                assertTrue(alt.lowerBound(s, t) <= d[t]);
            }
        }
    }
}
