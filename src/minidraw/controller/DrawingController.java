package minidraw.controller;

import minidraw.io.ImageExporter;
import minidraw.model.AddStroke3DAction;
import minidraw.model.ClearAction;
import minidraw.model.DeleteAction;
import minidraw.model.DrawAction;
import minidraw.model.DrawingModel;
import minidraw.model.EditAction;
import minidraw.model.HistoryManager;
import minidraw.model.MoveAction;
import minidraw.model.UpdateFunctionAction;
import minidraw.shape.Brush3DMode;
import minidraw.shape.Function2DConfig;
import minidraw.shape.Function2DShape;
import minidraw.shape.Function3DConfig;
import minidraw.shape.Function3DShape;
import minidraw.shape.LineStyle;
import minidraw.shape.MyShape;
import minidraw.shape.ShapeFactory;
import minidraw.shape.ShapeStyle;
import minidraw.shape.Stroke3D;
import minidraw.shape.ToolType;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 画图工具的业务门面（Facade）。
 *
 * <p>界面层只认识这一个类：所有对画布、工具、颜色、线宽、线型、填充、
 * 字号、网格开关以及历史记录的操作都通过它完成；它内部再协调模型与
 * 历史管理器。这样界面代码不会直接依赖数据结构的细节，模型层也完全
 * 不认识 Swing。</p>
 *
 * <p>控制器还维护一组「状态变化监听器」：当画布内容或当前工具、颜色、
 * 线宽、线型、填充、字号、网格开关、撤销状态发生变化时通知界面刷新。
 * 监听器在 Swing 的事件线程中同步执行，界面实现里只做刷新，不执行耗时操作。</p>
 */
public class DrawingController {

    /** 线宽下限（像素）。 */
    public static final int MIN_STROKE_WIDTH = 1;

    /** 线宽上限（像素）。 */
    public static final int MAX_STROKE_WIDTH = 30;

    /** 文字字号下限（像素）。 */
    public static final int MIN_FONT_SIZE = 12;

    /** 文字字号上限（像素）。 */
    public static final int MAX_FONT_SIZE = 72;

    private final DrawingModel model = new DrawingModel();
    private long revision;
    public long getRevision() { return revision; }

    public void replaceDocument(List<MyShape> shapes) {
        beginBatch();
        try {
            model.clear();
            model.addAllShapes(shapes);
            history.clear();
            revision++;
            changedDuringBatch = true;
        } finally { endBatch(); }
    }

    public void change(String name, Runnable apply, Runnable reverse) {
        apply.run();
        history.push(new EditAction() {
            public String getDescription() { return name; }
            public void redo() { apply.run(); }
            public void undo() { reverse.run(); }
        });
    }

    private final HistoryManager history = new HistoryManager();
    private final List<Runnable> listeners = new ArrayList<Runnable>();

    private ToolType tool = ToolType.FREEHAND;
    private Color color = Color.BLACK;
    private int strokeWidth = 3;
    private LineStyle lineStyle = LineStyle.SOLID;
    private boolean filled;
    private int fontSize = 24;
    private boolean gridVisible;
    private boolean axisTicksVisible = true;
    private boolean cursorCoordsVisible = true;
    private Function2DConfig function2DConfig = Function2DConfig.defaultConfig();
    private Function3DConfig function3DConfig = Function3DConfig.defaultConfig();
    private Brush3DMode brush3DMode = Brush3DMode.SURFACE_SNAP;
    private double planeDepth3D = 0.0;

    /** 批量更新标记：批量期间只记录「发生过变化」，结束后统一通知一次。 */
    private boolean batchUpdating;
    private boolean changedDuringBatch;

    public DrawingController() {
        model.addChangeListener(new Runnable() {
            @Override
            public void run() {
                fireChanged();
            }
        });
        history.addChangeListener(new Runnable() {
            @Override
            public void run() {
                revision++;
                fireChanged();
            }
        });
    }

    /** 当前选中的绘图工具。 */
    public ToolType getTool() {
        return tool;
    }

    /** 切换绘图工具；传入 null 会抛出异常。 */
    public void setTool(ToolType tool) {
        if (tool == null) {
            throw new IllegalArgumentException("绘图工具不能为空");
        }
        if (tool == this.tool) {
            return;
        }
        this.tool = tool;
        fireChanged();
    }

    /** 当前绘制颜色。 */
    public Color getColor() {
        return color;
    }

