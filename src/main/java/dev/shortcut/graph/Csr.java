package dev.shortcut.graph;

/**
 * Compressed sparse row adjacency. The arcs of node {@code v} are the indices
 * {@code first[v] .. first[v+1]-1} of {@code head} and {@code weight}.
 */
public record Csr(int[] first, int[] head, int[] weight) {

    /** Groups the arcs {@code (from[i], to[i], w[i])} by {@code from}, keeping input order. */
    public static Csr of(int nodes, int[] from, int[] to, int[] w) {
        int[] first = new int[nodes + 1];
        for (int f : from) {
            first[f + 1]++;
        }
        for (int v = 0; v < nodes; v++) {
            first[v + 1] += first[v];
        }
        int[] next = first.clone();
        int[] head = new int[from.length];
        int[] weight = new int[from.length];
        for (int i = 0; i < from.length; i++) {
            int slot = next[from[i]]++;
            head[slot] = to[i];
            weight[slot] = w[i];
        }
        return new Csr(first, head, weight);
    }

    public int arcCount() {
        return head.length;
    }
}
