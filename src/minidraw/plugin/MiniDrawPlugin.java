package minidraw.plugin;

/**
 * MiniDraw 插件接口。
 *
 * <p>一个插件只需要提供名称和 {@link #install(MiniDrawContext)} 方法，
 * 在安装时向宿主注册菜单项、叠加层等扩展点即可。插件不直接依赖
 * Swing 主窗口，因此可以单独测试、按需增删。</p>
 *
 * <p>编写示例：</p>
 * <pre>
 * public class HelloPlugin implements MiniDrawPlugin {
 *     public String getName() { return "Hello"; }
 *     public void install(final MiniDrawContext context) {
 *         context.addMenuAction("打个招呼", new Runnable() {
 *             public void run() {
 *                 context.showStatus("你好，MiniDraw！");
 *             }
 *         });
 *     }
 * }
 * </pre>
 */
public interface MiniDrawPlugin {

    /** 插件名称，用于菜单显示和错误提示。 */
    String getName();

    /** 安装插件：向宿主注册菜单动作、叠加层等。 */
    void install(MiniDrawContext context);
}
