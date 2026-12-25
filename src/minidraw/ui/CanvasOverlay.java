package minidraw.ui;

import java.awt.Graphics2D;

/**
 * 画布叠加层接口：插件可以在图形之上、预览之下绘制额外内容（如水印）。
 *
 * <p>叠加层只影响屏幕显示，导出 PNG 时不会包含，因此适合做辅助提示类内容。
 * 作为函数式接口，也可以直接用 Lambda 表达式注册。</p>
 */
public interface CanvasOverlay {

    /**
     * 绘制叠加内容。
     *
     * @param g      画布画笔
     * @param width  画布当前宽度
     * @param height 画布当前高度
     */
    void paintOverlay(Graphics2D g, int width, int height);
}