    /** 设置绘制颜色；传入 null 会抛出异常。 */
    public void setColor(Color color) {
        if (color == null) {
            throw new IllegalArgumentException("颜色不能为空");
        }
        if (color.equals(this.color)) {
            return;
        }
        this.color = color;
        fireChanged();
    }

    /** 当前线宽（像素）。 */
    public int getStrokeWidth() {
        return strokeWidth;
    }

    /**
     * 设置线宽，超出 1-30 范围时自动收敛到边界值。
     * 线宽只影响之后绘制的图形，已经画好的图形保持原样。
     */
    public void setStrokeWidth(int width) {
        int clamped = Math.max(MIN_STROKE_WIDTH, Math.min(MAX_STROKE_WIDTH, width));
        if (clamped == strokeWidth) {
            return;
        }
        strokeWidth = clamped;
        fireChanged();
    }

    /** 当前线型（实线/虚线/点线）。 */
    public LineStyle getLineStyle() {
        return lineStyle;
    }

    /** 设置线型；传入 null 会抛出异常。 */
    public void setLineStyle(LineStyle lineStyle) {
        if (lineStyle == null) {
            throw new IllegalArgumentException("线型不能为空");
        }
        if (lineStyle == this.lineStyle) {
            return;
        }
        this.lineStyle = lineStyle;
        fireChanged();
    }

    /** 新图形是否使用填充。 */
    public boolean isFilled() {
        return filled;
    }

    /** 设置是否填充，只影响之后绘制的图形。 */
    public void setFilled(boolean filled) {
        if (filled == this.filled) {
            return;
        }
        this.filled = filled;
        fireChanged();
    }

    /** 当前文字字号（像素）。 */
    public int getFontSize() {
        return fontSize;
    }

    /** 设置文字字号，超出 12-72 范围时自动收敛到边界值。 */
    public void setFontSize(int fontSize) {
        int clamped = Math.max(MIN_FONT_SIZE, Math.min(MAX_FONT_SIZE, fontSize));
        if (clamped == this.fontSize) {
            return;
        }
        this.fontSize = clamped;
        fireChanged();
    }

    /** 画布是否显示参考网格（网格只用于编辑提示，不会导出到 PNG）。 */
    public boolean isGridVisible() {
        return gridVisible;
    }

    /** 设置是否显示网格。 */
    public void setGridVisible(boolean gridVisible) {
        if (gridVisible == this.gridVisible) {
            return;
        }
        this.gridVisible = gridVisible;
        fireChanged();
    }

    /** 是否在画布上显示二维/三维函数的 X、Y、Z 轴范围与刻度数值。 */
    public boolean isAxisTicksVisible() {
        return axisTicksVisible;
    }

    /** 设置是否在画布上显示函数的 X、Y、Z 轴范围与刻度数值。 */
    public void setAxisTicksVisible(boolean axisTicksVisible) {
        if (axisTicksVisible == this.axisTicksVisible) {
            return;
        }
        this.axisTicksVisible = axisTicksVisible;
        fireChanged();
    }

    /** 是否在画布上实时显示鼠标光标所在点的坐标。 */
    public boolean isCursorCoordsVisible() {
        return cursorCoordsVisible;
    }

    /** 设置是否在画布上实时显示鼠标光标所在点的坐标。 */
    public void setCursorCoordsVisible(boolean cursorCoordsVisible) {
        if (cursorCoordsVisible == this.cursorCoordsVisible) {
            return;
        }
        this.cursorCoordsVisible = cursorCoordsVisible;
        fireChanged();
    }

    /** 当前二维函数绘图配置。 */
    public Function2DConfig getFunction2DConfig() {
        return function2DConfig;
    }

    /** 设置当前二维函数绘图配置；后续拖拽绘制二维函数时生效。 */
    public void setFunction2DConfig(Function2DConfig function2DConfig) {
        if (function2DConfig == null) {
            throw new IllegalArgumentException("二维函数配置不能为空");
        }
        this.function2DConfig = function2DConfig;
        fireChanged();
    }

    /** 当前三维曲面绘图配置。 */
    public Function3DConfig getFunction3DConfig() {
        return function3DConfig;
    }

    /** 设置当前三维曲面绘图配置；后续拖拽绘制三维函数时生效。 */
    public void setFunction3DConfig(Function3DConfig function3DConfig) {
        if (function3DConfig == null) {
            throw new IllegalArgumentException("三维函数配置不能为空");
        }
        this.function3DConfig = function3DConfig;
        fireChanged();
    }

