package minidraw.plugin;

import minidraw.controller.DrawingController;
import minidraw.ui.CanvasOverlay;
import minidraw.ui.CanvasPanel;

/**
 * 插件运行时可访问的宿主能力集合。
 *
 * <p>插件通过这个接口与主程序交互，而不直接依赖 {@code MainFrame}，
 * 这样插件代码可以独立编译，主窗口的实现细节也不会泄漏给插件。
 * 主窗口负责实现本接口。</p>
 */
public interface MiniDrawContext {

    /** 返回绘图控制器，用来读写工具状态、提交图形或操作历史。 */
    DrawingController getController();

    /** 返回画布组件，用来获取画布尺寸、注册叠加层等。 */
    CanvasPanel getCanvasPanel();

    /** 在“插件”菜单中追加一个菜单项，点击时执行给定动作。 */
    void addMenuAction(String name, Runnable action);

    /** 在画布上添加一个叠加层（只影响显示，不会导出到 PNG）。 */
    void addOverlay(CanvasOverlay overlay);

    /** 在状态栏显示一条提示消息。 */
    void showStatus(String message);
}
