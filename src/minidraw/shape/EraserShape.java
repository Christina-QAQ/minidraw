package minidraw.shape;

import java.awt.Color;

/**
 * 橡皮擦：本质是白色自由画笔。
 *
 * <p>因为画布背景是白色，用白色轨迹覆盖已有图形就能擦掉内容；
 * 橡皮擦同样是一条图形记录，因此可以撤销、也可以被清空/导出。
 * 构造时会把样式颜色统一改成白色，避免外部传入其他颜色导致「擦不干净」。</p>
 */
public class EraserShape extends FreehandShape {

    /** 兼容旧代码：颜色参数会被忽略，实际始终使用白色。 */
    public EraserShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public EraserShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.ERASER, startX, startY, style.withColor(Color.WHITE));
    }
}
