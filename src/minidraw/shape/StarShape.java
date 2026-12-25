package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;

/**
 * 五角星：在包围盒内绘制一个标准的十顶点星形（5 个外顶点 + 5 个内顶点）。
 *
 * <p>外半径取包围盒宽高中的较小值的一半，内半径取外半径的 0.42 倍，
 * 从正上方（-90°）开始顺时针排列，因此星形始终「尖朝上」。</p>
 */
public class StarShape extends BoundedShape {

    private static final int POINT_COUNT = 5;
    private static final double INNER_RATIO = 0.42;

    /** 兼容旧代码：颜色 + 线宽。 */
    public StarShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public StarShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.STAR, startX, startY, style);
    }

    private Path2D.Double buildPath() {
        Rectangle bounds = getBounds();
        double centerX = bounds.x + bounds.width / 2.0;
        double centerY = bounds.y + bounds.height / 2.0;
        double outerRadius = Math.min(bounds.width, bounds.height) / 2.0;
        double innerRadius = outerRadius * INNER_RATIO;

        Path2D.Double path = new Path2D.Double();
        for (int i = 0; i < POINT_COUNT * 2; i++) {
            double radius = (i % 2 == 0) ? outerRadius : innerRadius;
            double angle = -Math.PI / 2 + i * Math.PI / POINT_COUNT;
            double x = centerX + radius * Math.cos(angle);
            double y = centerY + radius * Math.sin(angle);
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    @Override
    public void draw(Graphics2D g) {
        Path2D.Double path = buildPath();
        if (isFilled()) {
            applyFill(g);
            g.fill(path);
        }
        applyStyle(g);
        g.draw(path);
    }
}
