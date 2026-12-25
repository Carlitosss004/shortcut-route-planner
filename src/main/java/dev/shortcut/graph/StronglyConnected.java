package dev.shortcut.graph;

import dev.shortcut.util.IntList;
import java.util.Arrays;

/** Tarjan's strongly connected components, written iteratively to survive large graphs. */
public final class StronglyConnected {
    private StronglyConnected() {}

    /** Returns a component id for every node. */
    public static int[] components(Graph g) {
        int n = g.nodeCount();
        Csr out = g.out();
        int[] index = new int[n];
        int[] low = new int[n];
        int[] component = new int[n];
        int[] cursor = new int[n];
        Arrays.fill(index, -1);
        Arrays.fill(component, -1);
        IntList stack = new IntList();
        IntList calls = new IntList();
        int counter = 0;
        int components = 0;

        for (int root = 0; root < n; root++) {
            if (index[root] >= 0) {
                continue;
            }
            calls.add(root);
            while (!calls.isEmpty()) {
                int v = calls.get(calls.size() - 1);
                if (index[v] < 0) {
                    index[v] = low[v] = counter++;
                    cursor[v] = out.first()[v];
                    stack.add(v);
                }
                if (cursor[v] < out.first()[v + 1]) {
                    int w = out.head()[cursor[v]++];
                    if (index[w] < 0) {
                        calls.add(w);
                    } else if (component[w] < 0) { // w is still on the Tarjan stack
                        low[v] = Math.min(low[v], index[w]);
                    }
                    continue;
                }
                calls.pop();
                if (low[v] == index[v]) {
                    int w;
                    do {
                        w = stack.pop();
                        component[w] = components;
                    } while (w != v);
                    components++;
                }
                if (!calls.isEmpty()) {
                    int parent = calls.get(calls.size() - 1);
                    low[parent] = Math.min(low[parent], low[v]);
                }
            }
        }
        return component;
    }

    /** The subgraph induced by the largest strongly connected component, with dense node ids. */
    public static Graph largest(Graph g) {
        int n = g.nodeCount();
        if (n == 0) {
            return g;
        }
        int[] component = components(g);
        int[] size = new int[n];
        int best = 0;
        for (int c : component) {
            if (++size[c] > size[best]) {
                best = c;
            }
        }
        Graph.Builder b = Graph.builder();
        int[] id = new int[n];
        for (int v = 0; v < n; v++) {
            id[v] = component[v] == best ? b.addNode(g.x(v), g.y(v)) : -1;
        }
        Csr out = g.out();
        for (int u = 0; u < n; u++) {
            for (int a = out.first()[u]; a < out.first()[u + 1]; a++) {
                int v = out.head()[a];
                if (id[u] >= 0 && id[v] >= 0) {
                    b.addArc(id[u], id[v], out.weight()[a]);
                }
            }
        }
        return b.build();
    }
}
