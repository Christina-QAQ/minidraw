package minidraw.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * 撤销 / 重做历史管理器，内部用两个栈实现。
 *
 * <ul>
 *   <li>撤销栈 {@code undoStack}：保存已经执行、还可以撤销的操作；</li>
 *   <li>重做栈 {@code redoStack}：保存已经撤销、还可以重做的操作。</li>
 * </ul>
 *
 * <p>规则：执行新操作时清空重做栈；撤销时把操作从撤销栈弹出，
 * 执行它的 undo 方法后压入重做栈；重做过程相反。</p>
 */
public class HistoryManager {

    private final Deque<EditAction> undoStack = new ArrayDeque<EditAction>();
    private final Deque<EditAction> redoStack = new ArrayDeque<EditAction>();
    private final List<Runnable> listeners = new ArrayList<Runnable>();

    /** 记录一个刚刚执行完成的新操作。 */
    public void push(EditAction action) {
        if (action == null) {
            throw new IllegalArgumentException("历史动作不能为空");
        }
        undoStack.push(action);
        redoStack.clear();
        fireChanged();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    /**
     * 撤销上一步操作。
     *
     * @return 被撤销的操作；没有可撤销内容时返回 null
     */
    public EditAction undo() {
        if (undoStack.isEmpty()) {
            return null;
        }
        EditAction action = undoStack.pop();
        action.undo();
        redoStack.push(action);
        fireChanged();
        return action;
    }

    /**
     * 重做上一步被撤销的操作。
     *
     * @return 被重做的操作；没有可重做内容时返回 null
     */
    public EditAction redo() {
        if (redoStack.isEmpty()) {
            return null;
        }
        EditAction action = redoStack.pop();
        action.redo();
        undoStack.push(action);
        fireChanged();
        return action;
    }

    /** 清空全部历史记录。 */
    public void clear() {
        if (undoStack.isEmpty() && redoStack.isEmpty()) {
            return;
        }
        undoStack.clear();
        redoStack.clear();
        fireChanged();
    }

    /** 可撤销的操作数量。 */
    public int getUndoCount() {
        return undoStack.size();
    }

    /** 可重做的操作数量。 */
    public int getRedoCount() {
        return redoStack.size();
    }

    /** 注册历史变化监听器；传入 null 会被忽略。 */
    public void addChangeListener(Runnable listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    private void fireChanged() {
        for (Runnable listener : new ArrayList<Runnable>(listeners)) {
            listener.run();
        }
    }
}
