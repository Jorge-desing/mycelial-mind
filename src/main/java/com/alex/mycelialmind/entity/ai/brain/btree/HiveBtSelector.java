package com.alex.mycelialmind.entity.ai.brain.btree;

/**
 * Fallback selector composite: tries children sequentially until one succeeds or keeps running.
 */
public final class HiveBtSelector<T> extends AbstractSequentialBtComposite<T, HiveBtSelector<T>> {
    @Override
    protected HiveBtStatus run(T blackboard) {
        return advanceSequential(blackboard, true);
    }
}
