package dev.shortcut.io;

import dev.shortcut.graph.Csr;
import dev.shortcut.graph.Graph;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;

/**
 * The 9th DIMACS Implementation Challenge formats: {@code .gr} for arcs and {@code .co} for
 * coordinates, both 1-indexed. Real road networks are published in this form.
 */
public final class Dimacs {
    private Dimacs() {}

    public static Graph read(Reader arcs, Reader coordinates) throws IOException {
        double[][] xy = null;
        BufferedReader co = new BufferedReader(coordinates);
        BufferedReader gr = new BufferedReader(arcs);
        int lineNumber = 0;
        int nodes = -1;
        String line;
        Graph.Builder b = Graph.builder();
        try {
            while ((line = gr.readLine()) != null) {
                lineNumber++;
                String[] t = line.trim().split("\\s+");
                if (t[0].equals("p")) {
                    nodes = Integer.parseInt(t[2]);
                    xy = readCoordinates(co, nodes);
                    for (int v = 0; v < nodes; v++) {
                        b.addNode(xy[0][v], xy[1][v]);
                    }
                } else if (t[0].equals("a")) {
                    if (nodes < 0) {
                        throw new IOException("arc before problem line");
                    }
                    b.addArc(Integer.parseInt(t[1]) - 1, Integer.parseInt(t[2]) - 1,
                            Integer.parseInt(t[3]));
                }
            }
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            throw new IOException("bad .gr line " + lineNumber + ": " + e.getMessage(), e);
        }
        if (nodes < 0) {
            throw new IOException("missing problem line in .gr file");
        }
        return b.build();
    }

    private static double[][] readCoordinates(BufferedReader co, int nodes) throws IOException {
        double[][] xy = new double[2][nodes];
        String line;
        while ((line = co.readLine()) != null) {
            String[] t = line.trim().split("\\s+");
            if (t[0].equals("v")) {
                int v = Integer.parseInt(t[1]) - 1;
                xy[0][v] = Double.parseDouble(t[2]);
                xy[1][v] = Double.parseDouble(t[3]);
            }
        }
        return xy;
    }

    public static void write(Graph g, Writer arcs, Writer coordinates) throws IOException {
        arcs.write("p sp " + g.nodeCount() + " " + g.arcCount() + "\n");
        Csr out = g.out();
        for (int u = 0; u < g.nodeCount(); u++) {
            for (int a = out.first()[u]; a < out.first()[u + 1]; a++) {
                arcs.write("a " + (u + 1) + " " + (out.head()[a] + 1) + " " + out.weight()[a] + "\n");
            }
        }
        coordinates.write("p aux sp co " + g.nodeCount() + "\n");
        for (int v = 0; v < g.nodeCount(); v++) {
            coordinates.write("v " + (v + 1) + " " + Math.round(g.x(v)) + " " + Math.round(g.y(v)) + "\n");
        }
        arcs.flush();
        coordinates.flush();
    }
}
