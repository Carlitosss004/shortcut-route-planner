package dev.shortcut.graph;

import java.util.Random;

/**
 * Deterministic synthetic road networks: a jittered street grid with a three level road
 * hierarchy (residential, arterial, highway), missing blocks and one-way streets.
 * Weights are travel times in tenths of a second.
 */
public final class RoadNetworkGenerator {
    private static final double SPACING_METRES = 100.0;
    private static final int ARTERIAL_EVERY = 6;
    private static final int HIGHWAY_EVERY = 24;

    private RoadNetworkGenerator() {}

    /** Generates a {@code columns x rows} grid and keeps its largest strongly connected part. */
    public static Graph generate(int columns, int rows, long seed) {
        if (columns < 2 || rows < 2 || (long) columns * rows > 4_000_000) {
            throw new IllegalArgumentException("grid must be at least 2x2 and at most 4M nodes");
        }
        Random random = new Random(seed);
        Graph.Builder b = Graph.builder();
        double[] x = new double[columns * rows];
        double[] y = new double[columns * rows];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                int v = r * columns + c;
                x[v] = (c + (random.nextDouble() - 0.5) * 0.6) * SPACING_METRES;
                y[v] = (r + (random.nextDouble() - 0.5) * 0.6) * SPACING_METRES;
                b.addNode(x[v], y[v]);
            }
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                int v = r * columns + c;
                if (c + 1 < columns) {
                    street(b, random, x, y, v, v + 1, speedKmh(r));
                }
                if (r + 1 < rows) {
                    street(b, random, x, y, v, v + columns, speedKmh(c));
                }
            }
        }
        return StronglyConnected.largest(b.build());
    }

    private static int speedKmh(int line) {
        if (line % HIGHWAY_EVERY == HIGHWAY_EVERY / 2) {
            return 100;
        }
        return line % ARTERIAL_EVERY == ARTERIAL_EVERY / 2 ? 60 : 30;
    }

    private static void street(Graph.Builder b, Random random, double[] x, double[] y,
                               int u, int v, int speed) {
        boolean residential = speed == 30;
        if (residential && random.nextDouble() < 0.12) {
            return;
        }
        double metres = Math.hypot(x[u] - x[v], y[u] - y[v]);
        int weight = (int) Math.max(1, Math.round(metres / (speed / 3.6) * 10));
        if (residential && random.nextDouble() < 0.15) {
            if (random.nextBoolean()) {
                b.addArc(u, v, weight);
            } else {
                b.addArc(v, u, weight);
            }
        } else {
            b.addArc(u, v, weight).addArc(v, u, weight);
        }
    }
}
