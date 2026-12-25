package minidraw.shape;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 三维曲面函数与三维空间自由绘画容器：在矩形包围盒内通过三维透视投影、画家算法（深度排序）
 * 与表面法向量光照模型，同时渲染二元函数 {@code z = f(x, y)} 三维曲面、半透明三维基准平面
 * 以及用户在三维空间中绘制的所有三维图形与笔迹 {@link Stroke3D}。
 *
 * <p>核心特性：</p>
 * <ul>
 *   <li>支持自由画笔、三维画笔、直线、箭头、矩形、圆角矩形、椭圆、三角形、菱形、五角星在三维空间中落笔；</li>
 *   <li>支持「吸附三维曲面」「视角垂直平面」「水平基准面 Z」「竖直基准面 Y」四种三维落笔模式；</li>
 *   <li>半透明蓝色三维基准平面拆分为三维网格子面片，与三维函数曲面共同参与画家算法深度排序，
 *       并实时计算平面与三维函数曲面的三维截面交线（Contour Intersection），实现基准平面自由穿过三维函数图像；</li>
 *   <li>视角垂直平面模式下，滚动鼠标滚轮推拉深度 {@code d} 时，平面沿三维景深导轨前后移动并实时切割三维函数曲面。</li>
 * </ul>
 */
public class Function3DShape extends BoundedShape {

    private static final Color CARD_BORDER = new Color(0xC2CFE0);
    private boolean graphView,grid=true,minor=true;
    public void useGraphView(boolean grid, boolean minor) {
        graphView=true; this.grid=grid; this.minor=minor;
    }
    private static final Color BADGE_BG = new Color(255, 255, 255, 225);

    private static final Color PLANE_QUAD_FILL = new Color(33, 150, 243, 46);
    private static final Color PLANE_QUAD_GRID = new Color(25, 118, 210, 95);
    private static final Color PLANE_FRAME_OUTLINE = new Color(21, 101, 192, 175);
    private static final Color PLANE_RAIL_COLOR = new Color(25, 118, 210, 110);
    private static final Color INTERSECTION_GLOW = new Color(255, 255, 255, 210);
    private static final Color INTERSECTION_CORE = new Color(0, 176, 255);

    private static final double PERSPECTIVE_K = 0.075;

    // 归一化光源方向 L = normalize(-0.45, -0.55, 0.70)
    private static final double LIGHT_X = -0.45175395145262565;
    private static final double LIGHT_Y = -0.552143718442098;
    private static final double LIGHT_Z = 0.7027283689263066;

    private Function3DConfig config;
    private double cachedZMin = -1.0;
    private double cachedZMax = 1.0;

    /** 保存在该三维空间中的所有三维笔迹与三维几何图形。 */
    private final List<Stroke3D> strokes3D = new ArrayList<Stroke3D>();

    /** 正在拖动绘制中的三维预览图形（未松开鼠标前）。 */
    private Stroke3D previewStroke3D;

    /** 三维落笔悬停光标与三维工作基准面状态。 */
    private Point3D hoverCursor3D;
    private Brush3DMode activeBrushMode = Brush3DMode.SURFACE_SNAP;
    private double workingPlaneDepth = 0.0;
    private boolean showWorkingPlaneGuide;
    private boolean showAxisTicksOverlay = true;
    private boolean showCursorCoordinatesOverlay = true;

    public Function3DShape(int startX, int startY, ShapeStyle style) {
        this(startX, startY, style, Function3DConfig.defaultConfig());
    }

