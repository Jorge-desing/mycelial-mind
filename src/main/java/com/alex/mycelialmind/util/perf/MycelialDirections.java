package com.alex.mycelialmind.util.perf;

import java.util.List;
import net.minecraft.core.Direction;

/**
 * Precomputed immutable direction views eliminating repetitive {@code Direction.values()}
 * array clones in hot spatial traversal loops.
 */
public final class MycelialDirections {
    private static final Direction[] ALL_ARRAY = Direction.values();

    /** All 6 cardinal and vertical directions in vanilla declaration order. */
    public static final List<Direction> ALL = List.of(ALL_ARRAY);

    /** All 4 horizontal cardinal directions (North, South, West, East). */
    public static final List<Direction> HORIZONTAL =
            List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);

    /** Both vertical directions (Down, Up). */
    public static final List<Direction> VERTICAL = List.of(Direction.DOWN, Direction.UP);

    private MycelialDirections() {}

    /** Returns the number of cached directions (6). */
    public static int count() {
        return ALL_ARRAY.length;
    }

    /** Returns the direction at {@code index} without allocating an array. */
    public static Direction byIndex(int index) {
        return ALL_ARRAY[index];
    }
}
