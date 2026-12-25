package minidraw.shape;

import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 保存在三维空间中的一笔手绘轨迹或三维几何图形（直线、箭头、矩形、圆角矩形、椭圆、三角形、菱形、五角星）。
 *
 * <p>本类记录的是三维空间归一化世界坐标 {@link Point3D} 序列（以及箭头的翼线子路径、闭合图形填充标记）。
 * 当用户旋转三维观察视角（Yaw / Pitch）时，所有顶点会通过三维旋转矩阵与透视投影实时重新投影，
 * 并与三维函数曲面面片、三维基准平面共同进行画家算法（Painter's Algorithm）深度排序。</p>
 */
public final class Stroke3D {

    private final ToolType toolType;
    private final List<Point3D> points = new ArrayList<Point3D>();
    private final List<List<Point3D>> extraPaths = new ArrayList<List<Point3D>>();
    private final ShapeStyle style;
    private final boolean surfaceSnapped;
    private final boolean closed;

    public Stroke3D(Point3D startPoint, ShapeStyle style, boolean surfaceSnapped) {
        this(ToolType.BRUSH_3D, startPoint, style, surfaceSnapped, false);
    }

    public Stroke3D(ToolType toolType,
                    Point3D startPoint,
                    ShapeStyle style,
                    boolean surfaceSnapped,
                    boolean closed) {
        if (startPoint == null) {
            throw new IllegalArgumentException("三维起点不能为空");
        }
        if (style == null) {
            throw new IllegalArgumentException("画笔样式不能为空");
        }
        this.toolType = toolType == null ? ToolType.BRUSH_3D : toolType;
        this.style = style;
        this.surfaceSnapped = surfaceSnapped;
        this.closed = closed;
        this.points.add(startPoint);
    }

    public Stroke3D(ToolType toolType,
                     List<Point3D> primaryPoints,
                     List<List<Point3D>> extra,
                     ShapeStyle style,
                     boolean surfaceSnapped,
                     boolean closed) {
        if (primaryPoints == null || primaryPoints.isEmpty()) {
            throw new IllegalArgumentException("三维顶点列表不能为空");
        }
        if (style == null) {
            throw new IllegalArgumentException("画笔样式不能为空");
        }
        this.toolType = toolType == null ? ToolType.BRUSH_3D : toolType;
        this.style = style;
        this.surfaceSnapped = surfaceSnapped;
        this.closed = closed;
        this.points.addAll(primaryPoints);
        if (extra != null) {
            for (List<Point3D> sub : extra) {
                if (sub != null && !sub.isEmpty()) {
                    this.extraPaths.add(Collections.unmodifiableList(new ArrayList<Point3D>(sub)));
                }
            }
        }
    }

    /** 追加一个三维轨迹点（距离过近的重复点自动忽略）。 */
    public void addPoint(Point3D point) {
        if (point == null) {
            return;
        }
        if (!points.isEmpty()) {
            Point3D last = points.get(points.size() - 1);
            if (last.distanceTo(point) < 0.0035) {
                return;
            }
        }
        points.add(point);
    }

    /** 创建该三维图形所使用的工具类型。 */
    public ToolType getToolType() {
        return toolType;
    }

    /** 返回主路径的三维轨迹点只读列表。 */
    public List<Point3D> getPoints() {
        return Collections.unmodifiableList(points);
    }

    /** 返回附加的三维子路径（例如三维箭头的两侧翼线）。 */
    public List<List<Point3D>> getExtraPaths() {
        return Collections.unmodifiableList(extraPaths);
    }

    /** 主路径轨迹点数量。 */
    public int getPointCount() {
        return points.size();
    }

    /** 笔迹样式（颜色、线宽、线型、是否填充）。 */
    public ShapeStyle getStyle() {
        return style;
    }

    /** 该笔迹是否吸附在三维函数曲面上。 */
    public boolean isSurfaceSnapped() {
        return surfaceSnapped;
    }

