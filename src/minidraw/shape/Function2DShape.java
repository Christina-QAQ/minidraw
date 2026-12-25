package minidraw.shape;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;

/**
 * 二维数学函数图形：在矩形包围盒内绘制直角坐标函数 {@code y=f(x)}、
 * 极坐标曲线 {@code r=f(t)} 或参数方程曲线 {@code (x(t), y(t))}。
 *
 * <p>特性：</p>
 * <ul>
 *   <li>自动携带直角坐标系网格、X/Y 坐标轴箭头、刻度数值与函数公式角标；</li>
 *   <li>自动识别渐近线与间断点（例如 {@code 1/x}、{@code tan(x)}），分段断开不连竖线；</li>
 *   <li>极坐标与参数方程自动保持 1:1 等比例缩放，保证心形线、玫瑰线、圆不发生拉伸变形；</li>
 *   <li>开启工具栏「填充」开关时，显函数会渲染曲线与 X 轴之间的定积分阴影面积，
 *       闭合极坐标/参数曲线会渲染内部半透明填充；</li>
 *   <li>继承自 {@link BoundedShape}，支持鼠标拖拽实时预览、选择移动、删除、撤销重做与导出 PNG。</li>
 * </ul>
 */
public class Function2DShape extends BoundedShape {

    private static final Color FRAME_BG = new Color(250, 252, 255, 220);
    private static final Color FRAME_BORDER = new Color(0xC5D1E0);
    private static final Color SUB_GRID_COLOR = new Color(0xE9EEF5);
    private static final Color AXIS_COLOR = new Color(0x607080);
    private static final Color LABEL_TEXT_COLOR = new Color(0x455A64);
    private static final Color BADGE_BG = new Color(255, 255, 255, 215);

