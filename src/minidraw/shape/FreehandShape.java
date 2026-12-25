package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 自由画笔图形：记录鼠标拖动经过的连续轨迹点，用 {@link Path2D} 连成折线。
 *
 * <p>相邻的重复点会被忽略，避免鼠标停住时产生大量无用坐标；
 * 只点击不拖动时会画一个直径等于线宽的圆点，所以「点一下」也能留下笔迹。</p>
 *
 * <p>橡皮擦 {@link EraserShape} 复用本类的轨迹能力，只是工具类型和颜色不同。</p>
 */
public class FreehandShape extends MyShape {

    private final List<Point> points = new ArrayList<Point>();
    private final Path2D.Double path = new Path2D.Double();

    /** 兼容旧代码：颜色 + 线宽。 */
    public FreehandShape(int startX, int startY, Color color, int strokeWidth) {
        this(ToolType.FREEHAND, startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public FreehandShape(int startX, int startY, ShapeStyle style) {
        this(ToolType.FREEHAND, startX, startY, style);
    }

    /** 子类（如橡皮擦）使用的受保护构造方法。 */
    protected FreehandShape(ToolType toolType, int startX, int startY, ShapeStyle style) {
        super(toolType, style);
        addPoint(startX, startY);
    }

    private void addPoint(int x, int y) {
        if (!points.isEmpty()) {
            Point last = points.get(points.size() - 1);
            if (last.x == x && last.y == y) {
                return;
            }
            path.lineTo(x, y);
        } else {
            path.moveTo(x, y);
        }
        points.add(new Point(x, y));
    }

    @Override
    public void extendTo(int x, int y) {
        addPoint(x, y);
    }

    @Override
    public void draw(Graphics2D g) {
        if (points.isEmpty()) {
            return;
        }
        if (points.size() == 1) {
            Point only = points.get(0);
            int diameter = Math.max(1, getStrokeWidth());
            applyStyle(g);
            g.fill(new Ellipse2D.Double(only.x - diameter / 2.0, only.y - diameter / 2.0,
                    diameter, diameter));
            return;
        }
        applyStyle(g);
        g.draw(path);
    }

    @Override
    public Rectangle getBounds() {
        if (points.isEmpty()) {
            return new Rectangle(0, 0, 0, 0);
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (Point point : points) {
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
        }
        return new Rectangle(minX, minY, maxX - minX, maxY - minY);
    }

    @Override
    public void translate(int dx, int dy) {
        for (Point point : points) {
            point.translate(dx, dy);
        }
        rebuildPath();
    }

    private void rebuildPath() {
        path.reset();
        for (int i = 0; i < points.size(); i++) {
            Point point = points.get(i);
            if (i == 0) {
                path.moveTo(point.x, point.y);
            } else {
                path.lineTo(point.x, point.y);
            }
        }
    }

    @Override
    public boolean hitTest(int x, int y, int tolerance) {
        if (points.isEmpty()) {
            return false;
        }
        int effective = Math.max(tolerance, getStrokeWidth() + 3);
        if (points.size() == 1) {
            Point only = points.get(0);
            return Math.hypot(x - only.x, y - only.y) <= effective;
        }
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1);
            Point b = points.get(i);
            if (BoundedShape.distanceToSegment(x, y, a.x, a.y, b.x, b.y) <= effective) {
                return true;
            }
        }
        return false;
    }

    /** 轨迹点数量，单点时等于 1。 */
    public int getPointCount() {
        return points.size();
    }

    /** 返回只读的轨迹点列表（副本，外部修改不影响图形）。 */
    public List<Point> getPoints() {
        return Collections.unmodifiableList(new ArrayList<Point>(points));
    }
}
