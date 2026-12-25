package dev.shortcut.graph;

import dev.shortcut.util.IntList;

/** Immutable directed graph with non-negative integer weights and planar node coordinates. */
public final class Graph {
    private final Csr out;
    private final Csr in;
    private final double[] x;
    private final double[] y;

    private Graph(Csr out, Csr in, double[] x, double[] y) {
        this.out = out;
        this.in = in;
        this.x = x;
        this.y = y;
    }

    public int nodeCount() {
        return x.length;
    }

    public int arcCount() {
        return out.arcCount();
    }

    /** Outgoing arcs, grouped by tail. */
    public Csr out() {
        return out;
    }

    /** Incoming arcs, grouped by head; {@code head[i]} holds the tail of the original arc. */
    public Csr in() {
        return in;
    }

    public double x(int v) {
        return x[v];
    }

    public double y(int v) {
        return y[v];
    }

    /** Weight of the cheapest arc {@code u -> v}, or -1 when there is none. */
    public int arcWeight(int u, int v) {
        int best = -1;
        for (int a = out.first()[u]; a < out.first()[u + 1]; a++) {
            if (out.head()[a] == v && (best < 0 || out.weight()[a] < best)) {
                best = out.weight()[a];
            }
        }
        return best;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Accumulates nodes and arcs before freezing them into CSR form. */
    public static final class Builder {
        private double[] xs = new double[16];
        private double[] ys = new double[16];
        private int nodes;
        private final IntList from = new IntList();
        private final IntList to = new IntList();
        private final IntList weights = new IntList();

        public int addNode(double x, double y) {
            if (nodes == xs.length) {
                xs = java.util.Arrays.copyOf(xs, nodes * 2);
                ys = java.util.Arrays.copyOf(ys, nodes * 2);
            }
            xs[nodes] = x;
            ys[nodes] = y;
            return nodes++;
        }

        public Builder addArc(int u, int v, int weight) {
            if (u < 0 || v < 0 || u >= nodes || v >= nodes) {
                throw new IllegalArgumentException("arc " + u + " -> " + v + " references a missing node");
            }
            if (weight < 0) {
                throw new IllegalArgumentException("negative weight " + weight);
            }
            from.add(u);
            to.add(v);
            weights.add(weight);
            return this;
        }

        public Graph build() {
            int[] f = from.toArray();
            int[] t = to.toArray();
            int[] w = weights.toArray();
            return new Graph(
                    Csr.of(nodes, f, t, w),
                    Csr.of(nodes, t, f, w),
                    java.util.Arrays.copyOf(xs, nodes),
                    java.util.Arrays.copyOf(ys, nodes));
        }
    }
}