    public Function3DShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth), Function3DConfig.defaultConfig());
    }

    public Function3DShape(int startX, int startY, ShapeStyle style, Function3DConfig config) {
        super(ToolType.FUNCTION_3D, startX, startY, style);
        if (config == null) {
            throw new IllegalArgumentException("三维函数配置不能为空");
        }
        this.config = config;
        refreshCachedZRange();
    }

    public Function3DConfig getConfig() {
        return config;
    }

    public void setConfig(Function3DConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("三维函数配置不能为空");
        }
        boolean exprChanged = (graphView && this.config.getCompiled()!=config.getCompiled())
                || !this.config.getExpression().equals(config.getExpression())
                || this.config.getMinX() != config.getMinX()
                || this.config.getMaxX() != config.getMaxX()
                || this.config.getMinY() != config.getMinY()
                || this.config.getMaxY() != config.getMaxY()
                || this.config.isAutoZRange() != config.isAutoZRange()
                || this.config.getMinZ() != config.getMinZ()
                || this.config.getMaxZ() != config.getMaxZ();
        this.config = config;
        if (exprChanged) {
            samples = null;
            refreshCachedZRange();
        }
    }

    /** 将归一化横坐标 nx ∈ [-1, 1] 转换为真实数学横坐标 x ∈ [minX, maxX]。 */
    public double toWorldX(double nx) {
        return config.getMinX() + (nx + 1.0) * 0.5 * (config.getMaxX() - config.getMinX());
    }

    /** 将归一化纵坐标 ny ∈ [-1, 1] 转换为真实数学纵坐标 y ∈ [minY, maxY]。 */
    public double toWorldY(double ny) {
        return config.getMinY() + (ny + 1.0) * 0.5 * (config.getMaxY() - config.getMinY());
    }

    /** 将归一化高度 nz ∈ [-0.82, 0.82] 转换为真实数学高度 z ∈ [zMin, zMax]。 */
    public double toWorldZ(double nz) {
        return cachedZMin + ((nz + 0.82) / 1.64) * (cachedZMax - cachedZMin);
    }

    /** 当前生效的 Z 轴下界。 */
    public double getEffectiveZMin() {
        return cachedZMin;
    }

    /** 当前生效的 Z 轴上界。 */
    public double getEffectiveZMax() {
        return cachedZMax;
    }

    /** 设置是否在画布上显示 X/Y/Z 轴范围与刻度。 */
    public void setShowAxisTicksOverlay(boolean showAxisTicksOverlay) {
        this.showAxisTicksOverlay = showAxisTicksOverlay;
    }

    public boolean isShowAxisTicksOverlay() {
        return showAxisTicksOverlay;
    }

    /** 设置是否在画布上显示光标所在三维点的实时坐标。 */
    public void setShowCursorCoordinatesOverlay(boolean showCursorCoordinatesOverlay) {
        this.showCursorCoordinatesOverlay = showCursorCoordinatesOverlay;
    }

    public boolean isShowCursorCoordinatesOverlay() {
        return showCursorCoordinatesOverlay;
    }

    /** 旋转三维观察视角（单位：度）。 */
    public void rotateAngles(double deltaYaw, double deltaPitch) {
        this.config = config.withAngles(
                config.getYawDegrees() + deltaYaw,
                config.getPitchDegrees() + deltaPitch);
    }

    // ---------- 三维空间图形与手绘笔迹管理 ----------

    public void addStroke3D(Stroke3D stroke) {
        if (stroke == null) {
            throw new IllegalArgumentException("三维笔迹不能为空");
        }
        if (!strokes3D.contains(stroke)) {
            strokes3D.add(stroke);
        }
    }

    public boolean removeStroke3D(Stroke3D stroke) {
        return strokes3D.remove(stroke);
    }

    public void clearStrokes3D() {
        strokes3D.clear();
    }

    public List<Stroke3D> getStrokes3D() {
        return Collections.unmodifiableList(strokes3D);
    }

    public int getStroke3DCount() {
        return strokes3D.size();
    }

    public void setPreviewStroke3D(Stroke3D previewStroke3D) {
        this.previewStroke3D = previewStroke3D;
    }

    public Stroke3D getPreviewStroke3D() {
        return previewStroke3D;
    }

    /** 更新三维画笔/工具的悬停光标与三维工作平面状态。 */
    public void setHoverCursor3D(Point3D hoverCursor3D,
                                 Brush3DMode mode,
                                 double planeDepth,
                                 boolean showGuide) {
        this.hoverCursor3D = hoverCursor3D;
        if (mode != null) {
            this.activeBrushMode = mode;
        }
        this.workingPlaneDepth = Math.max(-0.85, Math.min(0.85, planeDepth));
        this.showWorkingPlaneGuide = showGuide;
    }

    /** 同步当前控制器的三维落笔模式与基准面深度（即使鼠标未悬停也能实时显示平面移动）。 */
    public void syncPlaneState(Brush3DMode mode, double planeDepth) {
        if (mode != null) {
            this.activeBrushMode = mode;
        }
        this.workingPlaneDepth = Math.max(-0.85, Math.min(0.85, planeDepth));
        this.showWorkingPlaneGuide = (this.activeBrushMode != Brush3DMode.SURFACE_SNAP);
    }

    public Brush3DMode getActiveBrushMode() {
        return activeBrushMode;
    }

    public double getWorkingPlaneDepth() {
        return workingPlaneDepth;
    }

    // ---------- 屏幕 2D 坐标 -> 三维世界坐标逆投影与曲面射线求交 ----------

    public Point3D screenToPoint3D(int sx, int sy,
                                   Brush3DMode mode,
                                   double planeDepth,
                                   Double prevCamDepthHint) {
        Rectangle bounds = getBounds();
        double cx = bounds.x + bounds.width * 0.5;
        double cy = bounds.y + bounds.height * 0.48;
        double scale = Math.max(10.0, Math.min(bounds.width * 0.28, bounds.height * 0.29));

        double u = (sx - cx) / (scale * aspect(bounds));
        double v = (cy - sy) / scale;

        double yawRad = Math.toRadians(-config.getYawDegrees());
        double pitchRad = Math.toRadians(-config.getPitchDegrees());
        double cosYaw = Math.cos(yawRad);
        double sinYaw = Math.sin(yawRad);
        double cosPitch = Math.cos(pitchRad);
        double sinPitch = Math.sin(pitchRad);

        Brush3DMode effectiveMode = mode == null ? Brush3DMode.SURFACE_SNAP : mode;
        if (effectiveMode == Brush3DMode.SURFACE_SNAP
                && config.getColorMode() == Function3DConfig.ColorMode.SPACE_ONLY) {
            effectiveMode = Brush3DMode.VIEW_PLANE;
        }

        double clampedPlane = Math.max(-0.85, Math.min(0.85, planeDepth));

        if (effectiveMode == Brush3DMode.SURFACE_SNAP) {
            Point3D hit = intersectRayWithSurface(u, v, cosYaw, sinYaw, cosPitch, sinPitch,
                    prevCamDepthHint,false);
            if (hit != null) {
                return hit;
            }
            double fallbackDepth = prevCamDepthHint != null ? prevCamDepthHint.doubleValue() : clampedPlane;
            return unprojectAtCamDepth(u, v, fallbackDepth, cosYaw, sinYaw, cosPitch, sinPitch);
        }

        if (effectiveMode == Brush3DMode.HORIZONTAL_Z) {
            double targetZ = clampedPlane;
            double denom = PERSPECTIVE_K * v * cosPitch + sinPitch;
            double d = Math.abs(denom) > 0.08 ? (targetZ - v * cosPitch) / denom : clampedPlane;
            d = Math.max(-1.25, Math.min(1.25, d));
            Point3D p = unprojectAtCamDepth(u, v, d, cosYaw, sinYaw, cosPitch, sinPitch);
            return new Point3D(
                    Math.max(-1.15, Math.min(1.15, p.getNx())),
                    Math.max(-1.15, Math.min(1.15, p.getNy())),
                    targetZ, d);
        }

        if (effectiveMode == Brush3DMode.VERTICAL_Y) {
            double targetY = clampedPlane;
            double a0 = -u * sinYaw - v * cosYaw * sinPitch;
            double slope = PERSPECTIVE_K * a0 + cosYaw * cosPitch;
            double d = Math.abs(slope) > 0.08 ? (targetY - a0) / slope : clampedPlane;
            d = Math.max(-1.25, Math.min(1.25, d));
            Point3D p = unprojectAtCamDepth(u, v, d, cosYaw, sinYaw, cosPitch, sinPitch);
            return new Point3D(
                    Math.max(-1.15, Math.min(1.15, p.getNx())),
                    targetY,
                    Math.max(-1.05, Math.min(1.05, p.getNz())), d);
        }

        // VIEW_PLANE：正对当前水平观察角 Yaw、竖直立在三维底面上的视角垂直平面 (y1 = nx*sinYaw + ny*cosYaw = d)
        // 由 y1 = Z_cam*cosPitch - Y_cam*sinPitch = d 及 Y_cam = v*(1 + k*Z_cam) 精确解出 Z_cam
        double denom = cosPitch - PERSPECTIVE_K * v * sinPitch;
        double d = Math.abs(denom) > 0.08
                ? (clampedPlane + v * sinPitch) / denom
                : clampedPlane;
        d = Math.max(-1.35, Math.min(1.35, d));
        Point3D pt = unprojectAtCamDepth(u, v, d, cosYaw, sinYaw, cosPitch, sinPitch);
        return new Point3D(
                Math.max(-1.15, Math.min(1.15, pt.getNx())),
                Math.max(-1.15, Math.min(1.15, pt.getNy())),
                Math.max(-1.05, Math.min(1.05, pt.getNz())), d);
    }

    private static Point3D unprojectAtCamDepth(double u, double v, double camDepth,
                                               double cosYaw, double sinYaw,
                                               double cosPitch, double sinPitch) {
        double factor = 1.0 + PERSPECTIVE_K * camDepth;
        double camX = u * factor;
        double camY = v * factor;

        double nx = camX * cosYaw - camY * sinYaw * sinPitch + camDepth * sinYaw * cosPitch;
        double ny = -camX * sinYaw - camY * cosYaw * sinPitch + camDepth * cosYaw * cosPitch;
        double nz = camY * cosPitch + camDepth * sinPitch;
        return new Point3D(nx, ny, nz, camDepth);
    }

    /** Unlike a brush, the graph probe must never fall back to an arbitrary depth. */
    public double[] surfaceCoordinates(int sx,int sy) {
        if(config.getColorMode()==Function3DConfig.ColorMode.SPACE_ONLY)return null;
        Rectangle b=getBounds();
        double scale=Math.min(b.width*.28,b.height*.29);
        if(scale<=0||!b.contains(sx,sy))return null;
        double u=(sx-b.getCenterX())/(scale*aspect(b)),v=(b.y+b.height*.48-sy)/scale;
        double yaw=Math.toRadians(-config.getYawDegrees()),pitch=Math.toRadians(-config.getPitchDegrees());
        Point3D p=intersectRayWithSurface(u,v,Math.cos(yaw),Math.sin(yaw),Math.cos(pitch),Math.sin(pitch),null,true);
        if(p==null)return null;
        double x=toWorldX(p.getNx()),y=toWorldY(p.getNy()),z=config.getCompiled().evaluate(x,y);
        if(!Double.isFinite(z)||z<cachedZMin||z>cachedZMax)return null;
        return new double[]{x,y,z};
    }

    private Point3D intersectRayWithSurface(double u, double v,
                                            double cosYaw, double sinYaw,
                                            double cosPitch, double sinPitch,
                                            Double prevCamDepthHint,boolean probe) {
        final int steps = probe?110:76;
        final double dMin = probe?-1.68:-1.45;
        final double dMax = -dMin;

        double prevD = 0.0;
        double prevDiff = Double.NaN;
        boolean hasPrev = false;

        Point3D bestRoot = null;
        double bestRootScore = Double.POSITIVE_INFINITY;

        double closestD = 0.0;
        double closestAbsDiff = Double.POSITIVE_INFINITY;

        for (int i = 0; i <= steps; i++) {
            double d = dMin + (dMax - dMin) * i / (double) steps;
            Point3D pt = unprojectAtCamDepth(u, v, d, cosYaw, sinYaw, cosPitch, sinPitch);
            if (Math.abs(pt.getNx()) > (probe?1:1.05) || Math.abs(pt.getNy()) > (probe?1:1.05)) {
                hasPrev = false;
                continue;
            }
            double surfNz = evaluateNormalizedSurfaceZ(pt.getNx(), pt.getNy());
            if (Double.isNaN(surfNz)) {
                hasPrev = false;
                continue;
            }
            double diff = pt.getNz() - surfNz;
            double absDiff = Math.abs(diff);
            if (absDiff < closestAbsDiff) {
                closestAbsDiff = absDiff;
                closestD = d;
            }

            if (hasPrev && ((prevDiff <= 0.0 && diff >= 0.0) || (prevDiff >= 0.0 && diff <= 0.0))) {
                double lo = prevD;
                double hi = d;
                double fLo = prevDiff;
                double mid = 0.5 * (lo + hi);
                for (int b = 0; b < (probe?17:7); b++) {
                    mid = 0.5 * (lo + hi);
                    Point3D mp = unprojectAtCamDepth(u, v, mid, cosYaw, sinYaw, cosPitch, sinPitch);
                    double mSurf = evaluateNormalizedSurfaceZ(mp.getNx(), mp.getNy());
                    if (Double.isNaN(mSurf)) {
                        break;
                    }
                    double fMid = mp.getNz() - mSurf;
                    if ((fLo <= 0.0 && fMid >= 0.0) || (fLo >= 0.0 && fMid <= 0.0)) {
                        hi = mid;
                    } else {
                        lo = mid;
                        fLo = fMid;
                    }
                }
                Point3D hit = unprojectAtCamDepth(u, v, mid, cosYaw, sinYaw, cosPitch, sinPitch);
                double exactNz = evaluateNormalizedSurfaceZ(hit.getNx(), hit.getNy());
                if (!Double.isNaN(exactNz) && (!probe || Math.abs(exactNz-hit.getNz())<.001)) {
                    Point3D candidate = new Point3D(
                            Math.max(-1.0, Math.min(1.0, hit.getNx())),
                            Math.max(-1.0, Math.min(1.0, hit.getNy())),
                            exactNz, mid);
                    double score = (prevCamDepthHint != null)
                            ? Math.abs(mid - prevCamDepthHint.doubleValue())
                            : (mid + 2.0);
                    if (score < bestRootScore) {
                        bestRootScore = score;
                        bestRoot = candidate;
                    }
                }
            }
            prevD = d;
            prevDiff = diff;
            hasPrev = true;
        }

        if (bestRoot != null) {
            return bestRoot;
        }
        if (!probe && closestAbsDiff < 0.22) {
            Point3D near = unprojectAtCamDepth(u, v, closestD, cosYaw, sinYaw, cosPitch, sinPitch);
            double surfNz = evaluateNormalizedSurfaceZ(near.getNx(), near.getNy());
            if (!Double.isNaN(surfNz)) {
                return new Point3D(
                        Math.max(-1.0, Math.min(1.0, near.getNx())),
                        Math.max(-1.0, Math.min(1.0, near.getNy())),
                        surfNz, closestD);
            }
        }
        return null;
    }

    private void refreshCachedZRange() {
        if (!config.isAutoZRange()) {
            this.cachedZMin = config.getMinZ();
            this.cachedZMax = config.getMaxZ();
            return;
        }
        int steps = Math.min(24, config.getGridSteps());
        double zMin = Double.POSITIVE_INFINITY;
        double zMax = Double.NEGATIVE_INFINITY;
        double minX = config.getMinX();
        double maxX = config.getMaxX();
        double minY = config.getMinY();
        double maxY = config.getMaxY();

        for (int i = 0; i <= steps; i++) {
            double x = minX + (maxX - minX) * i / (double) steps;
            for (int j = 0; j <= steps; j++) {
                double y = minY + (maxY - minY) * j / (double) steps;
                double z = config.getCompiled().evaluate(x, y);
                if (!Double.isNaN(z) && !Double.isInfinite(z) && Math.abs(z) < 1e7) {
                    if (z < zMin) {
                        zMin = z;
                    }
                    if (z > zMax) {
                        zMax = z;
                    }
                }
            }
        }
        if (zMin > zMax) {
            zMin = -1.0;
            zMax = 1.0;
        } else if (Math.abs(zMax - zMin) < 1e-6) {
            zMin -= 1.0;
            zMax += 1.0;
        }
        this.cachedZMin = zMin;
        this.cachedZMax = zMax;
    }

    private double evaluateNormalizedSurfaceZ(double nx, double ny) {
        double clampedNx = Math.max(-1.0, Math.min(1.0, nx));
        double clampedNy = Math.max(-1.0, Math.min(1.0, ny));
        double x = config.getMinX() + (clampedNx + 1.0) * 0.5 * (config.getMaxX() - config.getMinX());
        double y = config.getMinY() + (clampedNy + 1.0) * 0.5 * (config.getMaxY() - config.getMinY());
        double z = config.getCompiled().evaluate(x, y);
        if (Double.isNaN(z) || Double.isInfinite(z) || Math.abs(z) >= 1e7) {
            return Double.NaN;
        }
        double zSpan = Math.max(1e-9, cachedZMax - cachedZMin);
        double nz = -0.82 + 1.64 * ((z - cachedZMin) / zSpan);
        return Math.max(-1.1, Math.min(1.1, nz));
    }

    // ---------- 三维渲染管线（曲面 + 半透明三维基准面 + 截面交线 + 三维图形联合深度排序） ----------

    @Override
    public void draw(Graphics2D g) {
        Rectangle bounds = getBounds();
        if (bounds.width < 6 || bounds.height < 6) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // 1. 绘制外框
            if (!graphView && config.isShowAxesBox()) {
                RoundRectangle2D.Double card = new RoundRectangle2D.Double(
                        bounds.x, bounds.y, bounds.width, bounds.height, 10, 10);
                g2.setColor(CARD_BORDER);
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(card);
            }

            double cx = bounds.x + bounds.width * 0.5;
            double cy = bounds.y + bounds.height * 0.48;
            g2.clipRect(bounds.x, bounds.y, bounds.width, bounds.height);
            projectionAspect = aspect(bounds);
            double scale = Math.min(bounds.width * 0.28, bounds.height * 0.29);

            double yawRad = Math.toRadians(-config.getYawDegrees());
            double pitchRad = Math.toRadians(-config.getPitchDegrees());
            double cosYaw = Math.cos(yawRad);
            double sinYaw = Math.sin(yawRad);
            double cosPitch = Math.cos(pitchRad);
            double sinPitch = Math.sin(pitchRad);

            boolean planeActive = showWorkingPlaneGuide && (activeBrushMode != Brush3DMode.SURFACE_SNAP);

            List<RenderElement> elements = new ArrayList<RenderElement>();
            Function3DConfig.ColorMode colorMode = config.getColorMode();

            // 3. 采样并收集三维函数曲面四边面片，同时计算三维基准面与函数曲面的精确截面交线
            if (colorMode != Function3DConfig.ColorMode.SPACE_ONLY) {
                collectSurfaceQuadsAndPlaneIntersections(
                        elements, bounds, cx, cy, scale,
                        cosYaw, sinYaw, cosPitch, sinPitch, planeActive);
            }

            SpatialAxes axes=null;
            if(config.isShowAxesBox()) {
                axes=new SpatialAxes(g2,bounds,(x,y,z,out)->projectPoint(x,y,z,cx,cy,scale,
                        cosYaw,sinYaw,cosPitch,sinPitch,out),config,cachedZMin,cachedZMax,
                        sinYaw,cosYaw,sinPitch,config.isShowTicks()&&showAxisTicksOverlay,grid,minor);
                axes.background();
            }

            // 4. 将半透明蓝色三维基准平面细分为 16x16 三维子面片，放入同一个画家算法深度列表，从而自由穿过 3D 函数图像！
            if (planeActive) {
                collectWorkingPlaneQuads(elements, cx, cy, scale,
                        cosYaw, sinYaw, cosPitch, sinPitch);
            }

            // 5. 收集所有已保存的三维空间图形/笔迹与当前预览图形
            for (int i = 0; i < strokes3D.size(); i++) {
                collectStrokeElements(elements, strokes3D.get(i), cx, cy, scale,
                        cosYaw, sinYaw, cosPitch, sinPitch);
            }
            if (previewStroke3D != null) {
                collectStrokeElements(elements, previewStroke3D, cx, cy, scale,
                        cosYaw, sinYaw, cosPitch, sinPitch);
            }

            // 6. 画家算法（Painter's Algorithm）：将曲面面片、基准平面子面片、截面交线、三维图形按深度从远到近统一排序
            Collections.sort(elements, new Comparator<RenderElement>() {
                @Override
                public int compare(RenderElement a, RenderElement b) {
                    return Double.compare(b.depth, a.depth);
                }
            });

            // 7. 按从远到近顺序统一渲染所有三维元素
            boolean wireframeOnly = (colorMode == Function3DConfig.ColorMode.WIREFRAME) && !isFilled();
            boolean translucentSurface = (colorMode == Function3DConfig.ColorMode.TRANSLUCENT);
            Color baseColor = getColor();
            float meshLineWidth = Math.max(0.65f, Math.min(2.2f, getStrokeWidth() * 0.35f));
            BasicStroke meshStroke = new BasicStroke(meshLineWidth,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
            BasicStroke planeGridStroke = new BasicStroke(0.8f);
            Path2D.Double poly = new Path2D.Double();

            for (int k = 0; k < elements.size(); k++) {
                RenderElement el = elements.get(k);
                switch (el.type) {
                    case SURFACE_QUAD: {
                        poly.reset();
                        poly.moveTo(el.x0, el.y0);
                        poly.lineTo(el.x1, el.y1);
                        poly.lineTo(el.x2, el.y2);
                        poly.lineTo(el.x3, el.y3);
                        poly.closePath();

                        if (wireframeOnly) {
                            g2.setColor(new Color(250, 252, 255, 195));
                            g2.fill(poly);
                            g2.setColor(shadeColor(baseColor, el.light));
                            g2.setStroke(meshStroke);
                            g2.draw(poly);
                        } else {
                            Color surfaceColor;
                            if (colorMode == Function3DConfig.ColorMode.THEME_SHADED) {
                                surfaceColor = shadeColor(baseColor, el.light);
                            } else {
                                surfaceColor = spectrumColor(el.normalizedHeight, el.light);
                            }
                            if (translucentSurface) {
                                g2.setColor(new Color(surfaceColor.getRed(), surfaceColor.getGreen(),
                                        surfaceColor.getBlue(), 125));
                            } else {
                                g2.setColor(surfaceColor);
                            }
                            g2.fill(poly);

                            Color edgeColor = darken(surfaceColor, 0.74);
                            g2.setColor(new Color(edgeColor.getRed(), edgeColor.getGreen(),
                                    edgeColor.getBlue(), translucentSurface ? 95 : 145));
                            g2.setStroke(meshStroke);
                            g2.draw(poly);
                        }
                        break;
                    }
                    case PLANE_QUAD: {
                        poly.reset();
                        poly.moveTo(el.x0, el.y0);
                        poly.lineTo(el.x1, el.y1);
                        poly.lineTo(el.x2, el.y2);
                        poly.lineTo(el.x3, el.y3);
                        poly.closePath();
                        g2.setColor(PLANE_QUAD_FILL);
                        g2.fill(poly);
                        g2.setColor(PLANE_QUAD_GRID);
                        g2.setStroke(planeGridStroke);
                        g2.draw(poly);
                        break;
                    }
                    case INTERSECTION_SEGMENT: {
                        g2.setColor(INTERSECTION_GLOW);
                        g2.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g2.draw(new Line2D.Double(el.x0, el.y0, el.x1, el.y1));
                        g2.setColor(INTERSECTION_CORE);
                        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g2.draw(new Line2D.Double(el.x0, el.y0, el.x1, el.y1));
                        break;
                    }
                    case FILLED_TRIANGLE: {
                        poly.reset();
                        poly.moveTo(el.x0, el.y0);
                        poly.lineTo(el.x1, el.y1);
                        poly.lineTo(el.x2, el.y2);
                        poly.closePath();
                        Color c = el.strokeStyle.getColor();
                        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 85));
                        g2.fill(poly);
                        break;
                    }
                    case STROKE_SEGMENT: {
                        drawStrokeSegment3D(g2, el);
                        break;
                    }
                    default:
                        break;
                }
            }

            if(axes!=null)axes.foreground();

            // 9. 绘制三维基准面外框虚线轮廓与深度角标（保证被山峰挡住的后侧边框也有虚线方位提示）
            if (planeActive) {
                drawWorkingPlaneFrameOverlay(g2, cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch);
            }

            // 9. 绘制三维画笔实时落笔光标与三维点坐标标签
            if (hoverCursor3D != null) {
                drawHoverCursor3D(g2, hoverCursor3D, cx, cy, scale,
                        cosYaw, sinYaw, cosPitch, sinPitch);
            }

            // 10. 绘制左上角公式角标与右上角视角提示
            if (config.isShowFormula() && bounds.width >= 100 && bounds.height >= 55) {
                drawBadges(g2, bounds);
            }
        } finally {
            g2.dispose();
        }
    }

    private double projectionAspect = 1;
    private static double aspect(Rectangle r) {
        return Math.max(1, Math.min(1.65, r.width * 0.86 / Math.max(1,r.height)));
    }

    private double[][] samples;
    private boolean[][] validSamples;

    private void collectSurfaceQuadsAndPlaneIntersections(List<RenderElement> elements,
                                                          Rectangle bounds,
                                                          double cx, double cy, double scale,
                                                          double cosYaw, double sinYaw,
                                                          double cosPitch, double sinPitch,
                                                          boolean planeActive) {
        int steps = config.getGridSteps();
        if (Math.min(bounds.width, bounds.height) < 120) {
            steps = Math.min(steps, 14);
        }
        boolean resample = samples == null || samples.length != steps + 1;
        if (resample) {
            samples = new double[steps + 1][steps + 1];
            validSamples = new boolean[steps + 1][steps + 1];
        }
        double[][] zGrid = samples;
        boolean[][] valid = validSamples;
        double zMin = Double.POSITIVE_INFINITY;
        double zMax = Double.NEGATIVE_INFINITY;

        double minX = config.getMinX();
        double maxX = config.getMaxX();
        double minY = config.getMinY();
        double maxY = config.getMaxY();

        for (int i = 0; i <= steps; i++) {
            double x = minX + (maxX - minX) * i / (double) steps;
            for (int j = 0; j <= steps; j++) {
                double y = minY + (maxY - minY) * j / (double) steps;
                double z = resample ? config.getCompiled().evaluate(x, y)
                        : (valid[i][j] ? zGrid[i][j] : Double.NaN);
                if (!Double.isNaN(z) && !Double.isInfinite(z) && Math.abs(z) < 1e7) {
                    zGrid[i][j] = z;
                    valid[i][j] = true;
                    if (z < zMin) {
                        zMin = z;
                    }
                    if (z > zMax) {
                        zMax = z;
                    }
                }
            }
        }

        if (!config.isAutoZRange()) {
            zMin = config.getMinZ();
            zMax = config.getMaxZ();
        } else if (zMin > zMax) {
            zMin = -1.0;
            zMax = 1.0;
        } else if (Math.abs(zMax - zMin) < 1e-6) {
            zMin -= 1.0;
            zMax += 1.0;
        }
        this.cachedZMin = zMin;
        this.cachedZMax = zMax;
        double zSpan = Math.max(1e-9, zMax - zMin);

        double[][][] normPts = new double[steps + 1][steps + 1][3];
        double[][][] projPts = new double[steps + 1][steps + 1][3];

        for (int i = 0; i <= steps; i++) {
            double nx = -1.0 + 2.0 * i / (double) steps;
            for (int j = 0; j <= steps; j++) {
                if (!valid[i][j]) {
                    continue;
                }
                double ny = -1.0 + 2.0 * j / (double) steps;
                double rawRatio = (zGrid[i][j] - zMin) / zSpan;
                if (!config.isAutoZRange() && (rawRatio < -0.15 || rawRatio > 1.15)) {
                    valid[i][j] = false;
                    continue;
                }
                double clampedRatio = Math.max(-0.08, Math.min(1.08, rawRatio));
                double nz = -0.82 + 1.64 * clampedRatio;
                normPts[i][j][0] = nx;
                normPts[i][j][1] = ny;
                normPts[i][j][2] = nz;
                projectPoint(nx, ny, nz, cx, cy, scale,
                        cosYaw, sinYaw, cosPitch, sinPitch, projPts[i][j]);
            }
        }

        double dPlane = Math.max(-0.85, Math.min(0.85, workingPlaneDepth));

        for (int i = 0; i < steps; i++) {
            for (int j = 0; j < steps; j++) {
                if (!valid[i][j] || !valid[i + 1][j]
                        || !valid[i + 1][j + 1] || !valid[i][j + 1]) {
                    continue;
                }
                double[] p00 = projPts[i][j];
                double[] p10 = projPts[i + 1][j];
                double[] p11 = projPts[i + 1][j + 1];
                double[] p01 = projPts[i][j + 1];

                double avgDepth = (p00[2] + p10[2] + p11[2] + p01[2]) * 0.25;
                double avgHeight = ((zGrid[i][j] + zGrid[i + 1][j]
                        + zGrid[i + 1][j + 1] + zGrid[i][j + 1]) * 0.25 - zMin) / zSpan;

                double[] n00 = normPts[i][j];
                double[] n10 = normPts[i + 1][j];
                double[] n11 = normPts[i + 1][j + 1];
                double[] n01 = normPts[i][j + 1];

                double ux = n10[0] - n00[0];
                double uy = n10[1] - n00[1];
                double uz = n10[2] - n00[2];
                double vx = n01[0] - n00[0];
                double vy = n01[1] - n00[1];
                double vz = n01[2] - n00[2];
                double nx = uy * vz - uz * vy;
                double ny = uz * vx - ux * vz;
                double nz = ux * vy - uy * vx;
                double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
                double light = 0.72;
                if (len > 1e-9) {
                    double dot = Math.abs((nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z) / len);
                    light = 0.42 + 0.58 * dot;
                }

                elements.add(RenderElement.surfaceQuad(
                        p00[0], p00[1],
                        p10[0], p10[1],
                        p11[0], p11[1],
                        p01[0], p01[1],
                        avgDepth, avgHeight, light));

                // 计算该三维曲面面片与当前三维工作基准平面的截面交线（让平面穿过函数曲面时有清晰的高亮截线）
                if (planeActive) {
                    double s00 = signedPlaneDistance(n00, cosYaw, sinYaw, activeBrushMode, dPlane);
                    double s10 = signedPlaneDistance(n10, cosYaw, sinYaw, activeBrushMode, dPlane);
                    double s11 = signedPlaneDistance(n11, cosYaw, sinYaw, activeBrushMode, dPlane);
                    double s01 = signedPlaneDistance(n01, cosYaw, sinYaw, activeBrushMode, dPlane);
                    collectQuadPlaneIntersection(elements,
                            p00, p10, p11, p01,
                            s00, s10, s11, s01);
                }
            }
        }
    }

    private static double signedPlaneDistance(double[] normPt,
                                              double cosYaw, double sinYaw,
                                              Brush3DMode mode, double dPlane) {
        if (mode == Brush3DMode.HORIZONTAL_Z) {
            return normPt[2] - dPlane;
        }
        if (mode == Brush3DMode.VERTICAL_Y) {
            return normPt[1] - dPlane;
        }
        // VIEW_PLANE：正对水平视线方向的垂直平面 y1 = nx*sinYaw + ny*cosYaw = dPlane
        double y1 = normPt[0] * sinYaw + normPt[1] * cosYaw;
        return y1 - dPlane;
    }

    private static void collectQuadPlaneIntersection(List<RenderElement> elements,
                                                     double[] p0, double[] p1,
                                                     double[] p2, double[] p3,
                                                     double s0, double s1,
                                                     double s2, double s3) {
        double[][] pts = {p0, p1, p2, p3};
        double[] s = {s0, s1, s2, s3};
        double[][] hits = new double[4][3];
        int hitCount = 0;

        for (int e = 0; e < 4; e++) {
            int next = (e + 1) & 3;
            double sa = s[e];
            double sb = s[next];
            if ((sa <= 0.0 && sb > 0.0) || (sa > 0.0 && sb <= 0.0)) {
                double denom = sb - sa;
                double t = Math.abs(denom) > 1e-9 ? (-sa / denom) : 0.5;
                t = Math.max(0.0, Math.min(1.0, t));
                double[] pa = pts[e];
                double[] pb = pts[next];
                hits[hitCount][0] = pa[0] + t * (pb[0] - pa[0]);
                hits[hitCount][1] = pa[1] + t * (pb[1] - pa[1]);
                hits[hitCount][2] = pa[2] + t * (pb[2] - pa[2]);
                hitCount++;
            }
        }
        if (hitCount >= 2) {
            double avgDepth = (hits[0][2] + hits[1][2]) * 0.5 - 0.035;
            elements.add(RenderElement.intersectionSegment(
                    hits[0][0], hits[0][1],
                    hits[1][0], hits[1][1],
                    avgDepth));
        }
    }

    /**
     * 将三维基准平面拆分为 14x14 个三维子面片并投影入画家算法深度列表，使平面能够真实穿过三维函数曲面。
     */
    private void collectWorkingPlaneQuads(List<RenderElement> elements,
                                          double cx, double cy, double scale,
                                          double cosYaw, double sinYaw,
                                          double cosPitch, double sinPitch) {
        double d = Math.max(-0.85, Math.min(0.85, workingPlaneDepth));
        int grid = 14;
        double[][][] proj = new double[grid + 1][grid + 1][3];

        for (int i = 0; i <= grid; i++) {
            double u = -1.0 + 2.0 * i / (double) grid;
            for (int j = 0; j <= grid; j++) {
                double v = -1.0 + 2.0 * j / (double) grid;
                if (activeBrushMode == Brush3DMode.HORIZONTAL_Z) {
                    projectPoint(u, v, d, cx, cy, scale,
                            cosYaw, sinYaw, cosPitch, sinPitch, proj[i][j]);
                } else if (activeBrushMode == Brush3DMode.VERTICAL_Y) {
                    double nz = v * 0.82;
                    projectPoint(u, d, nz, cx, cy, scale,
                            cosYaw, sinYaw, cosPitch, sinPitch, proj[i][j]);
                } else {
                    // VIEW_PLANE：正对当前水平观察角 Yaw、竖直立在三维底面上的平面 (x1 = u, y1 = d, nz = v*0.82)
                    double nx = u * cosYaw + d * sinYaw;
                    double ny = -u * sinYaw + d * cosYaw;
                    double nz = v * 0.82;
                    projectPoint(nx, ny, nz, cx, cy, scale,
                            cosYaw, sinYaw, cosPitch, sinPitch, proj[i][j]);
                }
            }
        }

        for (int i = 0; i < grid; i++) {
            for (int j = 0; j < grid; j++) {
                double[] p00 = proj[i][j];
                double[] p10 = proj[i + 1][j];
                double[] p11 = proj[i + 1][j + 1];
                double[] p01 = proj[i][j + 1];
                double avgDepth = (p00[2] + p10[2] + p11[2] + p01[2]) * 0.25;
                elements.add(RenderElement.planeQuad(
                        p00[0], p00[1],
                        p10[0], p10[1],
                        p11[0], p11[1],
                        p01[0], p01[1],
                        avgDepth));
            }
        }
    }

    /**
     * 在视角垂直平面（VIEW_PLANE）模式下，绘制四条连接前界 (d=-0.85) 到后界 (d=+0.85) 的三维透视景深导轨，
     * 让鼠标滚轮推拉平面深度 d 时在三维空间中有极强的纵深移动参照。
     */
    private void drawViewPlaneDepthRails(Graphics2D g2, double cx, double cy, double scale) {
        double dFront = -0.85;
        double dBack = 0.85;
        double pFront = 1.0 / (1.0 + PERSPECTIVE_K * dFront);
        double pBack = 1.0 / (1.0 + PERSPECTIVE_K * dBack);
        double half = 0.88;

        double[][] corners = {{-half, -half}, {half, -half}, {half, half}, {-half, half}};
        g2.setColor(PLANE_RAIL_COLOR);
        g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                10f, new float[]{4f, 4f}, 0f));

        // 后界参考框
        Path2D.Double backRect = new Path2D.Double();
        for (int i = 0; i < 4; i++) {
            double bx = cx + corners[i][0] * pBack * scale;
            double by = cy - corners[i][1] * pBack * scale;
            double fx = cx + corners[i][0] * pFront * scale;
            double fy = cy - corners[i][1] * pFront * scale;
            g2.draw(new Line2D.Double(bx, by, fx, fy));
            if (i == 0) {
                backRect.moveTo(bx, by);
            } else {
                backRect.lineTo(bx, by);
            }
        }
        backRect.closePath();
        g2.setColor(new Color(144, 164, 174, 90));
        g2.draw(backRect);
    }

    /**
     * 绘制三维工作基准面的外框虚线与深度标签角标。
     */
    private void drawWorkingPlaneFrameOverlay(Graphics2D g2, double cx, double cy, double scale,
                                              double cosYaw, double sinYaw,
                                              double cosPitch, double sinPitch) {
        double d = Math.max(-0.85, Math.min(0.85, workingPlaneDepth));
        Path2D.Double frame = new Path2D.Double();
        double labelX = 0;
        double labelY = 0;

        if (activeBrushMode == Brush3DMode.HORIZONTAL_Z) {
            double[][] corners = {{-1, -1, d}, {1, -1, d}, {1, 1, d}, {-1, 1, d}};
            double[] pt = new double[3];
            for (int i = 0; i < 4; i++) {
                projectPoint(corners[i][0], corners[i][1], corners[i][2],
                        cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, pt);
                if (i == 0) {
                    frame.moveTo(pt[0], pt[1]);
                    labelX = pt[0];
                    labelY = pt[1];
                } else {
                    frame.lineTo(pt[0], pt[1]);
                }
            }
        } else if (activeBrushMode == Brush3DMode.VERTICAL_Y) {
            double[][] corners = {{-1, d, -0.82}, {1, d, -0.82}, {1, d, 0.82}, {-1, d, 0.82}};
            double[] pt = new double[3];
            for (int i = 0; i < 4; i++) {
                projectPoint(corners[i][0], corners[i][1], corners[i][2],
                        cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, pt);
                if (i == 0) {
                    frame.moveTo(pt[0], pt[1]);
                } else {
                    frame.lineTo(pt[0], pt[1]);
                    if (i == 3) {
                        labelX = pt[0];
                        labelY = pt[1];
                    }
                }
            }
        } else {
            double[][] corners = {
                    {-1.0, -0.82}, {1.0, -0.82}, {1.0, 0.82}, {-1.0, 0.82}
            };
            double[] pt = new double[3];
            for (int i = 0; i < 4; i++) {
                double u = corners[i][0];
                double nz = corners[i][1];
                double nx = u * cosYaw + d * sinYaw;
                double ny = -u * sinYaw + d * cosYaw;
                projectPoint(nx, ny, nz, cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, pt);
                if (i == 0) {
                    frame.moveTo(pt[0], pt[1]);
                } else {
                    frame.lineTo(pt[0], pt[1]);
                    if (i == 3) {
                        labelX = pt[0];
                        labelY = pt[1];
                    }
                }
            }
        }
        frame.closePath();

        g2.setColor(PLANE_FRAME_OUTLINE);
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                10f, new float[]{6f, 4f}, 0f));
        g2.draw(frame);

        Font f = new Font(Font.SANS_SERIF, Font.BOLD, 10);
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics();
        String depthTag = String.format(Locale.ROOT, "%s · 深度 d = %+.2f (滚轮推拉)",
                activeBrushMode.getDisplayName(), d);
        int tw = fm.stringWidth(depthTag) + 10;
        int th = fm.getHeight() + 2;
        int tx = (int) Math.round(labelX);
        int ty = (int) Math.round(labelY - th);
        g2.setColor(new Color(227, 242, 253, 225));
        g2.fillRoundRect(tx, ty, tw, th, 6, 6);
        g2.setColor(PLANE_FRAME_OUTLINE);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(tx, ty, tw, th, 6, 6);
        g2.drawString(depthTag, tx + 5, ty + fm.getAscent() + 1);
    }

    private void collectStrokeElements(List<RenderElement> elements,
                                              Stroke3D stroke,
                                              double cx, double cy, double scale,
                                              double cosYaw, double sinYaw,
                                              double cosPitch, double sinPitch) {
        ShapeStyle style = stroke.getStyle();
        double depthBias = stroke.isSurfaceSnapped() ? -0.045 : -0.015;

        // 1. 如果是开启了「填充」的闭合三维图形（三维矩形/椭圆/三角形/菱形/五角星），先收集三维三角扇面片
        List<Point3D> mainPts = stroke.getPoints();
        if (stroke.isClosed() && style.isFilled() && mainPts.size() >= 3) {
            double sumX = 0;
            double sumY = 0;
            double sumZ = 0;
            int count = mainPts.size();
            for (int i = 0; i < count; i++) {
                Point3D p = mainPts.get(i);
                sumX += p.getNx();
                sumY += p.getNy();
                sumZ += p.getNz();
            }
            double[] pCenter = new double[3];
            projectPoint(sumX / count, sumY / count, sumZ / count,
                    cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, pCenter);

            double[] pA = new double[3];
            double[] pB = new double[3];
            Point3D first = mainPts.get(0);
            projectPoint(first.getNx(), first.getNy(), first.getNz(),
                    cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, pA);

            for (int i = 1; i < count; i++) {
                Point3D curr = mainPts.get(i);
                projectPoint(curr.getNx(), curr.getNy(), curr.getNz(),
                        cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, pB);
                double triDepth = (pCenter[2] + pA[2] + pB[2]) / 3.0 + depthBias * 0.5;
                elements.add(RenderElement.filledTriangle(
                        pCenter[0], pCenter[1],
                        pA[0], pA[1],
                        pB[0], pB[1],
                        triDepth, style));
                pA[0] = pB[0];
                pA[1] = pB[1];
                pA[2] = pB[2];
            }
        }

        // 2. 收集主路径的三维线段
        collectPathSegments(elements, mainPts, style, depthBias,
                cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch);

        // 3. 收集附加子路径（例如三维箭头的两侧翼线）
        List<List<Point3D>> extras = stroke.getExtraPaths();
        for (int i = 0; i < extras.size(); i++) {
            collectPathSegments(elements, extras.get(i), style, depthBias,
                    cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch);
        }
    }

    private void collectPathSegments(List<RenderElement> elements,
                                            List<Point3D> pts,
                                            ShapeStyle style,
                                            double depthBias,
                                            double cx, double cy, double scale,
                                            double cosYaw, double sinYaw,
                                            double cosPitch, double sinPitch) {
        if (pts == null || pts.isEmpty()) {
            return;
        }
        double[] pA = new double[3];
        double[] pB = new double[3];

        if (pts.size() == 1) {
            Point3D p = pts.get(0);
            projectPoint(p.getNx(), p.getNy(), p.getNz(), cx, cy, scale,
                    cosYaw, sinYaw, cosPitch, sinPitch, pA);
            elements.add(RenderElement.strokeSegment(
                    pA[0], pA[1], pA[0], pA[1],
                    pA[2] + depthBias, style));
            return;
        }

        Point3D prev = pts.get(0);
        projectPoint(prev.getNx(), prev.getNy(), prev.getNz(), cx, cy, scale,
                cosYaw, sinYaw, cosPitch, sinPitch, pA);

        for (int i = 1; i < pts.size(); i++) {
            Point3D curr = pts.get(i);
            projectPoint(curr.getNx(), curr.getNy(), curr.getNz(), cx, cy, scale,
                    cosYaw, sinYaw, cosPitch, sinPitch, pB);
            double avgDepth = (pA[2] + pB[2]) * 0.5 + depthBias;
            elements.add(RenderElement.strokeSegment(
                    pA[0], pA[1], pB[0], pB[1],
                    avgDepth, style));
            pA[0] = pB[0];
            pA[1] = pB[1];
            pA[2] = pB[2];
        }
    }

    private static void drawStrokeSegment3D(Graphics2D g2, RenderElement seg) {
        ShapeStyle style = seg.strokeStyle;
        double perspective = 1.0 / Math.max(0.4, 1.0 + PERSPECTIVE_K * seg.depth);
        float width = (float) Math.max(1.2, style.getStrokeWidth() * perspective);

        float[] dash = style.getLineStyle().getDashPattern();
        Stroke mainStroke;
        if (dash == null || dash.length == 0) {
            mainStroke = new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        } else {
            mainStroke = new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                    10f, dash, 0f);
        }

        g2.setColor(new Color(255, 255, 255, 135));
        g2.setStroke(new BasicStroke(width + 1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(seg.x0, seg.y0, seg.x1, seg.y1));

        g2.setColor(style.getColor());
        g2.setStroke(mainStroke);
        g2.draw(new Line2D.Double(seg.x0, seg.y0, seg.x1, seg.y1));
    }

    private void drawHoverCursor3D(Graphics2D g2, Point3D cursor,
                                   double cx, double cy, double scale,
                                   double cosYaw, double sinYaw,
                                   double cosPitch, double sinPitch) {
        double[] p = new double[3];
        projectPoint(cursor.getNx(), cursor.getNy(), cursor.getNz(),
                cx, cy, scale, cosYaw, sinYaw, cosPitch, sinPitch, p);

        double r = 5.5;
        g2.setColor(new Color(255, 255, 255, 220));
        g2.setStroke(new BasicStroke(2.6f));
        g2.draw(new Ellipse2D.Double(p[0] - r, p[1] - r, r * 2, r * 2));

        g2.setColor(new Color(0xD32F2F));
        g2.setStroke(new BasicStroke(1.6f));
        g2.draw(new Ellipse2D.Double(p[0] - r, p[1] - r, r * 2, r * 2));
        g2.fill(new Ellipse2D.Double(p[0] - 2.0, p[1] - 2.0, 4.0, 4.0));

        if (showCursorCoordinatesOverlay) {
            double wx = toWorldX(cursor.getNx());
            double wy = toWorldY(cursor.getNy());
            double wz = toWorldZ(cursor.getNz());
            String coordText = String.format(Locale.ROOT, "(x: %.2f, y: %.2f, z: %.2f)", wx, wy, wz);
            Font f = new Font(Font.SANS_SERIF, Font.BOLD, 13);
            g2.setFont(f);
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(coordText) + 12;
            int th = fm.getHeight() + 4;
            Rectangle bounds = getBounds();
            int tx = (int) Math.round(p[0] + 10);
            int ty = (int) Math.round(p[1] - th - 6);
            if (tx + tw > bounds.x + bounds.width - 4) {
                tx = (int) Math.round(p[0] - tw - 10);
            }
            if (ty < bounds.y + 4) {
                ty = (int) Math.round(p[1] + 10);
            }
            g2.setColor(new Color(30, 41, 59, 215));
            g2.fillRoundRect(tx, ty, tw, th, 8, 8);
            g2.setColor(new Color(100, 181, 246, 200));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(tx, ty, tw, th, 8, 8);
            g2.setColor(Color.WHITE);
            g2.drawString(coordText, tx + 6, ty + fm.getAscent() + 2);
        }
    }

    private void projectPoint(double nx, double ny, double nz,
                                     double cx, double cy, double scale,
                                     double cosYaw, double sinYaw,
                                     double cosPitch, double sinPitch,
                                     double[] out) {
        double x1 = nx * cosYaw - ny * sinYaw;
        double y1 = nx * sinYaw + ny * cosYaw;
        double z1 = nz;

        double camX = x1;
        double camY = z1 * cosPitch - y1 * sinPitch;
        double camDepth = y1 * cosPitch + z1 * sinPitch;

        double perspective = 1.0 / (1.0 + PERSPECTIVE_K * camDepth);
        out[0] = cx + camX * perspective * scale * projectionAspect;
        out[1] = cy - camY * perspective * scale;
        out[2] = camDepth;
    }

    private void drawBadges(Graphics2D g2, Rectangle bounds) {
        Font badgeFont = new Font(Font.SANS_SERIF, Font.BOLD, 13);
        g2.setFont(badgeFont);
        FontMetrics fm = g2.getFontMetrics();

        String text = (config.getColorMode() == Function3DConfig.ColorMode.SPACE_ONLY)
                ? "3D 自由绘画空间"
                : config.getFormulaLabel().replace("^2","²").replace("sqrt(","√(");
        int maxTextWidth = Math.max(50, bounds.width - 28);
        if (fm.stringWidth(text) > maxTextWidth && text.length() > 14) {
            while (text.length() > 10 && fm.stringWidth(text + "...") > maxTextWidth) {
                text = text.substring(0, text.length() - 1);
            }
            text = text + "...";
        }
        int boxW = fm.stringWidth(text) + 12;
        int boxH = fm.getHeight() + 4;
        int bx = bounds.x + 8;
        int by = bounds.y + 7;

        g2.setColor(BADGE_BG);
        g2.fillRoundRect(bx, by, boxW, boxH, 8, 8);
        g2.setColor(CARD_BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(bx, by, boxW, boxH, 8, 8);
        g2.setColor(new Color(0x1E3A5F));
        g2.drawString(text, bx + 6, by + fm.getAscent() + 2);

        if (bounds.width >= 200) {
            Font angleFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
            g2.setFont(angleFont);
            FontMetrics afm = g2.getFontMetrics();
            String extra = strokes3D.isEmpty() ? "" : (" · 3D图形:" + strokes3D.size());
            String angleText = String.format(Locale.ROOT, "%.0f°/%.0f°%s (右键/M旋转)",
                    config.getYawDegrees(), config.getPitchDegrees(), extra);
            int aw = afm.stringWidth(angleText) + 10;
            int ax = bounds.x + bounds.width - aw - 8;
            if (ax > bx + boxW + 4) {
                g2.setColor(BADGE_BG);
                g2.fillRoundRect(ax, by, aw, boxH, 8, 8);
                g2.setColor(new Color(0x546E7A));
                g2.drawString(angleText, ax + 5, by + afm.getAscent() + 3);
            }
        }

    }

    private static Color spectrumColor(double h, double light) {
        double t = Math.max(0.0, Math.min(1.0, h));
        int[] stops = {0x443084, 0x3169AC, 0x169C9C, 0x60CF72, 0xFDE737};
        int i = Math.min(3, (int)(4*t));
        double f = t*4-i;
        int rgb = 0;
        for (int shift=0; shift<=16; shift+=8) {
            double a = (stops[i] >> shift) & 255, b = (stops[i+1] >> shift) & 255;
            rgb |= (int)Math.min(255, (a+(b-a)*f)*(0.6+0.45*light)) << shift;
        }
        return new Color(rgb);
    }

    private static Color shadeColor(Color base, double light) {
        double factor = Math.max(0.25, Math.min(1.15, light));
        int r = clampChannel((int) Math.round(base.getRed() * factor + (factor > 0.9 ? 18 : 0)));
        int g = clampChannel((int) Math.round(base.getGreen() * factor + (factor > 0.9 ? 18 : 0)));
        int b = clampChannel((int) Math.round(base.getBlue() * factor + (factor > 0.9 ? 18 : 0)));
        return new Color(r, g, b);
    }

    private static Color darken(Color c, double factor) {
        return new Color(
                clampChannel((int) Math.round(c.getRed() * factor)),
                clampChannel((int) Math.round(c.getGreen() * factor)),
                clampChannel((int) Math.round(c.getBlue() * factor)));
    }

    private static int clampChannel(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private enum ElementType {
        SURFACE_QUAD,
        PLANE_QUAD,
        INTERSECTION_SEGMENT,
        FILLED_TRIANGLE,
        STROKE_SEGMENT
    }

    private static final class RenderElement {
        final ElementType type;
        final double x0, y0;
        final double x1, y1;
        final double x2, y2;
        final double x3, y3;
        final double depth;
        final double normalizedHeight;
        final double light;
        final ShapeStyle strokeStyle;

        private RenderElement(ElementType type,
                              double x0, double y0, double x1, double y1,
                              double x2, double y2, double x3, double y3,
                              double depth, double normalizedHeight, double light,
                              ShapeStyle strokeStyle) {
            this.type = type;
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.x3 = x3;
            this.y3 = y3;
            this.depth = depth;
            this.normalizedHeight = normalizedHeight;
            this.light = light;
            this.strokeStyle = strokeStyle;
        }

        static RenderElement surfaceQuad(double x0, double y0, double x1, double y1,
                                         double x2, double y2, double x3, double y3,
                                         double depth, double normalizedHeight, double light) {
            return new RenderElement(ElementType.SURFACE_QUAD,
                    x0, y0, x1, y1, x2, y2, x3, y3,
                    depth, normalizedHeight, light, null);
        }

        static RenderElement planeQuad(double x0, double y0, double x1, double y1,
                                       double x2, double y2, double x3, double y3,
                                       double depth) {
            return new RenderElement(ElementType.PLANE_QUAD,
                    x0, y0, x1, y1, x2, y2, x3, y3,
                    depth, 0, 1.0, null);
        }

        static RenderElement intersectionSegment(double x0, double y0, double x1, double y1,
                                                 double depth) {
            return new RenderElement(ElementType.INTERSECTION_SEGMENT,
                    x0, y0, x1, y1, 0, 0, 0, 0,
                    depth, 0, 1.0, null);
        }

        static RenderElement filledTriangle(double x0, double y0, double x1, double y1,
                                            double x2, double y2, double depth,
                                            ShapeStyle style) {
            return new RenderElement(ElementType.FILLED_TRIANGLE,
                    x0, y0, x1, y1, x2, y2, 0, 0,
                    depth, 0, 1.0, style);
        }

        static RenderElement strokeSegment(double x0, double y0, double x1, double y1,
                                           double depth, ShapeStyle style) {
            return new RenderElement(ElementType.STROKE_SEGMENT,
                    x0, y0, x1, y1, 0, 0, 0, 0,
                    depth, 0, 1.0, style);
        }
    }
}