    /** 当前三维空间画笔的落笔投射模式。 */
    public Brush3DMode getBrush3DMode() {
        return brush3DMode;
    }

    /** 设置三维空间画笔的落笔模式（吸附三维曲面 / 视角垂直平面 / 水平面 Z / 竖直面 Y）。 */
    public void setBrush3DMode(Brush3DMode brush3DMode) {
        if (brush3DMode == null) {
            throw new IllegalArgumentException("三维落笔模式不能为空");
        }
        if (brush3DMode == this.brush3DMode) {
            return;
        }
        this.brush3DMode = brush3DMode;
        fireChanged();
    }

    /** 当前三维工作平面深度（范围 [-0.85, 0.85]）。 */
    public double getPlaneDepth3D() {
        return planeDepth3D;
    }

    /** 设置当前三维工作平面深度（自动收敛到 [-0.85, 0.85]）。 */
    public void setPlaneDepth3D(double planeDepth3D) {
        double clamped = Math.max(-0.85, Math.min(0.85, planeDepth3D));
        if (Math.abs(clamped - this.planeDepth3D) < 1e-6) {
            return;
        }
        this.planeDepth3D = clamped;
        fireChanged();
    }

    /**
     * 把当前颜色、线宽、线型、填充与字号组合成一个不可变样式对象。
     * 画布在鼠标按下时取一次样式，之后中途改工具栏不会影响正在画的图形。
     */
    public ShapeStyle getCurrentStyle() {
        return new ShapeStyle(color, strokeWidth, lineStyle, filled, fontSize);
    }

    /** 按当前样式创建一个处于「起点=终点」状态的图形。 */
    public MyShape createShape(ToolType tool, int x, int y) {
        if (tool == ToolType.FUNCTION_2D) {
            return ShapeFactory.createFunction2D(x, y, getCurrentStyle(), function2DConfig);
        }
        if (tool == ToolType.FUNCTION_3D) {
            Function3DShape s3d = ShapeFactory.createFunction3D(x, y, getCurrentStyle(), function3DConfig);
            s3d.syncPlaneState(brush3DMode, planeDepth3D);
            return s3d;
        }
        return ShapeFactory.create(tool, x, y, getCurrentStyle());
    }

    /**
     * 提交一个已经绘制完成的图形：加入模型并记录为一步可撤销的操作。
     *
     * <p>画布在鼠标释放时调用本方法，一次拖拽对应一步撤销。</p>
     */
    public void commitShape(MyShape shape) {
        if (shape == null) {
            throw new IllegalArgumentException("图形不能为空");
        }
        if (shape instanceof Function3DShape) {
            Function3DShape s3d = (Function3DShape) shape;
            s3d.syncPlaneState(brush3DMode, planeDepth3D);
            s3d.setShowAxisTicksOverlay(axisTicksVisible);
            s3d.setShowCursorCoordinatesOverlay(cursorCoordsVisible);
        } else if (shape instanceof Function2DShape) {
            ((Function2DShape) shape).setShowAxisTicksOverlay(axisTicksVisible);
        }
        beginBatch();
        try {
            model.addShape(shape);
            history.push(new DrawAction(model, shape));
        } finally {
            endBatch();
        }
    }

    /**
     * 记录一次图形移动。
     *
     * @return 位移不为 0 且记录成功时返回 true
     */
    public boolean commitMove(MyShape shape, int dx, int dy) {
        if (shape == null) {
            throw new IllegalArgumentException("图形不能为空");
        }
        if (dx == 0 && dy == 0) {
            return false;
        }
        MoveAction action = new MoveAction(model, shape, dx, dy);
        beginBatch();
        try {
            action.redo();
            history.push(action);
        } finally {
            endBatch();
        }
        return true;
    }

    /**
     * 修改画布上已有的二维函数图形配置，并记为一步可撤销操作。
     */
    public boolean commitUpdateFunction2D(Function2DShape shape,
                                          Function2DConfig oldConfig,
                                          Function2DConfig newConfig) {
        if (shape == null || oldConfig == null || newConfig == null) {
            throw new IllegalArgumentException("二维函数图形与配置不能为空");
        }
        UpdateFunctionAction action = new UpdateFunctionAction(shape, oldConfig, newConfig);
        beginBatch();
        try {
            action.redo();
            history.push(action);
            changedDuringBatch = true;
        } finally {
            endBatch();
        }
        return true;
    }

