package minidraw.test;

import minidraw.controller.DrawingController;
import minidraw.io.ImageExporter;
import minidraw.math.MathExpression;
import minidraw.model.ClearAction;
import minidraw.model.DeleteAction;
import minidraw.model.DrawAction;
import minidraw.model.DrawingModel;
import minidraw.model.EditAction;
import minidraw.model.HistoryManager;
import minidraw.model.MoveAction;
import minidraw.plugin.FunctionPlotPlugin;
import minidraw.plugin.MiniDrawContext;
import minidraw.plugin.PluginManager;
import minidraw.plugin.RandomShapesPlugin;
import minidraw.plugin.WatermarkPlugin;
import minidraw.shape.ArrowShape;
import minidraw.shape.BoundedShape;
import minidraw.shape.Brush3DMode;
import minidraw.shape.DiamondShape;
import minidraw.shape.EllipseShape;
import minidraw.shape.EraserShape;
import minidraw.shape.FreehandShape;
import minidraw.shape.Function2DConfig;
import minidraw.shape.Function2DShape;
import minidraw.shape.Function3DConfig;
import minidraw.shape.Function3DShape;
import minidraw.shape.LineShape;
import minidraw.shape.LineStyle;
import minidraw.shape.MyShape;
import minidraw.shape.Point3D;
import minidraw.shape.RectangleShape;
import minidraw.shape.RoundedRectangleShape;
import minidraw.shape.ShapeFactory;
import minidraw.shape.ShapeStyle;
import minidraw.shape.StarShape;
import minidraw.shape.Stroke3D;
import minidraw.shape.TextShape;
import minidraw.shape.ToolType;
import minidraw.shape.TriangleShape;
import minidraw.ui.CanvasOverlay;
import minidraw.ui.CanvasPanel;
import minidraw.ui.DrawingActions;
import minidraw.ui.OptionsBarPanel;
import minidraw.ui.ToolBarPanel;
import minidraw.util.Colors;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * headless 自检程序：不打开窗口也能验证项目的核心逻辑。
 *
 * <p>覆盖范围：颜色工具、图形工厂、几何计算、自由画笔、图形渲染、
 * 数据模型、撤销/重做历史、控制器、PNG 导出、画布鼠标事件与重绘。
 * 每项检查输出「通过 / 失败」原因，最后以退出码 0（全部通过）
 * 或 1（存在失败）结束，方便接入脚本或 CI。</p>
 */
public final class SelfTest {

    private static int passed;
    private static final List<String> failures = new ArrayList<String>();

    private SelfTest() {
    }

    public static void main(String[] args) throws Exception {
        System.out.println("MiniDraw 自检开始");
        System.out.println("------------------------------------------------------------");

        testColors();
        testShapeFactory();
        testBoundedShapeGeometry();
        testFreehandShape();
        testShapeRendering();
        testDrawingModel();
        testHistoryManager();
        testClearAction();
        testDrawingController();
        testControllerNotificationBatching();
        testPngExport();
        testCanvasPanelMouseInteraction();
        testCanvasPanelPainting();
        testShapeStyle();
        testLineStyle();
        testToolType();
        testNewShapeTypes();
        testModelInsertAndIndex();
        testMoveAndDeleteActions();
        testUiPanels();
        testCanvasSelectionMoveDelete();
        testCanvasTextTool();
        testCanvasEyedropper();
        testCanvasEraser();
        testCanvasGridAndOverlay();
        testPluginFramework();
        testMathExpression();
        testFunction2DShape();
        testFunction3DShape();

        System.out.println("------------------------------------------------------------");
        if (failures.isEmpty()) {
            System.out.println("全部测试通过：" + passed + " 项检查");
            System.out.println("MiniDraw SelfTest OK");
            System.exit(0);
        } else {
            System.out.println("测试失败：" + failures.size() + " 项，通过 " + passed + " 项");
            for (String failure : failures) {
                System.out.println("  [失败] " + failure);
            }
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------
    // 通用断言工具
    // ------------------------------------------------------------------

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failures.add(name);
        }
    }

    private static void checkEquals(String name, Object expected, Object actual) {
        boolean same = expected == null ? actual == null : expected.equals(actual);
        if (same) {
            passed++;
        } else {
            failures.add(name + "（期望：" + expected + "，实际：" + actual + "）");
        }
    }

    private static void checkThrows(String name, Runnable action) {
        try {
            action.run();
            failures.add(name + "（期望抛出异常，但没有抛出）");
        } catch (RuntimeException expected) {
            passed++;
        }
    }

