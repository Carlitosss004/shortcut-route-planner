package dev.shortcut.viz;

import dev.shortcut.graph.Csr;
import dev.shortcut.graph.Graph;
import java.util.Locale;

/** Draws side-by-side panels comparing how much of the map two searches had to explore. */
public final class SvgRenderer {
    private static final int PANEL = 600;
    private static final int MARGIN = 14;
    private static final int HEADER = 44;

    /** One panel: a title, the nodes the search labelled and the route it returned. */
    public record Panel(String title, int[] explored, int[] route) {}

    private SvgRenderer() {}

    public static String render(Graph g, Panel... panels) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (int v = 0; v < g.nodeCount(); v++) {
            minX = Math.min(minX, g.x(v));
            maxX = Math.max(maxX, g.x(v));
            minY = Math.min(minY, g.y(v));
            maxY = Math.max(maxY, g.y(v));
        }
        double scale = (PANEL - 2 * MARGIN) / Math.max(1e-9, Math.max(maxX - minX, maxY - minY));
        String roads = roads(g, minX, minY, scale);
        StringBuilder s = new StringBuilder();
        int width = PANEL * panels.length;
        s.append(String.format(Locale.ROOT,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\" width=\"%d\" "
                        + "height=\"%d\" font-family=\"sans-serif\">%n",
                width, PANEL + HEADER, width, PANEL + HEADER));
        s.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>\n");
        s.append("<defs><path id=\"roads\" fill=\"none\" stroke=\"#c4c4c4\" stroke-width=\"0.8\" d=\"")
                .append(roads).append("\"/></defs>\n");
        for (int i = 0; i < panels.length; i++) {
            Panel p = panels[i];
            s.append("<g transform=\"translate(").append(i * PANEL).append(",0)\">\n");
            s.append("<text x=\"").append(MARGIN).append("\" y=\"28\" font-size=\"18\" fill=\"#222\">")
                    .append(escape(p.title())).append("</text>\n");
            s.append("<g transform=\"translate(0,").append(HEADER).append(")\">\n");
            s.append("<use href=\"#roads\"/>\n");
            s.append("<path stroke=\"#2a78d6\" stroke-width=\"3\" stroke-linecap=\"round\" d=\"");
            for (int v : p.explored()) {
                s.append('M').append(point(g, v, minX, minY, scale)).append("h0");
            }
            s.append("\"/>\n");
            s.append("<path fill=\"none\" stroke=\"#e34948\" stroke-width=\"2.5\" d=\"");
            for (int k = 0; k < p.route().length; k++) {
                s.append(k == 0 ? 'M' : 'L').append(point(g, p.route()[k], minX, minY, scale));
            }
            s.append("\"/>\n");
            if (p.route().length > 0) {
                for (int v : new int[] {p.route()[0], p.route()[p.route().length - 1]}) {
                    String[] xy = point(g, v, minX, minY, scale).split(" ");
                    s.append("<circle r=\"6\" fill=\"#222\" cx=\"").append(xy[0])
                            .append("\" cy=\"").append(xy[1]).append("\"/>\n");
                }
            }
            s.append("</g></g>\n");
        }
        return s.append("</svg>\n").toString();
    }

    private static String roads(Graph g, double minX, double minY, double scale) {
        StringBuilder d = new StringBuilder();
        Csr out = g.out();
        for (int u = 0; u < g.nodeCount(); u++) {
            for (int a = out.first()[u]; a < out.first()[u + 1]; a++) {
                int v = out.head()[a];
                // Draw two-way streets once.
                if (u < v || g.arcWeight(v, u) < 0) {
                    d.append('M').append(point(g, u, minX, minY, scale))
                            .append('L').append(point(g, v, minX, minY, scale));
                }
            }
        }
        return d.toString();
    }

    private static String point(Graph g, int v, double minX, double minY, double scale) {
        long x = Math.round((MARGIN + (g.x(v) - minX) * scale) * 10);
        long y = Math.round((MARGIN + (g.y(v) - minY) * scale) * 10);
        return x / 10.0 + " " + y / 10.0;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
