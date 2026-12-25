package minidraw;

import minidraw.ui.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * MiniDraw 简易画图工具的启动入口。
 *
 * <p>程序没有数据库、没有网络依赖，启动后直接显示主窗口。
 * Swing 组件必须在事件分发线程（EDT）中创建和修改，
 * 因此这里用 {@link SwingUtilities#invokeLater(Runnable)} 延迟到 EDT 执行。</p>
 */
public final class MiniDrawApp {

    private MiniDrawApp() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                try {
                    // 优先使用当前操作系统的外观，窗口更接近原生程序
                    minidraw.ui.Studio.theme(false);
                } catch (Exception ignored) {
                    // 系统外观不可用时保持 Swing 默认外观，不影响功能
                }
                new MainFrame().setVisible(true);
            }
        });
    }
}
