package minidraw.model;

/**
 * 可撤销操作的统一接口（命令模式）。
 *
 * <p>每一种会改变画布内容的行为都实现为一种 {@code EditAction}：
 * 绘制图形是 {@link DrawAction}，清空画布是 {@link ClearAction}。
 * 历史记录只保存这个接口，不需要关心具体是哪一种操作。</p>
 */
public interface EditAction {

    /** 撤销本次操作，把画布恢复到操作之前的状态。 */
    void undo();

    /** 重做本次操作，把画布恢复到操作之后的状态。 */
    void redo();

    /** 操作描述，用于状态栏提示，例如「矩形」「清空画布」。 */
    String getDescription();
}
