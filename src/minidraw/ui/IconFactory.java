package minidraw.ui;

import minidraw.shape.ToolType;

import javax.swing.Icon;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 用 Java2D 现场绘制的图标工厂。
 *
 * <p>项目不携带任何图片资源，所有工具栏图标都在这里画出来，
 * 这样打包成 jar 后不会出现“找不到图片”的问题，也方便按主题色调整。</p>
 */
public final class IconFactory {

    private static final int ICON_SIZE = 20;
    private static final float STROKE_WIDTH = 2f;
    private static final Color FALLBACK_INK = new Color(0x333333);
    private static final Color SWATCH_BORDER = new Color(0x9A9A9A);

    private IconFactory() {
    }

    /** 根据工具类型返回图标。 */
    public static Icon tool(ToolType toolType) {
        if (toolType == null) {
            throw new IllegalArgumentException("工具类型不能为空");
        }
        switch (toolType) {
            case SELECT:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        Path2D.Double cursor = new Path2D.Double();
                        cursor.moveTo(5, 2);
                        cursor.lineTo(15, 11);
                        cursor.lineTo(10.5, 11);
                        cursor.lineTo(13, 17);
                        cursor.lineTo(10.5, 18);
                        cursor.lineTo(8.5, 12);
                        cursor.lineTo(5, 15);
                        cursor.closePath();
                        g.fill(cursor);
                    }
                };
            case FREEHAND:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        Path2D.Double wave = new Path2D.Double();
                        wave.moveTo(3, 13);
                        wave.curveTo(5, 4, 8, 4, 9.5, 10);
                        wave.curveTo(11, 16, 14, 16, 16, 7);
                        g.draw(wave);
                    }
                };
            case LINE:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(new Line2D.Double(4, 16, 16, 4));
                    }
                };
            case ARROW:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(new Line2D.Double(3, 17, 15, 5));
                        g.draw(new Line2D.Double(8, 5, 15, 5));
                        g.draw(new Line2D.Double(15, 5, 15, 12));
                    }
                };
            case RECTANGLE:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(new Rectangle2D.Double(4, 6, 12, 9));
                    }
                };
            case ROUNDED_RECTANGLE:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(new RoundRectangle2D.Double(4, 6, 12, 9, 5, 5));
                    }
                };
            case ELLIPSE:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(new Ellipse2D.Double(3, 6, 14, 9));
                    }
                };
            case TRIANGLE:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        Path2D.Double path = new Path2D.Double();
                        path.moveTo(10, 3.5);
                        path.lineTo(17, 16);
                        path.lineTo(3, 16);
                        path.closePath();
                        g.draw(path);
                    }
                };
            case DIAMOND:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        Path2D.Double path = new Path2D.Double();
                        path.moveTo(10, 3);
                        path.lineTo(17, 10);
                        path.lineTo(10, 17);
                        path.lineTo(3, 10);
                        path.closePath();
                        g.draw(path);
                    }
                };
            case STAR:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(starPath());
                    }
                };
            case FUNCTION_2D:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        // 十字坐标轴 + 正弦函数曲线
                        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(new Line2D.Double(2.5, 10, 17.5, 10));
                        g.draw(new Line2D.Double(10, 2.5, 10, 17.5));
                        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        Path2D.Double sine = new Path2D.Double();
                        sine.moveTo(3, 10);
                        sine.curveTo(5.2, 2.5, 7.8, 2.5, 10, 10);
                        sine.curveTo(12.2, 17.5, 14.8, 17.5, 17, 10);
                        g.draw(sine);
                    }
                };
            case FUNCTION_3D:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        // 三维透视曲面网格 + 坐标轴
                        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        Path2D.Double dome = new Path2D.Double();
                        dome.moveTo(2.5, 13);
                        dome.curveTo(6, 4, 14, 4, 17.5, 13);
                        dome.lineTo(13.5, 16.5);
                        dome.curveTo(11, 9.5, 6.5, 9.5, 6.5, 16.5);
                        dome.closePath();
                        g.draw(dome);
                        Path2D.Double rib = new Path2D.Double();
                        rib.moveTo(4.5, 14.8);
                        rib.curveTo(8, 7, 12, 7, 15.5, 14.8);
                        g.draw(rib);
                        g.draw(new Line2D.Double(10, 7.2, 10, 14.8));
                    }
                };
            case BRUSH_3D:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        // 三维空间坐标轴 + 三维立体丝带笔迹
                        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(new Line2D.Double(6, 13, 6, 3));
                        g.draw(new Line2D.Double(6, 13, 17, 13));
                        g.draw(new Line2D.Double(6, 13, 2.5, 17));
                        g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        Path2D.Double stroke3d = new Path2D.Double();
                        stroke3d.moveTo(4, 15);
                        stroke3d.curveTo(7, 5, 12, 16, 16.5, 5.5);
                        g.draw(stroke3d);
                        g.fill(new Ellipse2D.Double(15, 4, 3, 3));
                    }
                };
            case TEXT:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
                        g.drawString("A", 5, 16);
                    }
                };
            case ERASER:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        Path2D.Double body = new Path2D.Double();
                        body.moveTo(3, 13);
                        body.lineTo(12, 4);
                        body.lineTo(17, 9);
                        body.lineTo(8, 18);
                        body.lineTo(5, 18);
                        body.closePath();
                        g.draw(body);
                        g.draw(new Line2D.Double(8, 8, 13, 13));
                    }
                };
            case EYEDROPPER:
                return new BaseIcon() {
                    @Override
                    void paintShape(Graphics2D g) {
                        g.draw(new Line2D.Double(5, 16, 13, 8));
                        g.draw(new Line2D.Double(13, 8, 16, 5));
                        g.draw(new Line2D.Double(11, 6, 15, 10));
                        g.fill(new Ellipse2D.Double(3, 14, 4, 5));
                    }
                };
            default:
                throw new IllegalArgumentException("未知工具：" + toolType);
        }
    }

    /** 撤销图标：一条向左回转的弧线加箭头。 */
    public static Icon undo() {
        return new BaseIcon() {
            @Override
            void paintShape(Graphics2D g) {
                Path2D.Double path = new Path2D.Double();
                path.moveTo(5, 10);
                path.curveTo(7, 4, 15, 4, 16, 11);
                g.draw(path);
                g.draw(new Line2D.Double(5, 10, 9, 7));
                g.draw(new Line2D.Double(5, 10, 9, 13));
            }
        };
    }

    /** 重做图标：与撤销方向相反的弧线。 */
    public static Icon redo() {
        return new BaseIcon() {
            @Override
            void paintShape(Graphics2D g) {
                Path2D.Double path = new Path2D.Double();
                path.moveTo(15, 10);
                path.curveTo(13, 4, 5, 4, 4, 11);
                g.draw(path);
                g.draw(new Line2D.Double(15, 10, 11, 7));
                g.draw(new Line2D.Double(15, 10, 11, 13));
            }
        };
    }

    /** 清空图标：垃圾桶。 */
    public static Icon clear() {
        return new BaseIcon() {
            @Override
            void paintShape(Graphics2D g) {
                g.draw(new Rectangle2D.Double(6, 6, 8, 11));
                g.draw(new Line2D.Double(4, 6, 16, 6));
                g.draw(new Line2D.Double(8, 3.5, 12, 3.5));
                g.draw(new Line2D.Double(9, 9, 9, 14));
                g.draw(new Line2D.Double(11, 9, 11, 14));
            }
        };
    }

    /** 保存图标：向下的箭头和托盘。 */
    public static Icon save() {
        return new BaseIcon() {
            @Override
            void paintShape(Graphics2D g) {
                g.draw(new Line2D.Double(10, 3, 10, 12));
                g.draw(new Line2D.Double(6, 8, 10, 12));
                g.draw(new Line2D.Double(14, 8, 10, 12));
                g.draw(new Line2D.Double(4, 14, 4, 17));
                g.draw(new Line2D.Double(4, 17, 16, 17));
                g.draw(new Line2D.Double(16, 17, 16, 14));
            }
        };
    }

    /** 颜色色块图标。 */
    public static Icon colorSwatch(Color color, int size) {
        final Color fill = color == null ? Color.BLACK : color;
        return new BaseIcon(size) {
            @Override
            void paintShape(Graphics2D g) {
                int inset = 1;
                int side = ICON_SIZE - inset * 2;
                g.setColor(fill);
                g.fillRect(inset, inset, side, side);
                g.setColor(SWATCH_BORDER);
                g.drawRect(inset, inset, side, side);
            }
        };
    }

    private static Path2D.Double starPath() {
        double centerX = 10;
        double centerY = 10.5;
        double outer = 7.5;
        double inner = outer * 0.42;
        Path2D.Double path = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double radius = (i % 2 == 0) ? outer : inner;
            double angle = Math.toRadians(-90 + i * 36);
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

    /** 所有图标的公共基类：负责平移、缩放、抗锯齿和资源释放。 */
    private abstract static class BaseIcon implements Icon {

        private final int size;

        BaseIcon() {
            this(ICON_SIZE);
        }

        BaseIcon(int size) {
            this.size = Math.max(8, size);
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.translate(x, y);
                float scale = size / (float) ICON_SIZE;
                g2.scale(scale, scale);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(ink());
                g2.setStroke(new BasicStroke(STROKE_WIDTH,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                paintShape(g2);
            } finally {
                g2.dispose();
            }
        }

        abstract void paintShape(Graphics2D g);

        static Color ink() {
            Color color = UIManager.getColor("Label.foreground");
            return color == null ? FALLBACK_INK : color;
        }
    }
}
