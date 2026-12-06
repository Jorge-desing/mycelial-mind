package com.alex.mycelialmind.entity.ai.brain.btree;

/**
 * Shared base for cursor-indexed sequential composite Behavior Tree nodes ({@link HiveBtSelector} and
 * {@link HiveBtSequence}).
 */
public abstract class AbstractSequentialBtComposite<T, S extends HiveBtComposite<T, S>> extends HiveBtComposite<T, S> {
    protected int currentChildIndex = 0;

    @Override
    protected void start(T blackboard) {
        this.currentChildIndex = 0;
    }

    @Override
    public void cancel(T blackboard) {
        if (this.currentChildIndex >= 0 && this.currentChildIndex < this.children.size()) {
            this.children.get(this.currentChildIndex).cancel(blackboard);
        }
        this.currentChildIndex = 0;
        super.cancel(blackboard);
    }

    protected final HiveBtStatus advanceSequential(T blackboard, boolean selectorMode) {
        for (int size = this.children.size(); this.currentChildIndex < size; this.currentChildIndex++) {
            HiveBtTask<T> child = this.children.get(this.currentChildIndex);
            if (!child.checkGuard(blackboard)) {
                if (selectorMode) {
                    continue;
                }
                this.currentChildIndex = 0;
                return HiveBtStatus.FAILED;
            }
            HiveBtStatus result = child.step(blackboard);
            if (result == HiveBtStatus.RUNNING) {
                return HiveBtStatus.RUNNING;
            }
            if (selectorMode && result == HiveBtStatus.SUCCEEDED) {
                this.currentChildIndex = 0;
                return HiveBtStatus.SUCCEEDED;
            }
            if (!selectorMode && result != HiveBtStatus.SUCCEEDED) {
                this.currentChildIndex = 0;
                return result;
            }
        }
        this.currentChildIndex = 0;
        return selectorMode ? HiveBtStatus.FAILED : HiveBtStatus.SUCCEEDED;
    }

    @Override
    public void reset() {
        this.currentChildIndex = 0;
        resetChildren();
        super.reset();
    }
}
