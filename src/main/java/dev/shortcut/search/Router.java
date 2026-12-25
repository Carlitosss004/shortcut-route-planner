package dev.shortcut.search;

/** A point-to-point shortest path engine. Instances are stateful and not thread safe. */
public interface Router {
    Route route(int source, int target);

    /** Like {@link #route} but skips path reconstruction, returning only the distance. */
    default long distance(int source, int target) {
        return route(source, target).distance();
    }
}
