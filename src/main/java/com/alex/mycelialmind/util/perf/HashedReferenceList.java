package com.alex.mycelialmind.util.perf;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Clean-room ordered reference list paired with a {@link ReferenceOpenHashSet} so membership checks
 * and negative removals run in O(1) while preserving deterministic insertion order for iteration.
 *
 * @param <E> element type compared by reference identity
 */
public final class HashedReferenceList<E> {
    private final List<E> list;
    private final ReferenceOpenHashSet<E> set;

    public HashedReferenceList() {
        this(16);
    }

    public HashedReferenceList(int initialCapacity) {
        int cap = Math.max(0, initialCapacity);
        this.list = new ArrayList<>(cap);
        this.set = new ReferenceOpenHashSet<>(cap);
    }

    /** Appends {@code element} if not already present (by reference identity). */
    public boolean add(E element) {
        Objects.requireNonNull(element, "element");
        if (!set.add(element)) {
            return false;
        }
        list.add(element);
        return true;
    }

    /** Removes {@code element} in O(1) when absent without scanning the backing list. */
    public boolean remove(Object element) {
        if (element == null || !set.remove(element)) {
            return false;
        }
        for (int i = 0, len = list.size(); i < len; i++) {
            if (list.get(i) == element) {
                list.remove(i);
                return true;
            }
        }
        return false;
    }

    /** Returns {@code true} in O(1) if {@code element} is currently tracked. */
    public boolean contains(Object element) {
        return element != null && set.contains(element);
    }

    public int size() {
        return list.size();
    }

    public boolean isEmpty() {
        return list.isEmpty();
    }

    public E get(int index) {
        return list.get(index);
    }

    /** Visits elements in insertion order without iterator allocation. */
    public void forEach(Consumer<? super E> action) {
        Objects.requireNonNull(action, "action");
        for (int i = 0, len = list.size(); i < len; i++) {
            action.accept(list.get(i));
        }
    }

    public void clear() {
        list.clear();
        set.clear();
    }
}
