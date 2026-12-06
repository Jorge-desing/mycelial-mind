package com.alex.mycelialmind.entity.ai.brain.btree;

/**
 * Sequential composite: executes children in order until all succeed or one fails.
 */
public final class HiveBtSequence<T> extends AbstractSequentialBtComposite<T, HiveBtSequence<T>> {
    @Override
    protected HiveBtStatus run(T blackboard) {
        return advanceSequential(blackboard, false);
    }
}
