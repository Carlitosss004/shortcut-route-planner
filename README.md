# shortcut: a contraction hierarchies route planner

Dijkstra's algorithm answers "what is the fastest way from A to B?" by exploring nearly
everything closer than B. Route planners can't afford that. **Contraction hierarchies** spend
a few seconds preprocessing the road network once, after which each query touches only a
hundred or so nodes and is still **exact**.

This is a from-scratch Java implementation with no runtime dependencies.

![Nodes explored by Dijkstra vs. a contraction hierarchy for the same route](docs/search-space.svg)

*Same query, same optimal route (red). Blue dots are the nodes each search had to label.*

## What's inside

- **Preprocessing**: node ordering by edge difference, deleted neighbours and level, with lazy
  priority updates and bounded witness searches.
- **Queries**: bidirectional upward search with stall-on-demand, plus shortcut unpacking into
  the real road path.
- **Many-to-many** distance tables (bucket algorithm) and **PHAST** one-to-all sweeps.
- **Baselines** to compare against: Dijkstra, bidirectional Dijkstra and ALT (A\* with landmarks).
- A synthetic road network generator, DIMACS `.gr`/`.co` input and output, a checksummed binary
  index format and an SVG visualiser.

## Build and run

Requires JDK 21+ and Maven.

```bash
mvn package
alias shortcut='java -jar target/shortcut-1.0.0.jar'
shortcut help
```

| command | purpose |
|---|---|
| `generate --out NAME [--width --height --seed]` | write a synthetic city to `NAME.gr` / `NAME.co` |
| `build --map NAME` | contract it into `NAME.ch` |
| `route --map NAME --from ID --to ID` | query the index (node ids are 0-based) |
| `visualize --out FILE.svg` | draw the comparison above |
| `bench [--width --height --seed --queries]` | time every engine and cross-check the answers |

### Example

```
$ shortcut generate --out city
wrote city.gr and city.co: 39,927 nodes, 135,711 arcs
$ shortcut build --map city
contracted 39,927 nodes in 1.95 s, 101,759 shortcuts, 3,250 KiB -> city.ch
$ shortcut route --map city --from 12 --to 39000
travel time 987.2 s over 256 road segments
settled 77 of 39,927 nodes in 1.20 ms (cold JVM)
path: 12 11 10 206 405 604 ... 38995 38996 38997 38998 38999 39000
```

Any graph in [DIMACS challenge 9](http://www.diag.uniroma1.it/challenge9/) format can be used in
place of the synthetic one. I have only run it on generated networks.

## Benchmark

`shortcut bench --width 500 --height 500 --queries 300`, on JDK 25 on a shared CI-class Linux VM.
Timings vary by machine and run.

```
graph: 249,583 nodes, 850,925 arcs
contraction: 13.14 s, 639,533 shortcuts
ALT preprocessing (16 landmarks): 1.67 s

300 random point-to-point queries, path included
engine                        mean ms      settled   speed-up
Dijkstra                       25.681      131,935         1x
Bidirectional Dijkstra         21.007       89,110         1x
ALT                             4.572        5,772         6x
CH without stalling             0.110          275       234x
CH                              0.092          159       278x

200x200 distance table: 140.9 ms with buckets, 782.2 ms pairwise
one-to-all (mean of 20): 6.45 ms PHAST, 51.30 ms Dijkstra
all engines returned identical distances
```

This is a simple `System.nanoTime` harness with a short warm-up, not JMH. Treat it as a
comparison of orders of magnitude.

## Tests

```bash
mvn test
```

The central test builds hierarchies for 150 adversarial random digraphs (zero weights, parallel
arcs, self loops, unreachable pairs) and checks every source/target pair against Dijkstra:
distances from CH queries, PHAST and many-to-many, and that each unpacked path is a real walk of
exactly that length. Other tests cover a crippled witness search (more shortcuts, same answers),
the heap against a reference model, strongly connected components against brute-force
reachability, file-format corruption and the CLI.

## Design notes

**Why it is exact.** Contracting node `v` removes it and adds a shortcut `u→w` unless another
path from `u` to `w`, avoiding `v`, is no longer than `u→v→w`. Distances between the remaining
nodes are therefore unchanged, and every shortest path has an equivalent that first only climbs
in rank and then only descends. A query searches upward from both ends and meets at the top. The
witness search may give up early, because that only costs a redundant shortcut.

**Termination differs from bidirectional Dijkstra.** The two upward searches can't stop when
their minimum keys *sum* to the best distance. Each must run until its own minimum reaches it.

**Unpacking.** Each arc stores the node it bypasses. A shortcut expands into two arcs found in
that node's adjacency, using an explicit stack so that deep nesting can't overflow.

**Memory layout.** The index is immutable compressed sparse row arrays, so query objects (one
per thread) can share it. PHAST renumbers nodes by descending rank, turning one-to-all into a
single forward sweep over the arrays.

**Limitations.** Weights are static: changing traffic means rebuilding (customizable CH solves
this). There are no turn restrictions. Preprocessing is single threaded.

## Layout

```
src/main/java/dev/shortcut/
  graph/   CSR graph, strongly connected components, network generator
  search/  Dijkstra, bidirectional Dijkstra, ALT
  ch/      contraction, queries, many-to-many, PHAST, serialization
  io/      DIMACS
  viz/     SVG renderer
  cli/     command line and benchmark
```

## License

MIT


---
<sub>Part of my daily project series, built autonomously with Ponos and Claude Code.</sub>
