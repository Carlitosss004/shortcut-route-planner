package dev.shortcut.cli;

import dev.shortcut.ch.ChQuery;
import dev.shortcut.ch.ChSerializer;
import dev.shortcut.ch.ContractionHierarchy;
import dev.shortcut.ch.Contractor;
import dev.shortcut.graph.Graph;
import dev.shortcut.graph.RoadNetworkGenerator;
import dev.shortcut.io.Dimacs;
import dev.shortcut.search.Dijkstra;
import dev.shortcut.search.Route;
import dev.shortcut.viz.SvgRenderer;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Command line front end. A map named {@code city} is the pair city.gr / city.co. */
public final class Main {
    private static final String USAGE = """
            usage: shortcut <command> [--option value]...
              generate  --out NAME [--width 200] [--height 200] [--seed 1]
              build     --map NAME                     writes NAME.ch
              route     --map NAME --from ID --to ID   requires NAME.ch
              visualize --out FILE.svg [--width 80] [--height 80] [--seed 1]
              bench     [--width 200] [--height 200] [--seed 1] [--queries 1000]
            """;

    private Main() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    /** Runs one command and returns the process exit code. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0 || args[0].equals("help") || args[0].equals("--help")) {
            out.print(USAGE);
            return args.length == 0 ? 2 : 0;
        }
        try {
            Map<String, String> options = parse(args);
            switch (args[0]) {
                case "generate" -> generate(options, out);
                case "build" -> build(options, out);
                case "route" -> route(options, out);
                case "visualize" -> visualize(options, out);
                case "bench" -> bench(options, out);
                default -> throw new IllegalArgumentException("unknown command " + args[0]);
            }
            return 0;
        } catch (IllegalArgumentException e) {
            err.println("error: " + e.getMessage());
            return 2;
        } catch (NoSuchFileException e) {
            err.println("error: no such file " + e.getFile());
            return 1;
        } catch (EOFException e) {
            err.println("error: unexpected end of file (truncated input?)");
            return 1;
        } catch (IOException e) {
            err.println("error: " + e.getMessage());
            return 1;
        }
    }

    private static void generate(Map<String, String> o, PrintStream out) throws IOException {
        allow(o, "out", "width", "height", "seed");
        String name = required(o, "out");
        Graph g = network(o, 200);
        try (Writer gr = Files.newBufferedWriter(Path.of(name + ".gr"));
             Writer co = Files.newBufferedWriter(Path.of(name + ".co"))) {
            Dimacs.write(g, gr, co);
        }
        out.printf(Locale.ROOT, "wrote %s.gr and %s.co: %,d nodes, %,d arcs%n",
                name, name, g.nodeCount(), g.arcCount());
    }

    private static void build(Map<String, String> o, PrintStream out) throws IOException {
        allow(o, "map");
        String name = required(o, "map");
        Graph g = load(name);
        long start = System.nanoTime();
        ContractionHierarchy ch = Contractor.build(g);
        double seconds = (System.nanoTime() - start) / 1e9;
        Path file = Path.of(name + ".ch");
        try (OutputStream stream = Files.newOutputStream(file)) {
            ChSerializer.write(ch, stream);
        }
        out.printf(Locale.ROOT, "contracted %,d nodes in %.2f s, %,d shortcuts, %,d KiB -> %s%n",
                g.nodeCount(), seconds, ch.shortcutCount(), Files.size(file) / 1024, file);
    }

    private static void route(Map<String, String> o, PrintStream out) throws IOException {
        allow(o, "map", "from", "to");
        String name = required(o, "map");
        ContractionHierarchy ch;
        try (InputStream stream = Files.newInputStream(Path.of(name + ".ch"))) {
            ch = ChSerializer.read(stream);
        }
        int from = node(o, "from", ch.nodeCount());
        int to = node(o, "to", ch.nodeCount());
        ChQuery query = new ChQuery(ch);
        long start = System.nanoTime();
        Route route = query.route(from, to);
        double ms = (System.nanoTime() - start) / 1e6;
        if (!route.found()) {
            out.println("no route");
            return;
        }
        out.printf(Locale.ROOT, "travel time %.1f s over %d road segments%n",
                route.distance() / 10.0, route.path().length - 1);
        out.printf(Locale.ROOT, "settled %d of %,d nodes in %.2f ms (cold JVM)%n",
                route.settled(), ch.nodeCount(), ms);
        StringBuilder path = new StringBuilder();
        int[] p = route.path();
        for (int i = 0; i < p.length; i++) {
            if (p.length > 12 && i == 6) {
                path.append(" ...");
                i = p.length - 6;
            }
            path.append(i == 0 ? "" : " ").append(p[i]);
        }
        out.println("path: " + path);
    }

    private static void visualize(Map<String, String> o, PrintStream out) throws IOException {
        allow(o, "out", "width", "height", "seed");
        Path file = Path.of(required(o, "out"));
        Graph g = network(o, 80);
        // Query between points near opposite corners of the map.
        int from = nearest(g, 0.12, 0.2);
        int to = nearest(g, 0.88, 0.8);
        Dijkstra dijkstra = new Dijkstra(g);
        Route slow = dijkstra.route(from, to);
        ChQuery query = new ChQuery(Contractor.build(g));
        Route fast = query.route(from, to);
        String svg = SvgRenderer.render(g,
                new SvgRenderer.Panel("Dijkstra: " + slow.settled() + " nodes settled",
                        dijkstra.lastSearchSpace(), slow.path()),
                new SvgRenderer.Panel("Contraction hierarchy: " + fast.settled() + " nodes settled",
                        query.lastSearchSpace(), fast.path()));
        Files.writeString(file, svg);
        out.printf("wrote %s (Dijkstra settled %d, CH settled %d)%n",
                file, slow.settled(), fast.settled());
    }

    private static void bench(Map<String, String> o, PrintStream out) {
        allow(o, "width", "height", "seed", "queries");
        int queries = integer(o, "queries", 1000);
        if (queries < 1) {
            throw new IllegalArgumentException("--queries must be positive");
        }
        Benchmark.run(network(o, 200), queries, integer(o, "seed", 1), out);
    }

    private static int nearest(Graph g, double fx, double fy) {
        double maxX = 0;
        double maxY = 0;
        for (int v = 0; v < g.nodeCount(); v++) {
            maxX = Math.max(maxX, g.x(v));
            maxY = Math.max(maxY, g.y(v));
        }
        int best = 0;
        for (int v = 1; v < g.nodeCount(); v++) {
            if (Math.hypot(g.x(v) - fx * maxX, g.y(v) - fy * maxY)
                    < Math.hypot(g.x(best) - fx * maxX, g.y(best) - fy * maxY)) {
                best = v;
            }
        }
        return best;
    }

    private static Graph network(Map<String, String> o, int size) {
        return RoadNetworkGenerator.generate(
                integer(o, "width", size), integer(o, "height", size), integer(o, "seed", 1));
    }

    private static Graph load(String name) throws IOException {
        try (Reader gr = Files.newBufferedReader(Path.of(name + ".gr"));
             Reader co = Files.newBufferedReader(Path.of(name + ".co"))) {
            return Dimacs.read(gr, co);
        }
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int i = 1; i < args.length; i += 2) {
            if (!args[i].startsWith("--") || i + 1 == args.length) {
                throw new IllegalArgumentException("expected --option value, got " + args[i]);
            }
            options.put(args[i].substring(2), args[i + 1]);
        }
        return options;
    }

    private static void allow(Map<String, String> options, String... names) {
        Set<String> allowed = Set.of(names);
        for (String key : options.keySet()) {
            if (!allowed.contains(key)) {
                throw new IllegalArgumentException("unknown option --" + key);
            }
        }
    }

    private static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null) {
            throw new IllegalArgumentException("missing --" + name);
        }
        return value;
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("--" + name + " expects an integer, got " + value);
        }
    }

    private static int node(Map<String, String> options, String name, int nodes) {
        required(options, name);
        int id = integer(options, name, 0);
        if (id < 0 || id >= nodes) {
            throw new IllegalArgumentException("--" + name + " must be in [0, " + nodes + ")");
        }
        return id;
    }
}
