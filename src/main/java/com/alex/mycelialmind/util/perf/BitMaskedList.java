package com.alex.mycelialmind.util.perf;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Clean-room active-subset masked list backed by a dense {@link ArrayList}, O(1) reference index map,
 * and {@link BitSet} active bitmask so iterating only active elements skips inactive entries without
 * copying or scanning dead slots.
 *
 * @param <E> element type compared by reference identity
 */
public final class BitMaskedList<E> {
    private final List<E> elements = new ArrayList<>();
    private final Reference2IntOpenHashMap<E> indexByElement = new Reference2IntOpenHashMap<>();
    private final BitSet activeMask = new BitSet();

    public BitMaskedList() {
        this.indexByElement.defaultReturnValue(-1);
    }

    /** Inserts {@code element} (if absent) or updates its active state. */
    public void add(E element, boolean active) {
        Objects.requireNonNull(element, "element");
        int idx = indexByElement.getInt(element);
        if (idx < 0) {
            idx = elements.size();
            elements.add(element);
            indexByElement.put(element, idx);
        }
        activeMask.set(idx, active);
    }

    /** Updates the active flag for an already registered {@code element}. */
    public boolean setActive(E element, boolean active) {
        if (element == null) {
            return false;
        }
        int idx = indexByElement.getInt(element);
        if (idx < 0) {
            return false;
        }
        activeMask.set(idx, active);
        return true;
    }

    /** Returns {@code true} if {@code element} is registered and currently marked active. */
    public boolean isActive(E element) {
        if (element == null) {
            return false;
        }
        int idx = indexByElement.getInt(element);
        return idx >= 0 && activeMask.get(idx);
    }

    /** Returns the number of currently active elements. */
    public int activeCount() {
        return activeMask.cardinality();
    }

    /** Returns the total number of registered elements (active + inactive). */
    public int totalSize() {
        return elements.size();
    }

    /** Visits every element currently marked active in insertion order without allocating an iterator. */
    public void forEachActive(Consumer<? super E> action) {
        Objects.requireNonNull(action, "action");
        for (int i = activeMask.nextSetBit(0); i >= 0; i = activeMask.nextSetBit(i + 1)) {
            action.accept(elements.get(i));
        }
    }

    /** Removes all elements and clears the active mask. */
    public void clear() {
        elements.clear();
        indexByElement.clear();
        activeMask.clear();
    }
}
