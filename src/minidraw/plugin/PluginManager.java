package minidraw.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 插件注册表：负责登记插件并在主窗口创建后统一安装。
 *
 * <p>默认内置两个示例插件：随机图形、水印。如果要编写自己的插件，
 * 调用 {@link #register(MiniDrawPlugin)} 注册后即可出现在“插件”菜单中。</p>
 */
public final class PluginManager {

    private final List<MiniDrawPlugin> plugins = new ArrayList<MiniDrawPlugin>();

    /** 注册一个插件；重复注册同一个实例会被忽略。 */
    public void register(MiniDrawPlugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("插件不能为空");
        }
        if (!plugins.contains(plugin)) {
            plugins.add(plugin);
        }
    }

    /** 返回已注册插件的只读视图。 */
    public List<MiniDrawPlugin> getPlugins() {
        return Collections.unmodifiableList(new ArrayList<MiniDrawPlugin>(plugins));
    }

    /** 已注册插件数量。 */
    public int getPluginCount() {
        return plugins.size();
    }

    /**
     * 依次安装所有插件。
     *
     * <p>单个插件安装失败时只打印警告并继续安装其余插件，
     * 避免一个第三方插件导致整个程序无法启动。</p>
     */
    public void installAll(MiniDrawContext context) {
        if (context == null) {
            throw new IllegalArgumentException("插件上下文不能为空");
        }
        for (MiniDrawPlugin plugin : plugins) {
            try {
                plugin.install(context);
            } catch (RuntimeException ex) {
                System.err.println("[MiniDraw] 插件安装失败：" + plugin.getName()
                        + " - " + ex.getMessage());
            }
        }
    }

    /** 创建包含内置示例插件的默认注册表。 */
    public static PluginManager createDefault() {
        PluginManager manager = new PluginManager();
        manager.register(new FunctionPlotPlugin());
        manager.register(new RandomShapesPlugin());
        manager.register(new WatermarkPlugin());
        return manager;
    }
}
