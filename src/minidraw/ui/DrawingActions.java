package minidraw.ui;

/**
 * 主窗口提供的界面动作集合。
 *
 * <p>工具栏按钮和菜单项都调用这里的动作，由主窗口统一负责
 * 执行操作、更新状态栏提示、弹出文件选择框或错误对话框，
 * 避免同一种操作在两处写出两份提示逻辑。</p>
 */
public interface DrawingActions {

    /** 撤销上一步操作。 */
    void undo();

    /** 重做上一步被撤销的操作。 */
    void redo();

    /** 清空画布。 */
    void clearCanvas();

    /** 把当前画布导出为 PNG 图片。 */
    void savePng();
}
