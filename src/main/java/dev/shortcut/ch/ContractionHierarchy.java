package dev.shortcut.ch;

import dev.shortcut.util.IntList;

/**
 * The preprocessed index. It is immutable and can be shared by any number of query objects.
 *
 * <p>{@code up} holds, for every node, its arcs <em>to</em> higher ranked nodes. {@code down}
 * holds its arcs <em>from</em> higher ranked nodes, stored reversed, so both query directions
 * only ever climb the hierarchy. Each arc carries the node it bypasses ({@code -1} for an
 * original road), which is all that is needed to unpack a shortcut.
 */
public final class ContractionHierarchy {
    /** Upward adjacency: arcs of {@code v} are {@code first[v] .. first[v+1]-1}. */
    public record Side(int[] first, int[] head, int[] weight, int[] middle) {
        int find(int v, int other) {
            for (int a = first[v]; a < first[v + 1]; a++) {
                if (head[a] == other) {
                    return a;
                }
            }
            throw new IllegalStateException("corrupt hierarchy: missing arc " + v + " / " + other);
        }
    }

    private final int[] rank;
    private final Side up;
    private final Side down;

    ContractionHierarchy(int[] rank, Side up, Side down) {
        this.rank = rank;
        this.up = up;
        this.down = down;
    }

    public int nodeCount() {
        return rank.length;
    }

    /** Contraction order of {@code v}; higher means more important. */
    public int rank(int v) {
        return rank[v];
    }

    public Side up() {
        return up;
    }

    public Side down() {
        return down;
    }

    int[] ranks() {
        return rank;
    }

    public int arcCount() {
        return up.head().length + down.head().length;
    }

    public int shortcutCount() {
        int count = 0;
        for (Side side : new Side[] {up, down}) {
            for (int m : side.middle()) {
                if (m >= 0) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Appends to {@code path} the original nodes of the arc {@code tail -> head}, excluding
     * {@code tail}. Uses an explicit stack because shortcuts can nest very deeply.
     */
    void unpack(int tail, int head, IntList path) {
        IntList stack = new IntList(); // pairs, pushed as (tail, head)
        stack.add(tail);
        stack.add(head);
        while (!stack.isEmpty()) {
            int w = stack.pop();
            int u = stack.pop();
            int middle = rank[u] < rank[w]
                    ? up.middle()[up.find(u, w)]
                    : down.middle()[down.find(w, u)];
            if (middle < 0) {
                path.add(w);
            } else {
                // Second half first so that the first half is expanded first.
                stack.add(middle);
                stack.add(w);
                stack.add(u);
                stack.add(middle);
            }
        }
    }
}
