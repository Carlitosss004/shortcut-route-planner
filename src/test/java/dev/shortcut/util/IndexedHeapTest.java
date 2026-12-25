package dev.shortcut.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class IndexedHeapTest {
    @Test
    void matchesAReferenceModelUnderRandomOperations() {
        Random r = new Random(7);
        IndexedHeap heap = new IndexedHeap(64);
        Map<Integer, Long> model = new HashMap<>();
        for (int step = 0; step < 50_000; step++) {
            if (r.nextInt(3) > 0 || model.isEmpty()) {
                int id = r.nextInt(64);
                long key = r.nextInt(100);
                heap.set(id, key); // inserts, decreases and increases
                model.put(id, key);
            } else {
                var expected = model.entrySet().stream()
                        .min(Map.Entry.<Integer, Long>comparingByValue()
                                .thenComparing(Map.Entry.comparingByKey()))
                        .orElseThrow();
                assertEquals((long) expected.getValue(), heap.minKey());
                int id = heap.poll();
                assertEquals((int) expected.getKey(), id);
                model.remove(id);
            }
            assertEquals(model.size(), heap.size());
        }
    }

    @Test
    void clearForgetsMembershipAndEmptyPollFails() {
        IndexedHeap heap = new IndexedHeap(4);
        heap.set(2, 5);
        heap.clear();
        assertEquals(false, heap.contains(2));
        assertEquals(Long.MAX_VALUE, heap.minKey());
        assertThrows(IllegalStateException.class, heap::poll);
    }
}