    private static int countNonWhite(BufferedImage image) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) {
                    count++;
                }
            }
        }
        return count;
    }

    private static BufferedImage renderShape(MyShape shape, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            shape.draw(g);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static File newTempDir() throws IOException {
        Path path = Files.createTempDirectory("minidraw-test");
        File dir = path.toFile();
        dir.deleteOnExit();
        return dir;
    }

    // ------------------------------------------------------------------
    // 各项测试
    // ------------------------------------------------------------------

    private static void testColors() {
        checkEquals("颜色转十六进制字符串", "#123456", Colors.toHex(new Color(0x12, 0x34, 0x56)));
        checkEquals("颜色转换忽略 alpha 通道", "#FFFFFF", Colors.toHex(new Color(255, 255, 255, 0)));
        checkEquals("null 颜色返回黑色", "#000000", Colors.toHex(null));
    }

    private static void testShapeFactory() {
        Color black = Color.BLACK;
        MyShape line = ShapeFactory.create(ToolType.LINE, 10, 20, black, 3);
        checkEquals("工厂创建直线类型", ToolType.LINE, line.getToolType());
        check("工厂创建直线返回 LineShape", line instanceof LineShape);
        check("工厂创建矩形返回 RectangleShape",
                ShapeFactory.create(ToolType.RECTANGLE, 0, 0, black, 2) instanceof RectangleShape);
        check("工厂创建椭圆返回 EllipseShape",
                ShapeFactory.create(ToolType.ELLIPSE, 0, 0, black, 2) instanceof EllipseShape);
        check("工厂创建画笔返回 FreehandShape",
                ShapeFactory.create(ToolType.FREEHAND, 0, 0, black, 2) instanceof FreehandShape);
        checkEquals("工厂保留颜色", black, line.getColor());
        checkEquals("工厂保留线宽", 3, line.getStrokeWidth());
        checkEquals("线宽自动收敛到下限 1",
                1, ShapeFactory.create(ToolType.LINE, 0, 0, black, 0).getStrokeWidth());
        checkThrows("工厂拒绝空的工具类型", new Runnable() {
            @Override
            public void run() {
                ShapeFactory.create(null, 0, 0, Color.BLACK, 2);
            }
        });
        checkThrows("图形拒绝空颜色", new Runnable() {
            @Override
            public void run() {
                new LineShape(0, 0, null, 2);
            }
        });
    }

    private static void testBoundedShapeGeometry() {
        RectangleShape rectangle = new RectangleShape(120, 90, Color.BLACK, 2);
        rectangle.extendTo(30, 20);
        checkEquals("矩形反向拖动包围盒", new Rectangle(30, 20, 90, 70), rectangle.getBounds());
        checkEquals("矩形起点保持不变", 120, rectangle.getStartX());
        checkEquals("矩形终点已更新", 30, rectangle.getEndX());

        LineShape line = new LineShape(5, 5, Color.BLACK, 2);
        line.extendTo(50, 40);
        checkEquals("直线终点 y 坐标", 40, line.getEndY());
        checkEquals("直线包围盒宽度", 45, line.getBounds().width);

        EllipseShape ellipse = new EllipseShape(10, 10, Color.BLACK, 2);
        ellipse.extendTo(50, 30);
        checkEquals("椭圆包围盒", new Rectangle(10, 10, 40, 20), ellipse.getBounds());
        checkEquals("刚创建直线终点等于起点", 0,
                new LineShape(7, 9, Color.BLACK, 1).getBounds().width);
        RectangleShape reverse = new RectangleShape(80, 70, Color.BLACK, 1);
        reverse.extendTo(10, 5);
        checkEquals("反向拖动包围盒宽高非负且正确", new Rectangle(10, 5, 70, 65), reverse.getBounds());
    }

    private static void testFreehandShape() {
        FreehandShape shape = new FreehandShape(10, 10, Color.BLUE, 4);
        shape.extendTo(20, 15);
        shape.extendTo(20, 15);
        shape.extendTo(30, 25);
        checkEquals("画笔忽略相邻重复点", 3, shape.getPointCount());
        checkEquals("画笔第一个点 x 坐标", 10, shape.getPoints().get(0).x);
        checkEquals("画笔最后一个点 y 坐标", 25, shape.getPoints().get(2).y);
        checkThrows("画笔轨迹点列表只读", new Runnable() {
            @Override
            public void run() {
                shape.getPoints().add(new Point(99, 99));
            }
        });
    }

    private static void testShapeRendering() {
        MyShape line = ShapeFactory.create(ToolType.LINE, 5, 5, Color.RED, 3);
        line.extendTo(55, 45);
        check("直线能渲染出非白像素", countNonWhite(renderShape(line, 60, 50)) > 0);

        MyShape rectangle = ShapeFactory.create(ToolType.RECTANGLE, 5, 5, Color.BLUE, 3);
        rectangle.extendTo(55, 45);
        check("矩形能渲染出非白像素", countNonWhite(renderShape(rectangle, 60, 50)) > 0);

        MyShape ellipse = ShapeFactory.create(ToolType.ELLIPSE, 5, 5, Color.GREEN, 3);
        ellipse.extendTo(55, 45);
        check("椭圆能渲染出非白像素", countNonWhite(renderShape(ellipse, 60, 50)) > 0);

        FreehandShape freehand = new FreehandShape(5, 25, Color.MAGENTA, 3);
        freehand.extendTo(20, 10);
        freehand.extendTo(40, 30);
        freehand.extendTo(55, 20);
        check("自由画笔能渲染出非白像素", countNonWhite(renderShape(freehand, 60, 50)) > 0);

        FreehandShape dot = new FreehandShape(30, 30, Color.BLACK, 8);
        BufferedImage dotImage = renderShape(dot, 60, 60);
        check("画笔单击在中心画出圆点", (dotImage.getRGB(30, 30) & 0xFFFFFF) != 0xFFFFFF);
    }

    private static void testDrawingModel() {
        DrawingModel model = new DrawingModel();
        final int[] changes = {0};
        model.addChangeListener(new Runnable() {
            @Override
            public void run() {
                changes[0]++;
            }
        });
        check("新模型是空画布", model.isEmpty());

        MyShape first = ShapeFactory.create(ToolType.LINE, 0, 0, Color.BLACK, 1);
        MyShape second = ShapeFactory.create(ToolType.ELLIPSE, 0, 0, Color.BLACK, 1);
        model.addShape(first);
        model.addShape(second);
        checkEquals("添加两个图形后数量", 2, model.size());
        checkEquals("每次添加触发通知", 2, changes[0]);

        model.removeShape(first);
        checkEquals("移除图形后数量", 1, model.size());
        checkEquals("移除图形触发通知", 3, changes[0]);
        model.removeShape(first);
        checkEquals("移除不存在的图形不通知", 3, changes[0]);

        model.addAllShapes(java.util.Arrays.asList(first, second));
        checkEquals("批量添加忽略已存在的图形", 2, model.size());
        checkEquals("批量添加触发一次通知", 4, changes[0]);
        checkThrows("批量添加拒绝 null 列表", new Runnable() {
            @Override
            public void run() {
                model.addAllShapes(null);
            }
        });

        model.clear();
        check("清空后画布为空", model.isEmpty());
        checkEquals("清空触发通知", 5, changes[0]);
        model.clear();
        checkEquals("重复清空不通知", 5, changes[0]);

        checkThrows("模型图形列表只读", new Runnable() {
            @Override
            public void run() {
                model.getShapes().clear();
            }
        });
    }

    private static void testHistoryManager() {
        DrawingModel model = new DrawingModel();
        HistoryManager history = new HistoryManager();

        MyShape line = ShapeFactory.create(ToolType.LINE, 0, 0, Color.BLACK, 2);
        MyShape ellipse = ShapeFactory.create(ToolType.ELLIPSE, 0, 0, Color.BLACK, 2);
        model.addShape(line);
        history.push(new DrawAction(model, line));
        model.addShape(ellipse);
        history.push(new DrawAction(model, ellipse));

        checkEquals("历史中可撤销两步", 2, history.getUndoCount());
        check("有内容可以撤销", history.canUndo());

        EditAction undone = history.undo();
        checkEquals("撤销返回被撤销的操作", "椭圆", undone.getDescription());
        checkEquals("撤销后画布剩一个图形", 1, model.size());
        checkEquals("撤销后重做栈长度", 1, history.getRedoCount());

        history.undo();
        checkEquals("全部撤销后画布为空", 0, model.size());
        check("撤销栈已空", !history.canUndo());
        checkEquals("重做栈有两步", 2, history.getRedoCount());

        history.redo();
        history.redo();
        checkEquals("重做恢复全部图形", 2, model.size());
        check("重做栈已空", !history.canRedo());

        history.undo();
        MyShape rectangle = ShapeFactory.create(ToolType.RECTANGLE, 0, 0, Color.BLACK, 2);
        model.addShape(rectangle);
        history.push(new DrawAction(model, rectangle));
        check("执行新操作后清空重做栈", !history.canRedo());

        checkEquals("空历史撤销返回 null", null, new HistoryManager().undo());
        checkThrows("历史拒绝空动作", new Runnable() {
            @Override
            public void run() {
                history.push(null);
            }
        });

        final int[] historyChanges = {0};
        HistoryManager watched = new HistoryManager();
        watched.addChangeListener(new Runnable() {
            @Override
            public void run() {
                historyChanges[0]++;
            }
        });
        MyShape watchedShape = ShapeFactory.create(ToolType.LINE, 0, 0, Color.BLACK, 1);
        watched.push(new DrawAction(new DrawingModel(), watchedShape));
        watched.undo();
        watched.redo();
        watched.clear();
        checkEquals("历史变化监听器被触发", 4, historyChanges[0]);
    }

    private static void testClearAction() {
        DrawingModel model = new DrawingModel();
        List<MyShape> originals = new ArrayList<MyShape>();
        for (int i = 0; i < 3; i++) {
            MyShape shape = ShapeFactory.create(ToolType.LINE, i * 10, i * 10, Color.BLACK, 2);
            originals.add(shape);
            model.addShape(shape);
        }
        ClearAction clearAction = new ClearAction(model, new ArrayList<MyShape>(model.getShapes()));
        model.clear();
        HistoryManager history = new HistoryManager();
        history.push(clearAction);
        checkEquals("清空后画布为空", 0, model.size());

        history.undo();
        checkEquals("撤销清空恢复图形数量", 3, model.size());
        checkEquals("撤销清空保持图形顺序", originals.get(0), model.getShapes().get(0));
        checkEquals("清空动作描述", "清空画布", clearAction.getDescription());
        checkEquals("清空动作记录的图形数量", 3, clearAction.getShapeCount());

        history.redo();
        checkEquals("重做清空再次清空画布", 0, model.size());
    }

    private static void testDrawingController() {
        DrawingController controller = new DrawingController();
        checkEquals("默认工具是自由画笔", ToolType.FREEHAND, controller.getTool());
        checkEquals("默认颜色是黑色", Color.BLACK, controller.getColor());
        checkEquals("默认线宽是 3", 3, controller.getStrokeWidth());

        controller.setTool(ToolType.ELLIPSE);
        checkEquals("切换工具", ToolType.ELLIPSE, controller.getTool());
        controller.setColor(Color.RED);
        checkEquals("设置颜色", Color.RED, controller.getColor());
        controller.setStrokeWidth(0);
        checkEquals("线宽下限收敛为 1", 1, controller.getStrokeWidth());
        controller.setStrokeWidth(99);
        checkEquals("线宽上限收敛为 30", 30, controller.getStrokeWidth());
        controller.setStrokeWidth(8);

        final int[] notifications = {0};
        controller.addChangeListener(new Runnable() {
            @Override
            public void run() {
                notifications[0]++;
            }
        });
        controller.setStrokeWidth(8);
        checkEquals("重复设置线宽不通知", 0, notifications[0]);
        controller.setTool(ToolType.LINE);
        checkEquals("切换工具触发通知", 1, notifications[0]);

        checkThrows("控制器拒绝空工具", new Runnable() {
            @Override
            public void run() {
                controller.setTool(null);
            }
        });
        checkThrows("控制器拒绝空颜色", new Runnable() {
            @Override
            public void run() {
                controller.setColor(null);
            }
        });
        checkThrows("控制器拒绝提交空图形", new Runnable() {
            @Override
            public void run() {
                controller.commitShape(null);
            }
        });

        MyShape shape = ShapeFactory.create(controller.getTool(), 10, 10,
                controller.getColor(), controller.getStrokeWidth());
        shape.extendTo(80, 60);
        controller.commitShape(shape);
        checkEquals("提交图形后数量", 1, controller.getShapeCount());
        check("提交图形后可以撤销", controller.canUndo());
        check("新操作后不能重做", !controller.canRedo());

        EditAction undone = controller.undo();
        checkEquals("控制器撤销返回操作对象", shape, ((DrawAction) undone).getShape());
        checkEquals("撤销后画布为空", 0, controller.getShapeCount());
        check("撤销后可以重做", controller.canRedo());

        controller.redo();
        checkEquals("重做后画布恢复", 1, controller.getShapeCount());

        check("空画布清空返回 false", !new DrawingController().clearCanvas());
        check("非空画布清空返回 true", controller.clearCanvas());
        checkEquals("清空后画布为空", 0, controller.getShapeCount());
        controller.undo();
        checkEquals("撤销清空恢复图形", 1, controller.getShapeCount());
    }

    private static void testPngExport() throws Exception {
        DrawingController controller = new DrawingController();
        controller.setColor(new Color(0x1976D2));
        controller.setStrokeWidth(5);
        MyShape rectangle = ShapeFactory.create(ToolType.RECTANGLE, 10, 10,
                controller.getColor(), controller.getStrokeWidth());
        rectangle.extendTo(90, 70);
        controller.commitShape(rectangle);

        File dir = newTempDir();
        File png = new File(dir, "canvas.png");
        controller.savePng(png, 120, 90);
        check("PNG 文件已经生成", png.isFile() && png.length() > 0);

        byte[] header = Files.readAllBytes(png.toPath());
        check("PNG 文件头长度足够", header.length >= 8);
        check("PNG 文件签名正确", (header[0] & 0xFF) == 0x89
                && header[1] == 'P' && header[2] == 'N' && header[3] == 'G');

        BufferedImage decoded = ImageIO.read(png);
        checkEquals("导出图片宽度", 120, decoded.getWidth());
        checkEquals("导出图片高度", 90, decoded.getHeight());
        checkEquals("导出图片是白底", 0xFFFFFF, decoded.getRGB(0, 0) & 0xFFFFFF);
        check("导出图片包含图形像素", countNonWhite(decoded) > 0);

        File nested = new File(dir, "nested" + File.separator + "sub" + File.separator + "canvas.png");
        controller.savePng(nested, 40, 30);
        check("导出时自动创建不存在的目录", nested.isFile());

        checkEquals("空图形列表导出为纯白图", 0, countNonWhite(ImageExporter.renderImage(null, 30, 20)));
        checkEquals("非法宽高按 1 像素处理", 1, ImageExporter.renderImage(null, 0, 0).getWidth());
        checkThrows("导出拒绝空文件", new Runnable() {
            @Override
            public void run() {
                try {
                    ImageExporter.writePng(null, null, 10, 10);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        });
    }

    /** 验证控制器把「模型变化 + 历史变化」合并为一次界面通知。 */
    private static void testControllerNotificationBatching() {
        DrawingController controller = new DrawingController();
        final int[] notifications = {0};
        controller.addChangeListener(new Runnable() {
            @Override
            public void run() {
                notifications[0]++;
            }
        });

        controller.setTool(ToolType.RECTANGLE);
        notifications[0] = 0;
        controller.commitShape(ShapeFactory.create(ToolType.RECTANGLE, 10, 10, Color.BLACK, 2));
        checkEquals("画完一个图形只通知一次", 1, notifications[0]);

        controller.commitShape(ShapeFactory.create(ToolType.LINE, 20, 20, Color.RED, 3));
        checkEquals("再画一个图形再通知一次", 2, notifications[0]);

        notifications[0] = 0;
        controller.undo();
        checkEquals("撤销只通知一次", 1, notifications[0]);

        notifications[0] = 0;
        controller.redo();
        checkEquals("重做只通知一次", 1, notifications[0]);

        notifications[0] = 0;
        controller.clearCanvas();
        checkEquals("清空画布只通知一次", 1, notifications[0]);

        notifications[0] = 0;
        controller.setColor(Color.BLUE);
        checkEquals("切换颜色立即通知一次", 1, notifications[0]);
    }

    private static void testCanvasPanelMouseInteraction() {
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(400, 300);
        checkEquals("画布宽度", 400, panel.getCanvasWidth());
        checkEquals("画布高度", 300, panel.getCanvasHeight());

        final int[] committed = {0};
        panel.setCommitListener(new CanvasPanel.CommitListener() {
            @Override
            public void shapeCommitted(ToolType toolType) {
                committed[0]++;
            }
        });

        controller.setTool(ToolType.RECTANGLE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 20, 20);
        check("按下鼠标后进入绘制状态", panel.isDrawingInProgress());
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 120, 90);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 120, 90);
        checkEquals("拖动后提交一个图形", 1, controller.getShapeCount());
        check("松开鼠标后退出绘制状态", !panel.isDrawingInProgress());
        MyShape rectangle = controller.getShapes().get(0);
        check("矩形工具生成 RectangleShape", rectangle instanceof RectangleShape);
        checkEquals("鼠标拖出的矩形范围", new Rectangle(20, 20, 100, 70),
                ((BoundedShape) rectangle).getBounds());
        check("画布支持撤销刚画好的图形", controller.canUndo());
        checkEquals("提交图形触发一次回调", 1, committed[0]);

        controller.setTool(ToolType.FREEHAND);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 30, 30);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 40, 35);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 50, 45);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 51, 47);
        checkEquals("画笔提交第二个图形", 2, controller.getShapeCount());
        MyShape freehand = controller.getShapes().get(1);
        check("画笔工具生成 FreehandShape", freehand instanceof FreehandShape);
        checkEquals("画笔记录完整轨迹点", 4, ((FreehandShape) freehand).getPointCount());

        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 200, 200);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 200, 200);
        checkEquals("画笔单击留下一个圆点", 3, controller.getShapeCount());

        controller.setTool(ToolType.LINE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 60, 60);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 61, 61);
        checkEquals("拖动距离过短不提交图形", 3, controller.getShapeCount());
        checkEquals("误触不会触发提交回调", 3, committed[0]);

        dispatchRightButtonPress(panel, 10, 10);
        check("忽略右键按下", !panel.isDrawingInProgress());

        // 左键拖动过程中右键被按下又释放，不能提交；随后释放左键才正常提交
        controller.setTool(ToolType.RECTANGLE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 70, 70);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 150, 140);
        dispatchRightButtonRelease(panel, 150, 140);
        checkEquals("拖动中释放右键不会提交图形", 3, controller.getShapeCount());
        check("释放右键后预览仍然保留", panel.isDrawingInProgress());
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 150, 140);
        checkEquals("随后释放左键正常提交", 4, controller.getShapeCount());
        checkEquals("正常提交后回调次数同步增加", 4, committed[0]);

        // 拖出画布范围再拖回起点，仍然算一次有效的绘制
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 200, 200);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 320, 280);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 200, 200);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 200, 200);
        checkEquals("拖出后拖回起点仍然提交", 5, controller.getShapeCount());

        // 取消绘制：丢弃预览，不写入模型，也不触发提交回调
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 300, 280);
        panel.cancelDrawing();
        check("取消绘制后退出绘制状态", !panel.isDrawingInProgress());
        checkEquals("取消绘制不提交图形", 5, controller.getShapeCount());
        checkEquals("取消绘制不触发提交回调", 5, committed[0]);

        controller.undo();
        checkEquals("撤销最后一个图形", 4, controller.getShapeCount());
    }

    private static void testCanvasPanelPainting() {
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(300, 200);

        BufferedImage emptyImage = paintPanel(panel, 300, 200);
        checkEquals("空画布背景是白色", 0xFFFFFF, emptyImage.getRGB(5, 5) & 0xFFFFFF);
        check("空画布显示操作提示文字", countNonWhite(emptyImage) > 0);

        controller.setTool(ToolType.RECTANGLE);
        controller.setColor(Color.RED);
        controller.setStrokeWidth(4);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 20, 20);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 260, 160);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 260, 160);

        BufferedImage drawnImage = paintPanel(panel, 300, 200);
        check("画布绘制出用户图形",
                countNonWhite(drawnImage) > countNonWhite(emptyImage));
    }

    // ------------------------------------------------------------------
    // 扩展功能测试：样式、新图形、选择移动、文字、取色、橡皮擦、插件
    // ------------------------------------------------------------------

    private static void testShapeStyle() {
        ShapeStyle style = new ShapeStyle(Color.RED, 0, LineStyle.DASHED, true, 999);
        checkEquals("样式线宽下限收敛为 1", 1, style.getStrokeWidth());
        checkEquals("样式字号上限收敛为 120", 120, style.getFontSize());
        checkEquals("样式保留颜色", Color.RED, style.getColor());
        checkEquals("样式保留线型", LineStyle.DASHED, style.getLineStyle());
        check("样式保留填充开关", style.isFilled());

        ShapeStyle changed = style.withColor(Color.BLUE).withFilled(false)
                .withFontSize(30).withStrokeWidth(6);
        checkEquals("withColor 生成新对象", Color.BLUE, changed.getColor());
        checkEquals("原样式颜色不被修改", Color.RED, style.getColor());
        check("原样式填充开关不被修改", style.isFilled());
        checkEquals("withStrokeWidth 生效", 6, changed.getStrokeWidth());
        checkEquals("withFontSize 生效", 30, changed.getFontSize());
        checkEquals("withFontSize 下限收敛", 8, style.withFontSize(1).getFontSize());

        ShapeStyle defaults = ShapeStyle.of(Color.GREEN, 4);
        checkEquals("of 默认实线", LineStyle.SOLID, defaults.getLineStyle());
        check("of 默认不填充", !defaults.isFilled());
        checkEquals("of 默认字号 24", 24, defaults.getFontSize());
        checkEquals("相同参数样式相等", ShapeStyle.of(Color.GREEN, 4), defaults);
        checkEquals("相同参数样式 hashCode 一致", ShapeStyle.of(Color.GREEN, 4).hashCode(),
                defaults.hashCode());
        checkThrows("样式拒绝空颜色", new Runnable() {
            @Override
            public void run() {
                new ShapeStyle(null, 3, LineStyle.SOLID, false, 24);
            }
        });
        checkThrows("样式拒绝空线型", new Runnable() {
            @Override
            public void run() {
                new ShapeStyle(Color.RED, 3, null, false, 24);
            }
        });
    }

    private static void testLineStyle() {
        checkEquals("线型共三种", 3, LineStyle.values().length);
        check("实线不是虚线", !LineStyle.SOLID.isDashed());
        check("虚线是虚线", LineStyle.DASHED.isDashed());
        check("点线是虚线", LineStyle.DOTTED.isDashed());
        checkEquals("实线没有虚线数组", null, LineStyle.SOLID.getDashPattern());
        float[] pattern = LineStyle.DASHED.getDashPattern();
        check("虚线提供虚线数组", pattern != null && pattern.length > 0);
        if (pattern != null && pattern.length > 0) {
            pattern[0] = 1234;
            check("虚线数组返回副本", LineStyle.DASHED.getDashPattern()[0] != 1234);
        }
        checkEquals("线型显示名", "实线", LineStyle.SOLID.getDisplayName());
        checkEquals("线型 toString 用显示名", "虚线", LineStyle.DASHED.toString());
    }

    private static void testToolType() {
        checkEquals("工具共 16 种", 16, ToolType.values().length);
        checkEquals("按 R 查找矩形", ToolType.RECTANGLE, ToolType.forShortcut('R'));
        checkEquals("按 V 查找选择", ToolType.SELECT, ToolType.forShortcut('V'));
        checkEquals("按 F 查找二维函数", ToolType.FUNCTION_2D, ToolType.forShortcut('F'));
        checkEquals("按 M 查找三维函数", ToolType.FUNCTION_3D, ToolType.forShortcut('M'));
        checkEquals("按 B 查找三维画笔", ToolType.BRUSH_3D, ToolType.forShortcut('B'));
        checkEquals("未知快捷键返回 null", null, ToolType.forShortcut('Z'));
        check("选择工具不能拖动创建", !ToolType.SELECT.canDragCreate());
        check("文字工具不能拖动创建", !ToolType.TEXT.canDragCreate());
        check("取色器不能拖动创建", !ToolType.EYEDROPPER.canDragCreate());
        check("三维画笔由画布专门处理三维交互", !ToolType.BRUSH_3D.canDragCreate());
        check("画笔工具可以拖动创建", ToolType.FREEHAND.canDragCreate());
        check("橡皮擦可以拖动创建", ToolType.ERASER.canDragCreate());
        check("二维函数工具可以拖动创建", ToolType.FUNCTION_2D.canDragCreate());
        check("三维函数工具可以拖动创建", ToolType.FUNCTION_3D.canDragCreate());
        java.util.Set<Character> shortcuts = new java.util.HashSet<Character>();
        boolean allNamed = true;
        for (ToolType toolType : ToolType.values()) {
            if (toolType.getDisplayName() == null || toolType.getDisplayName().isEmpty()) {
                allNamed = false;
            }
            shortcuts.add(Character.valueOf(toolType.getShortcut()));
        }
        check("所有工具都有中文名", allNamed);
        checkEquals("工具快捷键不重复", ToolType.values().length, shortcuts.size());
    }

    private static void testNewShapeTypes() {
        ShapeStyle style = ShapeStyle.of(Color.RED, 3);

        MyShape arrow = ShapeFactory.create(ToolType.ARROW, 10, 10, style);
        arrow.extendTo(80, 60);
        check("箭头工厂返回 ArrowShape", arrow instanceof ArrowShape);
        checkEquals("箭头包围盒", new Rectangle(10, 10, 70, 50), arrow.getBounds());

        MyShape rounded = ShapeFactory.create(ToolType.ROUNDED_RECTANGLE, 5, 5, style);
        rounded.extendTo(65, 45);
        check("圆角矩形工厂返回 RoundedRectangleShape", rounded instanceof RoundedRectangleShape);
        checkEquals("圆角矩形包围盒", new Rectangle(5, 5, 60, 40), rounded.getBounds());

        MyShape triangle = ShapeFactory.create(ToolType.TRIANGLE, 0, 0, style);
        triangle.extendTo(100, 80);
        check("三角形工厂返回 TriangleShape", triangle instanceof TriangleShape);
        checkEquals("三角形包围盒", new Rectangle(0, 0, 100, 80), triangle.getBounds());

        MyShape diamond = ShapeFactory.create(ToolType.DIAMOND, 20, 30, style);
        diamond.extendTo(120, 90);
        check("菱形工厂返回 DiamondShape", diamond instanceof DiamondShape);
        checkEquals("菱形包围盒", new Rectangle(20, 30, 100, 60), diamond.getBounds());

        MyShape star = ShapeFactory.create(ToolType.STAR, 40, 20, style);
        star.extendTo(140, 120);
        check("五角星工厂返回 StarShape", star instanceof StarShape);
        checkEquals("五角星包围盒", new Rectangle(40, 20, 100, 100), star.getBounds());

        TextShape text = ShapeFactory.createText(30, 40, "MiniDraw",
                new ShapeStyle(Color.BLUE, 2, LineStyle.SOLID, false, 30));
        checkEquals("文字内容", "MiniDraw", text.getText());
        check("文字包围盒有宽度", text.getBounds().width > 0);
        check("文字包围盒有高度", text.getBounds().height > 0);
        int beforeX = text.getBounds().x;
        text.translate(15, 5);
        checkEquals("文字支持平移", beforeX + 15, text.getBounds().x);
        text.extendTo(200, 200);
        checkEquals("文字 extendTo 更新位置", 200, text.getX());

        checkThrows("文字拒绝空白内容", new Runnable() {
            @Override
            public void run() {
                ShapeFactory.createText(10, 10, "   ", ShapeStyle.of(Color.BLACK, 2));
            }
        });
        checkThrows("文字拒绝 null 内容", new Runnable() {
            @Override
            public void run() {
                ShapeFactory.createText(10, 10, null, ShapeStyle.of(Color.BLACK, 2));
            }
        });

        MyShape eraser = ShapeFactory.create(ToolType.ERASER, 10, 10,
                style.withColor(Color.RED));
        check("橡皮擦工厂返回 EraserShape", eraser instanceof EraserShape);
        checkEquals("橡皮擦强制使用白色", Color.WHITE, eraser.getColor());

        checkThrows("工厂拒绝选择工具", new Runnable() {
            @Override
            public void run() {
                ShapeFactory.create(ToolType.SELECT, 10, 10, ShapeStyle.of(Color.BLACK, 2));
            }
        });
        checkThrows("工厂拒绝取色器", new Runnable() {
            @Override
            public void run() {
                ShapeFactory.create(ToolType.EYEDROPPER, 10, 10, ShapeStyle.of(Color.BLACK, 2));
            }
        });
        checkThrows("工厂拒绝空样式", new Runnable() {
            @Override
            public void run() {
                ShapeFactory.create(ToolType.RECTANGLE, 10, 10, null);
            }
        });

        MyShape filledStarShape = ShapeFactory.create(ToolType.STAR, 10, 10,
                new ShapeStyle(Color.ORANGE, 2, LineStyle.SOLID, true, 24));
        filledStarShape.extendTo(140, 120);
        BufferedImage filledStar = renderShape(filledStarShape, 150, 120);
        check("填充五角星渲染出大量像素", countNonWhite(filledStar) > 1000);
    }

    private static void testModelInsertAndIndex() {
        DrawingModel model = new DrawingModel();
        MyShape first = ShapeFactory.create(ToolType.RECTANGLE, 0, 0, Color.BLACK, 2);
        MyShape second = ShapeFactory.create(ToolType.ELLIPSE, 10, 10, Color.RED, 3);
        MyShape third = ShapeFactory.create(ToolType.LINE, 20, 20, Color.BLUE, 4);
        model.addShape(first);
        model.addShape(second);
        model.addShape(1, third);
        checkEquals("按索引插入后的顺序", third, model.getShapes().get(1));
        checkEquals("插入位置计算正确", 1, model.indexOf(third));
        checkEquals("indexOf 未找到返回 -1", -1, model.indexOf(null));
        checkThrows("插入位置为负时报错", new Runnable() {
            @Override
            public void run() {
                model.addShape(-1, ShapeFactory.create(ToolType.RECTANGLE, 0, 0, Color.BLACK, 2));
            }
        });
        checkThrows("插入位置越界时报错", new Runnable() {
            @Override
            public void run() {
                model.addShape(99, ShapeFactory.create(ToolType.RECTANGLE, 0, 0, Color.BLACK, 2));
            }
        });
    }

    private static void testMoveAndDeleteActions() {
        DrawingModel model = new DrawingModel();
        MyShape rectangle = ShapeFactory.create(ToolType.RECTANGLE, 10, 20, Color.RED, 3);
        rectangle.extendTo(60, 70);
        model.addShape(rectangle);

        MoveAction move = new MoveAction(model, rectangle, 15, -5);
        move.redo();
        checkEquals("移动后横坐标", 25, ((BoundedShape) rectangle).getStartX());
        checkEquals("移动后纵坐标", 15, ((BoundedShape) rectangle).getStartY());
        move.undo();
        checkEquals("撤销移动恢复横坐标", 10, ((BoundedShape) rectangle).getStartX());
        checkEquals("移动操作描述", "移动图形", move.getDescription());

        DrawingModel deleteModel = new DrawingModel();
        MyShape a = ShapeFactory.create(ToolType.RECTANGLE, 0, 0, Color.BLACK, 2);
        MyShape b = ShapeFactory.create(ToolType.ELLIPSE, 10, 10, Color.RED, 2);
        MyShape c = ShapeFactory.create(ToolType.LINE, 20, 20, Color.BLUE, 2);
        deleteModel.addShape(a);
        deleteModel.addShape(b);
        deleteModel.addShape(c);
        DeleteAction delete = new DeleteAction(deleteModel, b, 1);
        delete.redo();
        checkEquals("删除后图形数量", 2, deleteModel.size());
        delete.undo();
        checkEquals("撤销删除恢复数量", 3, deleteModel.size());
        checkEquals("撤销删除保持原图层顺序", b, deleteModel.getShapes().get(1));
        checkEquals("删除操作描述", "删除图形", delete.getDescription());

        DrawingController controller = new DrawingController();
        controller.commitShape(ShapeFactory.create(ToolType.RECTANGLE, 30, 30, Color.BLACK, 2));
        MyShape committed = controller.getShapes().get(0);
        checkEquals("移动提交成功", true, controller.commitMove(committed, 5, 5));
        check("移动后可以撤销", controller.canUndo());
        checkEquals("移动 0 像素不产生历史", false, controller.commitMove(committed, 0, 0));
        checkEquals("删除图形返回 true", true, controller.deleteShape(committed));
        checkEquals("删除后数量", 0, controller.getShapeCount());
    }

    private static void testUiPanels() {
        DrawingController controller = new DrawingController();

        ToolBarPanel toolBar = new ToolBarPanel(controller);
        checkEquals("工具栏包含 16 个工具按钮", 16, toolBar.getComponentCount());
        toolBar.getToolButton(ToolType.STAR).doClick();
        checkEquals("点击星形按钮切换工具", ToolType.STAR, controller.getTool());
        check("工具栏同步选中状态", toolBar.getToolButton(ToolType.STAR).isSelected());
        controller.setTool(ToolType.ELLIPSE);
        check("工具栏跟随控制器刷新", toolBar.getToolButton(ToolType.ELLIPSE).isSelected());

        RecordingActions actions = new RecordingActions();
        OptionsBarPanel optionsBar = new OptionsBarPanel(controller, actions);
        check("初始状态撤销按钮禁用", !optionsBar.getUndoButton().isEnabled());
        controller.commitShape(ShapeFactory.create(ToolType.RECTANGLE, 5, 5, Color.BLACK, 2));
        check("提交图形后撤销按钮可用", optionsBar.getUndoButton().isEnabled());
        optionsBar.getUndoButton().doClick();
        checkEquals("点击撤销按钮调用界面动作", 1, actions.undoCalls);
        optionsBar.getSaveButton().doClick();
        checkEquals("点击保存按钮调用界面动作", 1, actions.saveCalls);
    }

    private static void testCanvasSelectionMoveDelete() {
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(400, 300);
        final List<String> statuses = new ArrayList<String>();
        panel.setStatusListener(new CanvasPanel.StatusListener() {
            @Override
            public void showStatus(String message) {
                statuses.add(message);
            }
        });

        controller.setTool(ToolType.RECTANGLE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 30, 30);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 130, 100);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 130, 100);
        MyShape rectangle = controller.getShapes().get(0);

        controller.setTool(ToolType.SELECT);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 60, 30);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 60, 30);
        check("点击图形后处于选中状态", panel.hasSelection());

        Rectangle before = rectangle.getBounds();
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 60, 30);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 110, 80);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 110, 80);
        checkEquals("拖动后图形位置变化", before.x + 50, rectangle.getBounds().x);
        check("移动后状态栏有提示", statuses.size() > 0
                && statuses.get(statuses.size() - 1).length() > 0);

        controller.undo();
        checkEquals("撤销移动恢复原位置", before.x, rectangle.getBounds().x);
        controller.redo();
        checkEquals("重做移动再次改变位置", before.x + 50, rectangle.getBounds().x);

        check("删除选中图形成功", panel.deleteSelected());
        checkEquals("删除后画布为空", 0, controller.getShapeCount());
        check("删除后没有选中图形", !panel.hasSelection());
        controller.undo();
        checkEquals("撤销删除恢复图形", 1, controller.getShapeCount());
        checkEquals("撤销删除恢复图层顺序", rectangle, controller.getShapes().get(0));
    }

    private static void testCanvasTextTool() {
        final DrawingController controller = new DrawingController();
        final CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(400, 300);
        final List<String> statuses = new ArrayList<String>();
        panel.setStatusListener(new CanvasPanel.StatusListener() {
            @Override
            public void showStatus(String message) {
                statuses.add(message);
            }
        });

        controller.setTool(ToolType.TEXT);
        panel.setTextInputProvider(new CanvasPanel.TextInputProvider() {
            @Override
            public String requestText() {
                return "  测试文字  ";
            }
        });
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 50, 50);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 50, 50);
        checkEquals("文字工具提交一个图形", 1, controller.getShapeCount());
        check("文字工具生成 TextShape", controller.getShapes().get(0) instanceof TextShape);
        checkEquals("文字内容已去除首尾空白", "测试文字",
                ((TextShape) controller.getShapes().get(0)).getText());

        final int[] before = {controller.getShapeCount()};
        panel.setTextInputProvider(new CanvasPanel.TextInputProvider() {
            @Override
            public String requestText() {
                return null;
            }
        });
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 150, 150);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 150, 150);
        checkEquals("取消输入不新增图形", before[0], controller.getShapeCount());
        check("取消输入时状态栏有提示", statuses.size() > 0
                && statuses.get(statuses.size() - 1).contains("取消"));
    }

    private static void testCanvasEyedropper() {
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(200, 200);

        controller.setTool(ToolType.FREEHAND);
        controller.setColor(Color.BLACK);
        controller.setStrokeWidth(20);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 50, 50);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 50, 50);

        controller.setTool(ToolType.EYEDROPPER);
        controller.setColor(Color.BLUE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 50, 50);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 50, 50);
        checkEquals("取色器取到黑色", 0x000000, controller.getColor().getRGB() & 0xFFFFFF);
        checkEquals("取色不新增图形", 1, controller.getShapeCount());
    }

    private static void testCanvasEraser() {
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(300, 200);

        controller.setColor(Color.RED);
        controller.setStrokeWidth(10);
        controller.setTool(ToolType.RECTANGLE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 20, 20);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 120, 100);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 120, 100);
        int before = countNonWhite(paintPanel(panel, 300, 200));

        controller.setTool(ToolType.ERASER);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 25, 20);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 60, 20);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 115, 20);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 115, 20);
        checkEquals("橡皮擦提交一个图形", 2, controller.getShapeCount());
        check("橡皮擦生成 EraserShape", controller.getShapes().get(1) instanceof EraserShape);
        checkEquals("橡皮擦笔迹为白色", Color.WHITE, controller.getShapes().get(1).getColor());
        int after = countNonWhite(paintPanel(panel, 300, 200));
        check("橡皮擦覆盖后非白像素减少", after < before);
    }

    private static void testCanvasGridAndOverlay() {
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(200, 150);
        check("网格默认关闭", !controller.isGridVisible());
        int blank = countNonWhite(paintPanel(panel, 200, 150));

        controller.setGridVisible(true);
        int withGrid = countNonWhite(paintPanel(panel, 200, 150));
        check("开启网格后非白像素明显增加", withGrid > blank + 100);

        panel.addOverlay(new CanvasOverlay() {
            @Override
            public void paintOverlay(Graphics2D g, int width, int height) {
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, 100, 50);
            }
        });
        checkEquals("叠加层数量", 1, panel.getOverlayCount());
        int withOverlay = countNonWhite(paintPanel(panel, 200, 150));
        check("叠加层参与绘制", withOverlay > withGrid + 1000);
        CanvasOverlay overlay = new CanvasOverlay() {
            @Override
            public void paintOverlay(Graphics2D g, int width, int height) {
                // 空叠加层：用于测试移除
            }
        };
        panel.addOverlay(overlay);
        checkEquals("可以添加多个叠加层", 2, panel.getOverlayCount());
        check("移除叠加层成功", panel.removeOverlay(overlay));
        checkEquals("移除后叠加层数量", 1, panel.getOverlayCount());
        checkThrows("叠加层拒绝 null", new Runnable() {
            @Override
            public void run() {
                panel.addOverlay(null);
            }
        });
    }

    private static void testPluginFramework() {
        PluginManager manager = new PluginManager();
        checkEquals("新注册表没有插件", 0, manager.getPluginCount());
        checkThrows("注册表拒绝 null 插件", new Runnable() {
            @Override
            public void run() {
                manager.register(null);
            }
        });
        checkThrows("安装插件拒绝 null 上下文", new Runnable() {
            @Override
            public void run() {
                manager.installAll(null);
            }
        });

        RandomShapesPlugin randomPlugin = new RandomShapesPlugin();
        WatermarkPlugin watermarkPlugin = new WatermarkPlugin();
        checkEquals("随机图形插件名称", "随机图形", randomPlugin.getName());
        checkEquals("水印插件名称", "水印", watermarkPlugin.getName());
        manager.register(randomPlugin);
        manager.register(watermarkPlugin);
        manager.register(randomPlugin);
        checkEquals("重复注册同一插件被忽略", 2, manager.getPluginCount());
        checkEquals("插件列表只读数量", 2, manager.getPlugins().size());

        TestContext context = new TestContext();
        manager.installAll(context);
        checkEquals("插件安装两个菜单项", 2, context.actionNames.size());
        checkEquals("随机图形插件菜单名称", "随机生成图形", context.actionNames.get(0));
        checkEquals("水印插件菜单名称", "添加水印", context.actionNames.get(1));

        context.actions.get(0).run();
        checkEquals("随机图形插件生成 7 个图形", 7, context.controller.getShapeCount());
        check("随机图形插件给出状态提示", !context.statuses.isEmpty());

        context.actions.get(1).run();
        checkEquals("水印插件添加一个叠加层", 1, context.canvasPanel.getOverlayCount());
        context.actions.get(1).run();
        checkEquals("水印不会重复添加", 1, context.canvasPanel.getOverlayCount());
        check("重复添加水印有提示",
                context.statuses.get(context.statuses.size() - 1).contains("已经添加"));

        PluginManager defaults = PluginManager.createDefault();
        checkEquals("默认插件注册表包含三个内置插件", 3, defaults.getPluginCount());
    }

    private static void testMathExpression() {
        MathExpression poly = MathExpression.compile("-x^2 + 2x + 1");
        check("一元二次表达式求值 -x^2 = -(x^2)",
                Math.abs(poly.evaluate(3.0) - (-9.0 + 6.0 + 1.0)) < 1e-9);

        MathExpression rightAssoc = MathExpression.compile("2^3^2");
        check("幂运算右结合 2^(3^2) = 512",
                Math.abs(rightAssoc.evaluate(0.0) - 512.0) < 1e-9);

        MathExpression negExp = MathExpression.compile("2^-x");
        check("指数负号 2^-3 = 0.125",
                Math.abs(negExp.evaluate(3.0) - 0.125) < 1e-9);

        MathExpression implicit = MathExpression.compile("2pi + (x+1)(x-1) + 3sin(0)");
        check("隐式乘法 2pi + (x+1)(x-1)",
                Math.abs(implicit.evaluate(3.0) - (2 * Math.PI + 8.0)) < 1e-9);

        MathExpression sincExpr = MathExpression.compile("sinc(sqrt(x^2 + y^2))");
        check("sinc(0) 极限值为 1",
                Math.abs(sincExpr.evaluate(0.0, 0.0) - 1.0) < 1e-9);
        check("二元函数求值正确",
                Math.abs(sincExpr.evaluate(3.0, 4.0) - (Math.sin(5.0) / 5.0)) < 1e-9);

        MathExpression binaryFuncs = MathExpression.compile("hypot(x, y) + max(x, y) - min(x, y)");
        check("双参数函数 hypot/max/min 求值",
                Math.abs(binaryFuncs.evaluate(3.0, 4.0) - (5.0 + 4.0 - 3.0)) < 1e-9);

        MathExpression divZero = MathExpression.compile("1 / x");
        check("除以 0 返回 NaN 不崩溃", Double.isNaN(divZero.evaluate(0.0)));

        checkThrows("空表达式报错", new Runnable() {
            @Override
            public void run() {
                MathExpression.compile("   ");
            }
        });
        checkThrows("未知函数名报错", new Runnable() {
            @Override
            public void run() {
                MathExpression.compile("foo(x)");
            }
        });
        checkThrows("括号不匹配报错", new Runnable() {
            @Override
            public void run() {
                MathExpression.compile("sin(x + 1");
            }
        });
    }

    private static void testFunction2DShape() {
        ShapeStyle unfilledStyle = new ShapeStyle(Color.BLUE, 3, LineStyle.SOLID, false, 24);
        ShapeStyle filledStyle = unfilledStyle.withFilled(true);
        Function2DConfig cartCfg = Function2DConfig.cartesian("sin(x) + 0.5*cos(3*x)",
                -2 * Math.PI, 2 * Math.PI);

        Function2DShape shapeUnfilled = ShapeFactory.createFunction2D(10, 10, unfilledStyle, cartCfg);
        shapeUnfilled.extendTo(260, 180);
        checkEquals("二维函数工具类型", ToolType.FUNCTION_2D, shapeUnfilled.getToolType());
        BufferedImage imgUnfilled = renderShape(shapeUnfilled, 280, 200);
        int pixelsUnfilled = countNonWhite(imgUnfilled);
        check("二维显函数成功渲染像素", pixelsUnfilled > 400);

        Function2DShape shapeFilled = ShapeFactory.createFunction2D(10, 10, filledStyle, cartCfg);
        shapeFilled.extendTo(260, 180);
        int pixelsFilled = countNonWhite(renderShape(shapeFilled, 280, 200));
        check("二维函数开启填充后渲染定积分阴影面积", pixelsFilled > pixelsUnfilled + 200);

        // 极坐标与参数方程渲染
        Function2DShape polarShape = ShapeFactory.createFunction2D(10, 10, unfilledStyle,
                Function2DConfig.polar("1 - sin(t)", 0, 2 * Math.PI));
        polarShape.extendTo(220, 180);
        check("极坐标心形线成功渲染", countNonWhite(renderShape(polarShape, 240, 200)) > 300);

        Function2DShape paramShape = ShapeFactory.createFunction2D(10, 10, filledStyle,
                Function2DConfig.parametric("sin(3*t)", "sin(4*t)", 0, 2 * Math.PI));
        paramShape.extendTo(220, 180);
        check("参数方程利萨如图形成功渲染", countNonWhite(renderShape(paramShape, 240, 200)) > 300);

        // 反比例函数含渐近线不崩溃
        Function2DShape hyperbola = ShapeFactory.createFunction2D(10, 10, unfilledStyle,
                Function2DConfig.cartesian("1 / x", -5.0, 5.0));
        hyperbola.extendTo(220, 180);
        check("含间断点函数正常渲染", countNonWhite(renderShape(hyperbola, 240, 200)) > 200);

        // 内置预设全部可用
        check("内置二维函数预设数量充足", Function2DConfig.presets().size() >= 10);

        // 控制器修改二维函数配置可撤销与重做
        DrawingController controller = new DrawingController();
        controller.commitShape(shapeUnfilled);
        Function2DConfig newCfg = Function2DConfig.cartesian("cos(x)", -Math.PI, Math.PI);
        controller.commitUpdateFunction2D(shapeUnfilled, cartCfg, newCfg);
        checkEquals("修改二维函数配置生效", "cos(x)", shapeUnfilled.getConfig().getPrimaryExpression());
        controller.undo();
        checkEquals("撤销恢复原二维函数配置", cartCfg.getPrimaryExpression(),
                shapeUnfilled.getConfig().getPrimaryExpression());
        controller.redo();
        checkEquals("重做恢复新二维函数配置", "cos(x)",
                shapeUnfilled.getConfig().getPrimaryExpression());
    }

    private static void testFunction3DShape() {
        ShapeStyle style = new ShapeStyle(new Color(0x1565C0), 2, LineStyle.SOLID, true, 24);
        Function3DConfig cfg = Function3DConfig.surface("sinc(sqrt(x^2 + y^2))", -8.0, 8.0, -8.0, 8.0);
        Function3DShape shape3D = ShapeFactory.createFunction3D(10, 10, style, cfg);
        shape3D.extendTo(280, 220);
        checkEquals("三维函数工具类型", ToolType.FUNCTION_3D, shape3D.getToolType());

        BufferedImage imgSpectrum = renderShape(shape3D, 300, 240);
        int spectrumPixels = countNonWhite(imgSpectrum);
        check("三维彩虹渐变曲面渲染出大量像素", spectrumPixels > 2000);

        Function3DShape wireShape = ShapeFactory.createFunction3D(10, 10,
                style.withFilled(false), cfg.withColorMode(Function3DConfig.ColorMode.WIREFRAME));
        wireShape.extendTo(280, 220);
        int wirePixels = countNonWhite(renderShape(wireShape, 300, 240));
        check("三维线框模式正常渲染", wirePixels > 500);

        // 旋转视角与画布右键拖拽交互
        DrawingController controller = new DrawingController();
        CanvasPanel panel = new CanvasPanel(controller);
        panel.setSize(400, 300);
        controller.setTool(ToolType.FUNCTION_3D);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 40, 30);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 320, 250);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 320, 250);
        checkEquals("拖拽绘制三维函数提交一个图形", 1, controller.getShapeCount());
        Function3DShape drawn3D = (Function3DShape) controller.getShapes().get(0);
        double oldYaw = drawn3D.getConfig().getYawDegrees();

        // 在三维图形上右键拖动旋转视角
        dispatchRightButtonPress(panel, 150, 140);
        MouseEvent dragRight = new MouseEvent(panel, MouseEvent.MOUSE_DRAGGED,
                System.currentTimeMillis(), InputEvent.BUTTON3_DOWN_MASK, 200, 160, 1, false,
                MouseEvent.BUTTON3);
        panel.dispatchEvent(dragRight);
        dispatchRightButtonRelease(panel, 200, 160);
        check("画布右键拖动改变了三维曲面旋转角",
                Math.abs(drawn3D.getConfig().getYawDegrees() - oldYaw) > 5.0);
        controller.undo();
        check("撤销三维视角旋转恢复原角度",
                Math.abs(drawn3D.getConfig().getYawDegrees() - oldYaw) < 1e-6);

        // 在 FUNCTION_3D 工具下，直接左键在已有三维图上拖动也可以旋转视角
        controller.setTool(ToolType.FUNCTION_3D);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 160, 140);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 220, 170);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 220, 170);
        checkEquals("在已有三维图内左键拖动不新建重复图形", 1, controller.getShapeCount());
        check("在已有三维图内左键拖动直接旋转三维视角",
                Math.abs(drawn3D.getConfig().getYawDegrees() - oldYaw) > 10.0);
        controller.undo();
        check("撤销左键三维视角旋转恢复原角度",
                Math.abs(drawn3D.getConfig().getYawDegrees() - oldYaw) < 1e-6);

        // 使用三维画笔（BRUSH_3D）在三维函数曲面上作画
        controller.setTool(ToolType.BRUSH_3D);
        controller.setBrush3DMode(Brush3DMode.SURFACE_SNAP);
        controller.setColor(Color.RED);
        controller.setStrokeWidth(4);
        checkEquals("作画前三维空间笔迹数为 0", 0, drawn3D.getStroke3DCount());
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 130, 120);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 165, 135);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 210, 155);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 210, 155);
        checkEquals("三维画笔提交一笔三维轨迹", 1, drawn3D.getStroke3DCount());
        Stroke3D stroke3d = drawn3D.getStrokes3D().get(0);
        check("三维笔迹包含多个三维空间坐标点", stroke3d.getPointCount() >= 3);
        check("三维笔迹点保存在归一化三维空间 [-1.2, 1.2]^3 内",
                Math.abs(stroke3d.getPoints().get(0).getNx()) <= 1.2
                        && Math.abs(stroke3d.getPoints().get(0).getNy()) <= 1.2
                        && Math.abs(stroke3d.getPoints().get(0).getNz()) <= 1.2);

        // 切换视角垂直平面模式再画第二笔三维笔迹，并验证滚轮推拉深度 d 在三维空间上的渲染差异
        controller.setBrush3DMode(Brush3DMode.VIEW_PLANE);
        controller.setPlaneDepth3D(-0.45);
        BufferedImage planeFrontImg = renderShape(drawn3D, 360, 280);
        controller.setPlaneDepth3D(0.45);
        BufferedImage planeBackImg = renderShape(drawn3D, 360, 280);
        boolean planeDepthDiffers = false;
        for (int y = 0; y < 280 && !planeDepthDiffers; y += 2) {
            for (int x = 0; x < 360; x += 2) {
                if (planeFrontImg.getRGB(x, y) != planeBackImg.getRGB(x, y)) {
                    planeDepthDiffers = true;
                    break;
                }
            }
        }
        check("视角垂直平面模式下推拉深度 d 在 3D 空间渲染上有明显体现", planeDepthDiffers);

        controller.setPlaneDepth3D(0.25);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 120, 110);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 190, 170);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 190, 170);
        checkEquals("三维空间累计保存两笔三维轨迹", 2, drawn3D.getStroke3DCount());

        // 在三维空间内使用「直线」「箭头」「五角星」工具直接作画，验证它们也能被保存到 3D 空间并随视角旋转
        controller.setBrush3DMode(Brush3DMode.HORIZONTAL_Z);
        controller.setPlaneDepth3D(0.10);
        controller.setTool(ToolType.LINE);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 110, 100);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 230, 180);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 230, 180);
        checkEquals("直线工具在三维空间内提交一条三维直线", 3, drawn3D.getStroke3DCount());
        checkEquals("三维直线工具类型记录为 LINE",
                ToolType.LINE, drawn3D.getStrokes3D().get(2).getToolType());

        controller.setTool(ToolType.ARROW);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 115, 175);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 235, 115);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 235, 115);
        checkEquals("箭头工具在三维空间内提交一条三维箭头", 4, drawn3D.getStroke3DCount());
        Stroke3D arrow3D = drawn3D.getStrokes3D().get(3);
        checkEquals("三维箭头工具类型记录为 ARROW", ToolType.ARROW, arrow3D.getToolType());
        check("三维箭头包含三维翼线子路径", !arrow3D.getExtraPaths().isEmpty());

        controller.setFilled(true);
        controller.setTool(ToolType.STAR);
        dispatchMouse(panel, MouseEvent.MOUSE_PRESSED, 130, 110);
        dispatchMouse(panel, MouseEvent.MOUSE_DRAGGED, 210, 190);
        dispatchMouse(panel, MouseEvent.MOUSE_RELEASED, 210, 190);
        checkEquals("五角星工具在三维空间内提交一个三维五角星", 5, drawn3D.getStroke3DCount());
        check("三维五角星为闭合三维多边形", drawn3D.getStrokes3D().get(4).isClosed());

        // 旋转三维视角后，保存在三维空间的所有笔迹与直线/箭头/五角星依然完整保留并随曲面同步投影渲染
        drawn3D.rotateAngles(45.0, -15.0);
        checkEquals("旋转三维视角后所有三维图形不丢失", 5, drawn3D.getStroke3DCount());
        BufferedImage renderedWith3DStrokes = renderShape(drawn3D, 360, 280);
        check("三维曲面、基准平面与三维直线/箭头/五角星联合深度排序正常渲染",
                countNonWhite(renderedWith3DStrokes) > 2000);

        // 撤销与重做三维空间图形
        controller.undo();
        checkEquals("撤销后移除最后一个三维五角星", 4, drawn3D.getStroke3DCount());
        controller.redo();
        checkEquals("重做后恢复最后一个三维五角星", 5, drawn3D.getStroke3DCount());

        // 测试 Z 轴手动范围调节、X/Y/Z 轴刻度开关与光标坐标显示开关
        Function3DConfig manualZCfg = cfg.withZRange(false, -2.5, 3.5).withShowTicks(true);
        drawn3D.setConfig(manualZCfg);
        check("手动设置 Z 轴下界生效", Math.abs(drawn3D.getEffectiveZMin() - (-2.5)) < 1e-6);
        check("手动设置 Z 轴上界生效", Math.abs(drawn3D.getEffectiveZMax() - 3.5) < 1e-6);
        check("三维世界坐标转换 toWorldX(0)=0", Math.abs(drawn3D.toWorldX(0.0)) < 1e-6);
        check("三维世界坐标转换 toWorldZ(0)=0.5", Math.abs(drawn3D.toWorldZ(0.0) - 0.5) < 1e-6);

        controller.setAxisTicksVisible(false);
        check("控制器关闭轴刻度显示", !controller.isAxisTicksVisible());
        controller.setAxisTicksVisible(true);
        check("控制器开启轴刻度显示", controller.isAxisTicksVisible());

        controller.setCursorCoordsVisible(false);
        check("控制器关闭光标坐标显示", !controller.isCursorCoordsVisible());
        controller.setCursorCoordsVisible(true);
        check("控制器开启光标坐标显示", controller.isCursorCoordsVisible());

        // 函数展板插件测试
        TestContext ctx = new TestContext();
        FunctionPlotPlugin plotPlugin = new FunctionPlotPlugin();
        plotPlugin.install(ctx);
        checkEquals("函数展板插件注册菜单项", 1, ctx.actions.size());
        ctx.actions.get(0).run();
        checkEquals("函数展板插件一键生成 3 个函数图（2D + 3D）", 3, ctx.controller.getShapeCount());
    }

    private static final class RecordingActions implements DrawingActions {
        private int undoCalls;
        private int redoCalls;
        private int clearCalls;
        private int saveCalls;

        @Override
        public void undo() {
            undoCalls++;
        }

        @Override
        public void redo() {
            redoCalls++;
        }

        @Override
        public void clearCanvas() {
            clearCalls++;
        }

        @Override
        public void savePng() {
            saveCalls++;
        }
    }

    private static final class TestContext implements MiniDrawContext {
        private final DrawingController controller = new DrawingController();
        private final CanvasPanel canvasPanel = new CanvasPanel(controller);
        private final List<String> actionNames = new ArrayList<String>();
        private final List<Runnable> actions = new ArrayList<Runnable>();
        private final List<String> statuses = new ArrayList<String>();

        @Override
        public DrawingController getController() {
            return controller;
        }

        @Override
        public CanvasPanel getCanvasPanel() {
            return canvasPanel;
        }

        @Override
        public void addMenuAction(String name, Runnable action) {
            actionNames.add(name);
            actions.add(action);
        }

        @Override
        public void addOverlay(CanvasOverlay overlay) {
            canvasPanel.addOverlay(overlay);
        }

        @Override
        public void showStatus(String message) {
            statuses.add(message);
        }
    }

    // ------------------------------------------------------------------
    // 事件与绘制辅助方法
    // ------------------------------------------------------------------

    private static void dispatchMouse(Component target, int eventId, int x, int y) {
        int modifiers = 0;
        int button = MouseEvent.NOBUTTON;
        if (eventId == MouseEvent.MOUSE_PRESSED) {
            modifiers = InputEvent.BUTTON1_DOWN_MASK;
            button = MouseEvent.BUTTON1;
        } else if (eventId == MouseEvent.MOUSE_RELEASED) {
            // 真实释放事件不带 BUTTON1_DOWN_MASK，这里保持一致
            modifiers = 0;
            button = MouseEvent.BUTTON1;
        } else if (eventId == MouseEvent.MOUSE_DRAGGED) {
            modifiers = InputEvent.BUTTON1_DOWN_MASK;
        }
        MouseEvent event = new MouseEvent(target, eventId, System.currentTimeMillis(),
                modifiers, x, y, 1, false, button);
        target.dispatchEvent(event);
    }

    private static void dispatchRightButtonPress(Component target, int x, int y) {
        MouseEvent event = new MouseEvent(target, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), InputEvent.BUTTON3_DOWN_MASK, x, y, 1, false,
                MouseEvent.BUTTON3);
        target.dispatchEvent(event);
    }

    private static void dispatchRightButtonRelease(Component target, int x, int y) {
        MouseEvent event = new MouseEvent(target, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON3);
        target.dispatchEvent(event);
    }

    private static BufferedImage paintPanel(CanvasPanel panel, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            panel.paint(g);
        } finally {
            g.dispose();
        }
        return image;
    }
}