    /** 是否为闭合三维几何图形（如三维矩形、椭圆、三角形、菱形、五角星）。 */
    public boolean isClosed() {
        return closed;
    }

    /**
     * 根据二维画布上的起止拖拽坐标 {@code (x1,y1) -> (x2,y2)}，将直线、箭头、矩形、圆角矩形、
     * 椭圆、三角形、菱形、五角星投射并构建为真正的三维空间图形对象 {@link Stroke3D}。
     */
    public static Stroke3D createGeometry3D(ToolType tool,
                                            int x1, int y1,
                                            int x2, int y2,
                                            ShapeStyle style,
                                            Brush3DMode mode,
                                            double planeDepth,
                                            Function3DShape target) {
        boolean snapped = (mode == Brush3DMode.SURFACE_SNAP)
                && (target.getConfig().getColorMode() != Function3DConfig.ColorMode.SPACE_ONLY);

        switch (tool) {
            case LINE: {
                List<Point3D> linePts = sampleScreenSegment3D(
                        x1, y1, x2, y2, 28, mode, planeDepth, target, snapped);
                return new Stroke3D(ToolType.LINE, linePts, null, style, snapped, false);
            }
            case ARROW: {
                List<Point3D> shaftPts = sampleScreenSegment3D(
                        x1, y1, x2, y2, 28, mode, planeDepth, target, snapped);
                List<List<Point3D>> wings = new ArrayList<List<Point3D>>();
                double dx = x2 - x1;
                double dy = y2 - y1;
                double len = Math.hypot(dx, dy);
                if (len >= 3.0) {
                    double angle = Math.atan2(dy, dx);
                    double headLen = Math.max(13.0, style.getStrokeWidth() * 3.8);
                    double spread = Math.toRadians(28.0);
                    int wx1 = (int) Math.round(x2 - headLen * Math.cos(angle - spread));
                    int wy1 = (int) Math.round(y2 - headLen * Math.sin(angle - spread));
                    int wx2 = (int) Math.round(x2 - headLen * Math.cos(angle + spread));
                    int wy2 = (int) Math.round(y2 - headLen * Math.sin(angle + spread));

                    Point3D tipPt = shaftPts.get(shaftPts.size() - 1);
                    Double tipDepthHint = Double.valueOf(tipPt.getCamDepthHint());
                    List<Point3D> wing1 = sampleScreenSegmentWithHint3D(
                            wx1, wy1, x2, y2, 8, mode, planeDepth, target, snapped, tipDepthHint);
                    List<Point3D> wing2 = sampleScreenSegmentWithHint3D(
                            x2, y2, wx2, wy2, 8, mode, planeDepth, target, snapped, tipDepthHint);
                    List<Point3D> combinedWing = new ArrayList<Point3D>(wing1.size() + wing2.size());
                    combinedWing.addAll(wing1);
                    for (int i = 1; i < wing2.size(); i++) {
                        combinedWing.add(wing2.get(i));
                    }
                    wings.add(combinedWing);
                }
                return new Stroke3D(ToolType.ARROW, shaftPts, wings, style, snapped, false);
            }
            case RECTANGLE: {
                int left = Math.min(x1, x2);
                int right = Math.max(x1, x2);
                int top = Math.min(y1, y2);
                int bottom = Math.max(y1, y2);
                int[][] corners = {
                        {left, top}, {right, top}, {right, bottom}, {left, bottom}
                };
                List<Point3D> poly = samplePolygonEdges3D(corners, 12, mode, planeDepth, target, snapped);
                return new Stroke3D(ToolType.RECTANGLE, poly, null, style, snapped, true);
            }
            case ROUNDED_RECTANGLE: {
                int left = Math.min(x1, x2);
                int top = Math.min(y1, y2);
                int w = Math.max(2, Math.abs(x2 - x1));
                int h = Math.max(2, Math.abs(y2 - y1));
                RoundRectangle2D.Double rr = new RoundRectangle2D.Double(left, top, w, h, 16, 16);
                Path2D.Double path = new Path2D.Double(rr);
                List<Point3D> poly = samplePath2DTo3D(path, mode, planeDepth, target);
                return new Stroke3D(ToolType.ROUNDED_RECTANGLE, poly, null, style, snapped, true);
            }
            case ELLIPSE: {
                double cx = (x1 + x2) * 0.5;
                double cy = (y1 + y2) * 0.5;
                double rx = Math.abs(x2 - x1) * 0.5;
                double ry = Math.abs(y2 - y1) * 0.5;
                int steps = 56;
                List<Point3D> pts = new ArrayList<Point3D>(steps + 1);
                Double hint = null;
                for (int i = 0; i <= steps; i++) {
                    double theta = 2.0 * Math.PI * i / (double) steps;
                    int sx = (int) Math.round(cx + rx * Math.cos(theta));
                    int sy = (int) Math.round(cy + ry * Math.sin(theta));
                    Point3D p = target.screenToPoint3D(sx, sy, mode, planeDepth, hint);
                    hint = Double.valueOf(p.getCamDepthHint());
                    pts.add(p);
                }
                return new Stroke3D(ToolType.ELLIPSE, pts, null, style, snapped, true);
            }
            case TRIANGLE: {
                int left = Math.min(x1, x2);
                int right = Math.max(x1, x2);
                int top = Math.min(y1, y2);
                int bottom = Math.max(y1, y2);
                int midX = (left + right) / 2;
                int[][] corners = {
                        {midX, top}, {right, bottom}, {left, bottom}
                };
                List<Point3D> poly = samplePolygonEdges3D(corners, 14, mode, planeDepth, target, snapped);
                return new Stroke3D(ToolType.TRIANGLE, poly, null, style, snapped, true);
            }
            case DIAMOND: {
                int left = Math.min(x1, x2);
                int right = Math.max(x1, x2);
                int top = Math.min(y1, y2);
                int bottom = Math.max(y1, y2);
                int midX = (left + right) / 2;
                int midY = (top + bottom) / 2;
                int[][] corners = {
                        {midX, top}, {right, midY}, {midX, bottom}, {left, midY}
                };
                List<Point3D> poly = samplePolygonEdges3D(corners, 12, mode, planeDepth, target, snapped);
                return new Stroke3D(ToolType.DIAMOND, poly, null, style, snapped, true);
            }
            case STAR: {
                int left = Math.min(x1, x2);
                int top = Math.min(y1, y2);
                int w = Math.abs(x2 - x1);
                int h = Math.abs(y2 - y1);
                double cx = left + w * 0.5;
                double cy = top + h * 0.5;
                double outer = Math.min(w, h) * 0.5;
                double inner = outer * 0.42;
                int[][] corners = new int[10][2];
                for (int i = 0; i < 10; i++) {
                    double r = (i % 2 == 0) ? outer : inner;
                    double angle = -Math.PI / 2.0 + i * Math.PI / 5.0;
                    corners[i][0] = (int) Math.round(cx + r * Math.cos(angle));
                    corners[i][1] = (int) Math.round(cy + r * Math.sin(angle));
                }
                List<Point3D> poly = samplePolygonEdges3D(corners, 6, mode, planeDepth, target, snapped);
                return new Stroke3D(ToolType.STAR, poly, null, style, snapped, true);
            }
            default: {
                Point3D p0 = target.screenToPoint3D(x1, y1, mode, planeDepth, null);
                Point3D p1 = target.screenToPoint3D(x2, y2, mode, planeDepth,
                        Double.valueOf(p0.getCamDepthHint()));
                List<Point3D> list = new ArrayList<Point3D>(2);
                list.add(p0);
                list.add(p1);
                return new Stroke3D(tool, list, null, style, snapped, false);
            }
        }
    }

