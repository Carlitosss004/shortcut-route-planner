package dev.shortcut.search;

/**
 * Answer to a point-to-point query.
 *
 * @param distance total weight, or {@link #UNREACHABLE}
 * @param path     node ids from source to target; empty when unreachable
 * @param settled  number of nodes removed from the priority queue(s)
 */
public record Route(long distance, int[] path, int settled) {
    public static final long UNREACHABLE = Long.MAX_VALUE;

    public boolean found() {
        return distance != UNREACHABLE;
    }

    public static Route none(int settled) {
        return new Route(UNREACHABLE, new int[0], settled);
    }
}