    private Function2DConfig config;
    public static final class Curve {
        public final String formula;
        public final Color color;
        public final boolean visible;
        private final minidraw.math.MathExpression compiled;
        private Function2DConfig cached;
        private Function2DConfig layer(double left,double right,double low,double high,int n) {
            if(cached==null || cached.getMinVar()!=left || cached.getMaxVar()!=right
                    || cached.getMinY()!=low || cached.getMaxY()!=high || cached.getSampleCount()!=n)
                cached = new Function2DConfig(Function2DConfig.Mode.CARTESIAN,formula,"",
                        left,right,false,low,high,n,false,false);
            return cached;
        }
        public Curve(String formula, Color color, boolean visible) {
            this.formula = formula;
            this.color = color;
            this.visible = visible;
            compiled = Function2DConfig.cartesian(formula, -1, 1).getPrimaryCompiled();
        }
    }
    private java.util.List<Curve> curves = java.util.Collections.emptyList();
    public java.util.List<Curve> getCurves() { return curves; }
    public void setCurves(java.util.List<Curve> values) {
        curves = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(values));
    }
    private boolean primaryHidden;
    public boolean isPrimaryHidden() { return primaryHidden; }
    public void setPrimaryHidden(boolean value) { primaryHidden=value; }
    private int reserved;
    private int legendHeight(Rectangle bounds) {
        if (reserved>0) return reserved;
        return config.isShowFormula() && bounds.height>=150 ? 28 : 0;
    }
    private boolean shared() {
        return !curves.isEmpty() && config.getMode() == Function2DConfig.Mode.CARTESIAN;
    }
    private boolean showAxisTicksOverlay = true;
    private double lastXLow = -2 * Math.PI;
    private double lastXHigh = 2 * Math.PI;
    private double lastYLow = -2.0;
    private double lastYHigh = 2.0;

    public Function2DShape(int startX, int startY, ShapeStyle style) {
        this(startX, startY, style, Function2DConfig.defaultConfig());
    }

    public Function2DShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth), Function2DConfig.defaultConfig());
    }

    public Function2DShape(int startX, int startY, ShapeStyle style, Function2DConfig config) {
        super(ToolType.FUNCTION_2D, startX, startY, style);
        if (config == null) {
            throw new IllegalArgumentException("二维函数配置不能为空");
        }
        this.config = config;
    }

    public Function2DConfig getConfig() {
        return config;
    }

    public void setConfig(Function2DConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("二维函数配置不能为空");
        }
        this.config = config;
    }

    /** 设置是否显示 X/Y 轴刻度数值与范围。 */
    public void setShowAxisTicksOverlay(boolean showAxisTicksOverlay) {
        this.showAxisTicksOverlay = showAxisTicksOverlay;
    }

    public boolean isShowAxisTicksOverlay() {
        return showAxisTicksOverlay;
    }

    /**
     * 将画布上的屏幕像素坐标 (sx, sy) 转换为该二维函数坐标系内的数学坐标 [x, y]。
     */
    public double[] screenToWorld(int sx, int sy) {
        Rectangle bounds = getBounds();
        int pad = Math.min(14, Math.min(bounds.width, bounds.height) / 8);
        int plotX = bounds.x + pad;
        int plotY = bounds.y + pad + legendHeight(bounds);
        int plotW = Math.max(2, bounds.width - pad * 2);
        int plotH = Math.max(2, bounds.height - pad * 2 - legendHeight(bounds));
        double wx = lastXLow + (sx - plotX) / (double) plotW * (lastXHigh - lastXLow);
        double wy = lastYLow + (plotY + plotH - sy) / (double) plotH * (lastYHigh - lastYLow);
        return new double[]{wx, wy};
    }

    @Override
    public void draw(Graphics2D g) {
        Rectangle bounds = getBounds();
        if (bounds.width < 4 || bounds.height < 4) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
            g2.clipRect(bounds.x-1,bounds.y-1,bounds.width+3,bounds.height+3);
            // 1. 绘制外框
            if (config.isShowAxes()) {
                RoundRectangle2D.Double card = new RoundRectangle2D.Double(
                        bounds.x, bounds.y, bounds.width, bounds.height, 10, 10);
                g2.setColor(FRAME_BORDER);
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(card);
            }

            int pad = Math.min(14, Math.min(bounds.width, bounds.height) / 8);
            int plotX = bounds.x + pad;
            int plotY = bounds.y + pad + legendHeight(bounds);
            int plotW = Math.max(2, bounds.width - pad * 2);
            int plotH = Math.max(2, bounds.height - pad * 2 - legendHeight(bounds));

            // 2. 采样曲线坐标
            int n = config.getSampleCount();
            double[] wx = new double[n + 1];
            double[] wy = new double[n + 1];
            boolean[] valid = new boolean[n + 1];

            double tMin = config.getMinVar();
            double tMax = config.getMaxVar();
            Function2DConfig.Mode mode = config.getMode();

            for (int i = 0; i <= n; i++) {
                double u = tMin + (tMax - tMin) * i / (double) n;
                double xVal;
                double yVal;
                if (mode == Function2DConfig.Mode.CARTESIAN) {
                    xVal = u;
                    yVal = config.getPrimaryCompiled().evaluate(u);
                } else if (mode == Function2DConfig.Mode.POLAR) {
                    double r = config.getPrimaryCompiled().evaluateT(u);
                    xVal = r * Math.cos(u);
                    yVal = r * Math.sin(u);
                } else {
                    xVal = config.getPrimaryCompiled().evaluateT(u);
                    yVal = config.getSecondaryCompiled().evaluateT(u);
                }
                if (!Double.isNaN(xVal) && !Double.isInfinite(xVal)
                        && !Double.isNaN(yVal) && !Double.isInfinite(yVal)
                        && Math.abs(xVal) < 1e9 && Math.abs(yVal) < 1e9) {
                    wx[i] = xVal;
                    wy[i] = yVal;
                    valid[i] = true;
                }
            }

            // 3. 计算世界坐标视口范围 [xLow, xHigh] x [yLow, yHigh]
            double[] window = computeWorldWindow(wx, wy, valid, n);
            double xLow = window[0];
            double xHigh = window[1];
            double yLow = window[2];
            double yHigh = window[3];
            this.lastXLow = xLow;
            this.lastXHigh = xHigh;
            this.lastYLow = yLow;
            this.lastYHigh = yHigh;

            // 4. 绘制背景网格与坐标轴
            if (config.isShowAxes()) {
                drawAxesAndGrid(g2, plotX, plotY, plotW, plotH,
                        xLow, xHigh, yLow, yHigh, showAxisTicksOverlay);
            }

            // 5. 裁剪到绘图区内部，防止渐近线超出外框
            Shape oldClip = g2.getClip();
            g2.clipRect(plotX - 1, plotY - 1, plotW + 2, plotH + 2);

            // 6. 构建曲线路径（自动断开渐近线）与定积分/闭合填充路径
            Path2D.Double curvePath = new Path2D.Double();
            Path2D.Double fillPath = new Path2D.Double();

            double ySpan = Math.max(1e-9, yHigh - yLow);
            double zeroScreenY = worldToScreenY(
                    Math.max(yLow, Math.min(yHigh, 0.0)), plotY, plotH, yLow, yHigh);

            boolean inSegment = false;
            double prevWy = 0.0;
            double segStartScreenX = 0.0;
            double lastScreenX = 0.0;

            for (int i = 0; i <= n; i++) {
                if (!valid[i]) {
                    if (inSegment && isFilled() && mode == Function2DConfig.Mode.CARTESIAN) {
                        fillPath.lineTo(lastScreenX, zeroScreenY);
                        fillPath.lineTo(segStartScreenX, zeroScreenY);
                        fillPath.closePath();
                    }
                    inSegment = false;
                    continue;
                }
                double xVal = wx[i];
                double yVal = wy[i];
                // 超出纵轴范围过远时视为渐近线外部，断开
                if (yVal < yLow - ySpan * 0.6 || yVal > yHigh + ySpan * 0.6) {
                    if (inSegment && isFilled() && mode == Function2DConfig.Mode.CARTESIAN) {
                        fillPath.lineTo(lastScreenX, zeroScreenY);
                        fillPath.lineTo(segStartScreenX, zeroScreenY);
                        fillPath.closePath();
                    }
                    inSegment = false;
                    continue;
                }
                // 检测类似 1/x 或 tan(x) 的正负号剧烈跳变（跨渐近线）
                if (inSegment && mode == Function2DConfig.Mode.CARTESIAN
                        && Math.abs(yVal - prevWy) > ySpan * 0.85
                        && ((yVal > 0 && prevWy < 0) || (yVal < 0 && prevWy > 0))) {
                    if (isFilled()) {
                        fillPath.lineTo(lastScreenX, zeroScreenY);
                        fillPath.lineTo(segStartScreenX, zeroScreenY);
                        fillPath.closePath();
                    }
                    inSegment = false;
                }

                double sx = worldToScreenX(xVal, plotX, plotW, xLow, xHigh);
                double sy = worldToScreenY(yVal, plotY, plotH, yLow, yHigh);

                if (!inSegment) {
                    curvePath.moveTo(sx, sy);
                    if (isFilled()) {
                        fillPath.moveTo(sx, sy);
                        segStartScreenX = sx;
                    }
                    inSegment = true;
                } else {
                    curvePath.lineTo(sx, sy);
                    if (isFilled()) {
                        fillPath.lineTo(sx, sy);
                    }
                }
                prevWy = yVal;
                lastScreenX = sx;
            }

            if (inSegment && isFilled()) {
                if (mode == Function2DConfig.Mode.CARTESIAN) {
                    fillPath.lineTo(lastScreenX, zeroScreenY);
                    fillPath.lineTo(segStartScreenX, zeroScreenY);
                }
                fillPath.closePath();
            }

            boolean primary = !shared() || !primaryHidden;
            if (primary) {
                if (isFilled()) {
                    applyFill(g2);
                    g2.fill(fillPath);
                }
                applyStyle(g2);
                g2.draw(curvePath);
            }

            g2.setClip(oldClip);
            if (shared()) {
                int row = primary ? 1 : 0;
                for (Curve c : curves) if (c.visible) {
                    Function2DConfig other = c.layer(xLow,xHigh,yLow,yHigh,n);
                    Function2DShape layer = new Function2DShape(startX, startY,
                            getStyle().withColor(c.color).withFilled(false), other);
                    layer.extendTo(endX, endY);
                    layer.reserved = legendHeight(bounds);
                    layer.draw(g2);
                    if (config.isShowFormula() && row*120 < plotW-80)
                        layer.drawFormulaBadge(g2, plotX, plotY-legendHeight(bounds), plotW-row++*120, other.getFormulaLabel());
                }
            }

            // 7. 绘制左上角公式标签
            if (primary && config.isShowFormula() && bounds.width >= 90 && bounds.height >= 48) {
                drawFormulaBadge(g2, plotX, plotY-legendHeight(bounds), plotW, config.getFormulaLabel());
            }
        } finally {
            g2.dispose();
        }
    }

    private double[] computeWorldWindow(double[] wx, double[] wy, boolean[] valid, int n) {
        Function2DConfig.Mode mode = config.getMode();
        if (mode == Function2DConfig.Mode.CARTESIAN) {
            double xLow = config.getMinVar();
            double xHigh = config.getMaxVar();
            double yLow;
            double yHigh;
            if (!config.isAutoYRange()) {
                yLow = config.getMinY();
                yHigh = config.getMaxY();
            } else {
                double minY = Double.POSITIVE_INFINITY;
                double maxY = Double.NEGATIVE_INFINITY;
                for (int i = 0; i <= n; i++) {
                    if ((!shared() || !primaryHidden) && valid[i] && Math.abs(wy[i]) <= 1e4) {
                        if (wy[i] < minY) {
                            minY = wy[i];
                        }
                        if (wy[i] > maxY) {
                            maxY = wy[i];
                        }
                    }
                }
                if (shared()) for (Curve c : curves) if (c.visible) {
                    for (int i = 0; i <= n; i++) {
                        double y = c.compiled.evaluate(xLow + (xHigh-xLow)*i/n);
                        if (Math.abs(y) <= 1e4) {
                            minY = Math.min(minY, y);
                            maxY = Math.max(maxY, y);
                        }
                    }
                }
                if (minY > maxY) {
                    minY = -1.0;
                    maxY = 1.0;
                } else if (Math.abs(maxY - minY) < 1e-6) {
                    minY -= 1.0;
                    maxY += 1.0;
                } else {
                    double margin = (maxY - minY) * 0.12;
                    minY -= margin;
                    maxY += margin;
                }
                yLow = minY;
                yHigh = maxY;
            }
            return new double[]{xLow, xHigh, yLow, yHigh};
        }

        // 极坐标与参数方程：自动计算包围盒并保持正交等比例
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i <= n; i++) {
            if (valid[i]) {
                if (wx[i] < minX) {
                    minX = wx[i];
                }
                if (wx[i] > maxX) {
                    maxX = wx[i];
                }
                if (wy[i] < minY) {
                    minY = wy[i];
                }
                if (wy[i] > maxY) {
                    maxY = wy[i];
                }
            }
        }
        if (minX > maxX || minY > maxY) {
            return new double[]{-2.0, 2.0, -2.0, 2.0};
        }
        double cx = (minX + maxX) * 0.5;
        double cy = (minY + maxY) * 0.5;
        double halfSpan = Math.max(maxX - minX, maxY - minY) * 0.58;
        if (halfSpan < 1e-6) {
            halfSpan = 1.0;
        }
        return new double[]{cx - halfSpan, cx + halfSpan, cy - halfSpan, cy + halfSpan};
    }

    private static double worldToScreenX(double wx, int plotX, int plotW,
                                         double xLow, double xHigh) {
        return plotX + (wx - xLow) / Math.max(1e-9, xHigh - xLow) * plotW;
    }

    private static double worldToScreenY(double wy, int plotY, int plotH,
                                         double yLow, double yHigh) {
        return plotY + plotH - (wy - yLow) / Math.max(1e-9, yHigh - yLow) * plotH;
    }

    private static void drawAxesAndGrid(Graphics2D g2, int plotX, int plotY, int plotW, int plotH,
                                        double xLow, double xHigh, double yLow, double yHigh,
                                        boolean showTicks) {
        // 内部参考网格线（4x4 分区）
        g2.setColor(SUB_GRID_COLOR);
        g2.setStroke(new BasicStroke(1f));
        int divisions = plotW >= 500 && plotH >= 164 ? 8 : plotW < 190 || plotH < 105 ? 2 : 4;
        for (int i = 1; i < divisions; i++) {
            int gx = plotX + plotW * i / divisions;
            int gy = plotY + plotH * i / divisions;
            g2.drawLine(gx, plotY, gx, plotY + plotH);
            g2.drawLine(plotX, gy, plotX + plotW, gy);
        }

        // X 轴与 Y 轴
        g2.setColor(AXIS_COLOR);
        g2.setStroke(new BasicStroke(1.25f));

        double axisY = (yLow <= 0 && yHigh >= 0)
                ? worldToScreenY(0.0, plotY, plotH, yLow, yHigh)
                : (plotY + plotH);
        double axisX = (xLow <= 0 && xHigh >= 0)
                ? worldToScreenX(0.0, plotX, plotW, xLow, xHigh)
                : plotX;

        // X 轴线 + 右端箭头
        g2.draw(new Line2D.Double(plotX, axisY, plotX + plotW, axisY));
        g2.draw(new Line2D.Double(plotX + plotW - 6, axisY - 3.5, plotX + plotW, axisY));
        g2.draw(new Line2D.Double(plotX + plotW - 6, axisY + 3.5, plotX + plotW, axisY));

        // Y 轴线 + 上端箭头
        g2.draw(new Line2D.Double(axisX, plotY + plotH, axisX, plotY));
        g2.draw(new Line2D.Double(axisX - 3.5, plotY + 6, axisX, plotY));
        g2.draw(new Line2D.Double(axisX + 3.5, plotY + 6, axisX, plotY));

        // 刻度与坐标轴数值标签
        if (showTicks && plotW >= 100 && plotH >= 70) {
            Font tickFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
            g2.setFont(tickFont);
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(LABEL_TEXT_COLOR);

            int yLabelPos = (int) Math.min(plotY + plotH - 3, Math.max(plotY + fm.getAscent(), axisY + 12));
            for (int i = 0; i <= divisions; i++) {
                int gx = plotX + plotW * i / divisions;
                g2.draw(new Line2D.Double(gx, axisY - 2.5, gx, axisY + 2.5));
                double xv = xLow + (xHigh - xLow) * i / (double) divisions;
                String lbl = formatNumber(xv);
                int lx = (i == 0) ? (plotX + 2)
                        : (i == divisions) ? (plotX + plotW - fm.stringWidth(lbl) - 6)
                        : (gx - fm.stringWidth(lbl) / 2);
                g2.drawString(lbl, lx, yLabelPos);
            }

            int xLabelPos = (int) Math.min(plotX + plotW - 28, Math.max(plotX + 3, axisX + 4));
            for (int i = 0; i <= divisions; i++) {
                int gy = plotY + plotH * i / divisions;
                g2.draw(new Line2D.Double(axisX - 2.5, gy, axisX + 2.5, gy));
                double yv = yHigh - (yHigh - yLow) * i / (double) divisions;
                if (Math.abs(yv) < 1e-4 && i > 0 && i < divisions) {
                    continue;
                }
                String lbl = formatNumber(yv);
                int ly = (i == 0) ? (plotY + fm.getAscent() + 1)
                        : (i == divisions) ? (plotY + plotH - 3)
                        : (gy + fm.getAscent() / 2 - 1);
                g2.drawString(lbl, xLabelPos, ly);
            }
        }
    }

    private void drawFormulaBadge(Graphics2D g2, int plotX, int plotY, int plotW, String label) {
        Font badgeFont = new Font(Font.SANS_SERIF, Font.BOLD, 13);
        g2.setFont(badgeFont);
        FontMetrics fm = g2.getFontMetrics();
        String text = label;
        int maxTextWidth = Math.max(40, plotW - 16);
        if (fm.stringWidth(text) > maxTextWidth && text.length() > 12) {
            while (text.length() > 8 && fm.stringWidth(text + "...") > maxTextWidth) {
                text = text.substring(0, text.length() - 1);
            }
            text = text + "...";
        }
        int boxW = fm.stringWidth(text) + 12;
        int boxH = fm.getHeight() + 4;
        int bx = plotX + plotW - boxW - 5;
        int by = plotY + 5;

        g2.setColor(BADGE_BG);
        g2.fillRoundRect(bx, by, boxW, boxH, 8, 8);
        g2.setColor(FRAME_BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(bx, by, boxW, boxH, 8, 8);
        g2.setColor(getColor());
        g2.drawString(text, bx + 6, by + fm.getAscent() + 2);
    }

    private static String formatNumber(double value) {
        if (Math.abs(value) < 1e-6) {
            return "0";
        }
        double piRatio = value / Math.PI;
        long half = Math.round(piRatio*2);
        if (Math.abs(piRatio*2-half)<1e-8 && Math.abs(half%2)==1)
            return (half==-1?"-":half==1?"":Long.toString(half))+"π/2";
        if (Math.abs(piRatio - Math.round(piRatio)) < 1e-2 && Math.abs(Math.round(piRatio)) >= 1) {
            long k = Math.round(piRatio);
            if (k == 1) {
                return "π";
            }
            if (k == -1) {
                return "-π";
            }
            return k + "π";
        }
        if (Math.abs(value - Math.round(value)) < 1e-2) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
