package dev.shortcut.util;

import java.util.Arrays;

/**
 * A 4-ary min-heap over the integer ids {@code 0..capacity-1} with {@code long} keys and
 * in-place key updates. Ties are broken by id so that every run is deterministic.
 */
public final class IndexedHeap {
    private final int[] heap;
    private final int[] position; // position[id] = index in heap, or -1 when absent
    private final long[] key;
    private int size;

    public IndexedHeap(int capacity) {
        heap = new int[capacity];
        position = new int[capacity];
        key = new long[capacity];
        Arrays.fill(position, -1);
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public boolean contains(int id) {
        return position[id] >= 0;
    }

    /** Smallest key in the heap, or {@link Long#MAX_VALUE} when empty. */
    public long minKey() {
        return size == 0 ? Long.MAX_VALUE : key[heap[0]];
    }

    /** Inserts {@code id}, or moves it (up or down) if it is already present. */
    public void set(int id, long newKey) {
        int at = position[id];
        key[id] = newKey;
        if (at < 0) {
            siftUp(size++, id);
        } else {
            siftUp(at, id);
            siftDown(position[id], id);
        }
    }

    /** Removes and returns the id with the smallest key. */
    public int poll() {
        if (size == 0) {
            throw new IllegalStateException("heap is empty");
        }
        int top = heap[0];
        position[top] = -1;
        int last = heap[--size];
        if (size > 0) {
            siftDown(0, last);
        }
        return top;
    }

    public void clear() {
        for (int i = 0; i < size; i++) {
            position[heap[i]] = -1;
        }
        size = 0;
    }

    private boolean less(int a, int b) {
        return key[a] < key[b] || (key[a] == key[b] && a < b);
    }

    private void siftUp(int at, int id) {
        while (at > 0) {
            int parent = (at - 1) >>> 2;
            if (!less(id, heap[parent])) {
                break;
            }
            heap[at] = heap[parent];
            position[heap[at]] = at;
            at = parent;
        }
        heap[at] = id;
        position[id] = at;
    }

    private void siftDown(int at, int id) {
        while (true) {
            int first = 4 * at + 1;
            if (first >= size) {
                break;
            }
            int best = first;
            for (int c = first + 1, end = Math.min(first + 4, size); c < end; c++) {
                if (less(heap[c], heap[best])) {
                    best = c;
                }
            }
            if (!less(heap[best], id)) {
                break;
            }
            heap[at] = heap[best];
            position[heap[at]] = at;
            at = best;
        }
        heap[at] = id;
        position[id] = at;
    }
}
