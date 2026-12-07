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
    private final List<E> elements;
    private final Reference2IntOpenHashMap<E> indexByElement;
    private final BitSet activeMask = new BitSet();

    public BitMaskedList() {
        this(16);
    }

    public BitMaskedList(int initialCapacity) {
        int cap = Math.max(0, initialCapacity);
        this.elements = new ArrayList<>(cap);
        this.indexByElement = new Reference2IntOpenHashMap<>(cap);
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

    /**
     * Removes {@code element} in O(1) using swap-with-last compaction so active-mask indices
     * remain dense without shifting subsequent elements.
     */
    public boolean remove(Object element) {
        if (element == null) {
            return false;
        }
        int idx = indexByElement.removeInt(element);
        if (idx < 0) {
            return false;
        }
        int lastIdx = elements.size() - 1;
        if (idx != lastIdx) {
            E last = elements.get(lastIdx);
            elements.set(idx, last);
            indexByElement.put(last, idx);
            activeMask.set(idx, activeMask.get(lastIdx));
        }
        elements.remove(lastIdx);
        activeMask.clear(lastIdx);
        return true;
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

    /** Updates the active flag for the registered element at {@code index}. */
    public void setActiveAt(int index, boolean active) {
        Objects.checkIndex(index, elements.size());
        activeMask.set(index, active);
    }

    /** Sets every currently registered element active or inactive in bulk. */
    public void setAllActive(boolean active) {
        if (active) {
            if (!elements.isEmpty()) {
                activeMask.set(0, elements.size());
            }
        } else {
            activeMask.clear();
        }
    }

    /** Returns {@code true} if {@code element} is registered (active or inactive). */
    public boolean contains(Object element) {
        return element != null && indexByElement.containsKey(element);
    }

    /** Returns the registered element at {@code index}. */
    public E get(int index) {
        return elements.get(index);
    }

    /** Returns {@code true} if {@code element} is registered and currently marked active. */
    public boolean isActive(Object element) {
        if (element == null) {
            return false;
        }
        int idx = indexByElement.getInt(element);
        return idx >= 0 && activeMask.get(idx);
    }

    /** Returns {@code true} if the element at {@code index} is currently marked active. */
    public boolean isActiveAt(int index) {
        Objects.checkIndex(index, elements.size());
        return activeMask.get(index);
    }

    /** Returns the next active index at or after {@code fromIndex}, or {@code -1} when exhausted. */
    public int nextActiveIndex(int fromIndex) {
        return fromIndex < 0 ? -1 : activeMask.nextSetBit(fromIndex);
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