    private static List<Point3D> sampleScreenSegment3D(int x1, int y1, int x2, int y2,
                                                       int steps,
                                                       Brush3DMode mode,
                                                       double planeDepth,
                                                       Function3DShape target,
                                                       boolean snapped) {
        return sampleScreenSegmentWithHint3D(x1, y1, x2, y2, steps, mode, planeDepth, target, snapped, null);
    }

    private static List<Point3D> sampleScreenSegmentWithHint3D(int x1, int y1, int x2, int y2,
                                                               int steps,
                                                               Brush3DMode mode,
                                                               double planeDepth,
                                                               Function3DShape target,
                                                               boolean snapped,
                                                               Double initialHint) {
        int n = Math.max(2, steps);
        List<Point3D> list = new ArrayList<Point3D>(n + 1);
        if (!snapped) {
            // 在三维平面模式下，起止点之间为严格的三维空间直线段，细分用于参与画家算法深度穿插遮挡
            Point3D pStart = target.screenToPoint3D(x1, y1, mode, planeDepth, initialHint);
            Point3D pEnd = target.screenToPoint3D(x2, y2, mode, planeDepth,
                    Double.valueOf(pStart.getCamDepthHint()));
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n;
                list.add(new Point3D(
                        pStart.getNx() + (pEnd.getNx() - pStart.getNx()) * t,
                        pStart.getNy() + (pEnd.getNy() - pStart.getNy()) * t,
                        pStart.getNz() + (pEnd.getNz() - pStart.getNz()) * t,
                        pStart.getCamDepthHint() + (pEnd.getCamDepthHint() - pStart.getCamDepthHint()) * t));
            }
            return list;
        }
        // 在曲面吸附模式下，逐点投射到三维函数曲面上，形成贴合曲面起伏的三维测地线
        Double hint = initialHint;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            int sx = (int) Math.round(x1 + (x2 - x1) * t);
            int sy = (int) Math.round(y1 + (y2 - y1) * t);
            Point3D p = target.screenToPoint3D(sx, sy, mode, planeDepth, hint);
            hint = Double.valueOf(p.getCamDepthHint());
            list.add(p);
        }
        return list;
    }

    private static List<Point3D> samplePolygonEdges3D(int[][] corners,
                                                      int stepsPerEdge,
                                                      Brush3DMode mode,
                                                      double planeDepth,
                                                      Function3DShape target,
                                                      boolean snapped) {
        List<Point3D> poly = new ArrayList<Point3D>(corners.length * stepsPerEdge + 1);
        Double hint = null;
        for (int i = 0; i < corners.length; i++) {
            int[] a = corners[i];
            int[] b = corners[(i + 1) % corners.length];
            List<Point3D> edge = sampleScreenSegmentWithHint3D(
                    a[0], a[1], b[0], b[1], stepsPerEdge, mode, planeDepth, target, snapped, hint);
            for (int k = 0; k < edge.size() - 1; k++) {
                poly.add(edge.get(k));
            }
            if (!edge.isEmpty()) {
                hint = Double.valueOf(edge.get(edge.size() - 1).getCamDepthHint());
            }
        }
        if (!poly.isEmpty()) {
            poly.add(poly.get(0));
        }
        return poly;
    }

    private static List<Point3D> samplePath2DTo3D(Path2D path,
                                                  Brush3DMode mode,
                                                  double planeDepth,
                                                  Function3DShape target) {
        List<Point3D> pts = new ArrayList<Point3D>();
        PathIterator it = path.getPathIterator(null, 2.5);
        double[] coords = new double[6];
        Double hint = null;
        while (!it.isDone()) {
            int type = it.currentSegment(coords);
            if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) {
                Point3D p = target.screenToPoint3D(
                        (int) Math.round(coords[0]), (int) Math.round(coords[1]),
                        mode, planeDepth, hint);
                hint = Double.valueOf(p.getCamDepthHint());
                pts.add(p);
            }
            it.next();
        }
        if (!pts.isEmpty()) {
            pts.add(pts.get(0));
        }
        return pts;
    }
}