    /**
     * 修改画布上已有的三维函数图形配置（或旋转视角），并记为一步可撤销操作。
     */
    public boolean commitUpdateFunction3D(Function3DShape shape,
                                          Function3DConfig oldConfig,
                                          Function3DConfig newConfig,
                                          String description) {
        if (shape == null || oldConfig == null || newConfig == null) {
            throw new IllegalArgumentException("三维函数图形与配置不能为空");
        }
        UpdateFunctionAction action = new UpdateFunctionAction(shape, oldConfig, newConfig, description);
        beginBatch();
        try {
            action.redo();
            history.push(action);
            changedDuringBatch = true;
        } finally {
            endBatch();
        }
        return true;
    }

    /**
     * 向指定的三维空间/三维函数图形提交一笔三维笔迹，并记为一步可撤销操作。
     */
    public boolean commitStroke3D(Function3DShape targetShape, Stroke3D stroke) {
        if (targetShape == null || stroke == null) {
            throw new IllegalArgumentException("三维目标图形与三维笔迹不能为空");
        }
        AddStroke3DAction action = new AddStroke3DAction(targetShape, stroke);
        beginBatch();
        try {
            action.redo();
            history.push(action);
            changedDuringBatch = true;
        } finally {
            endBatch();
        }
        return true;
    }

    /**
     * 删除一个图形，并记录为一步可撤销操作。
     *
     * @return 图形在画布上且删除成功时返回 true
     */
    public boolean deleteShape(MyShape shape) {
        if (shape == null) {
            return false;
        }
        int index = model.indexOf(shape);
        if (index < 0) {
            return false;
        }
        DeleteAction action = new DeleteAction(model, shape, index);
        beginBatch();
        try {
            action.redo();
            history.push(action);
        } finally {
            endBatch();
        }
        return true;
    }

    /**
     * 撤销上一步操作。
     *
     * @return 被撤销的操作；没有可撤销内容时返回 null
     */
    public EditAction undo() {
        beginBatch();
        try {
            return history.undo();
        } finally {
            endBatch();
        }
    }

    /**
     * 重做上一步被撤销的操作。
     *
     * @return 被重做的操作；没有可重做内容时返回 null
     */
    public EditAction redo() {
        beginBatch();
        try {
            return history.redo();
        } finally {
            endBatch();
        }
    }

    /**
     * 清空画布，并记录为一步可撤销的操作。
     *
     * @return 画布非空且执行了清空时返回 true；画布本来就是空的返回 false
     */
    public boolean clearCanvas() {
        if (model.isEmpty()) {
            return false;
        }
        List<MyShape> snapshot = new ArrayList<MyShape>(model.getShapes());
        beginBatch();
        try {
            model.clear();
            history.push(new ClearAction(model, snapshot));
        } finally {
            endBatch();
        }
        return true;
    }

    public boolean canUndo() {
        return history.canUndo();
    }

    public boolean canRedo() {
        return history.canRedo();
    }

    /** 当前画布上的图形列表（只读）。 */
    public List<MyShape> getShapes() {
        return model.getShapes();
    }

    /** 当前画布上的图形数量。 */
    public int getShapeCount() {
        return model.size();
    }

    /**
     * 把当前画布内容导出为 PNG 图片。
     * 画布尺寸由调用方给出，通常使用 {@code CanvasPanel} 的宽高。
     */
    public void savePng(File file, int width, int height) throws IOException {
        ImageExporter.writePng(file, model.getShapes(), width, height);
    }

    /** 注册状态变化监听器；传入 null 会被忽略。 */
    public void addChangeListener(Runnable listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    /** 开始一次批量更新：期间的变化先不通知，由 {@link #endBatch()} 合并通知一次。 */
    private void beginBatch() {
        batchUpdating = true;
        changedDuringBatch = false;
    }

    /** 结束批量更新；期间确实发生过变化时统一通知一次。 */
    private void endBatch() {
        batchUpdating = false;
        if (changedDuringBatch) {
            changedDuringBatch = false;
            fireChanged();
        }
    }

    private void fireChanged() {
        if (batchUpdating) {
            changedDuringBatch = true;
            return;
        }
        for (Runnable listener : new ArrayList<Runnable>(listeners)) {
            listener.run();
        }
    }
}
