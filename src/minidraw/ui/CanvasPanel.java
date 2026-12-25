package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.io.ImageExporter;
import minidraw.shape.Brush3DMode;
import minidraw.shape.BoundedShape;
import minidraw.shape.Function2DShape;
import minidraw.shape.Function3DConfig;
import minidraw.shape.Function3DShape;
import minidraw.shape.MyShape;
import minidraw.shape.Point3D;
import minidraw.shape.ShapeFactory;
import minidraw.shape.Stroke3D;
import minidraw.shape.TextShape;
import minidraw.shape.ToolType;
import minidraw.util.Colors;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 画布面板：接收鼠标与键盘事件、展示拖动预览、选择移动图形并绘制所有内容。
 *
 * <p>不同工具的处理方式：</p>
 * <ul>
 *   <li>拖动创建类工具（画笔、直线、箭头、矩形、圆角矩形、椭圆、三角形、
 *       菱形、五角星、橡皮擦）：按下时创建预览，拖动时实时更新，松开时提交；</li>
 *   <li>选择/移动：点击选中图形，拖动移动，Delete 删除，Esc 取消选择；</li>
 *   <li>文字：点击后通过 {@link TextInputProvider} 取得文字内容再提交；</li>
 *   <li>取色器：读取点击处像素颜色并设为当前颜色。</li>
 * </ul>
 *
 * <p>直线、箭头、矩形等拖动距离小于 2 像素时视为误触，不提交；
 * 自由画笔与橡皮擦单击会留下圆点，因此总是提交。</p>
 */
public class CanvasPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** 画布纸张颜色。 */
    public static final Color PAPER_COLOR = Color.WHITE;

    /** 网格间距（像素）。 */
    public static final int GRID_SIZE = 20;

    private static final Color HINT_COLOR = new Color(0xBBBBBB);
    private static final Color GRID_COLOR = new Color(0xE6E6E6);
    private static final Color SELECTION_COLOR = new Color(0x1976D2);
    private static final int MIN_DRAG_DISTANCE = 2;
    private static final int SELECTION_PADDING = 4;

    private final DrawingController controller;
    private final MouseAdapter mouseHandler;
    private final List<CanvasOverlay> overlays = new ArrayList<CanvasOverlay>();

    private MyShape previewShape;
    private Point pressPoint;
    /** 本次拖动过程中离按下点的最大距离，用于判断是否属于误触（拖回起点也不会误判）。 */
    private int maxDragDistance;

    private MyShape selectedShape;
    double zoom = 1, panX, panY;
    private Point panStart;
    private Point resizeAnchor;
    private Rectangle original;

    private boolean startResize(Point p) {
        if (!(selectedShape instanceof Function2DShape || selectedShape instanceof Function3DShape)
                || !selectedShape.isVisible()) return false;
        Rectangle r=selectedShape.getBounds();
        int tolerance=(int)Math.ceil(6/zoom)+SELECTION_PADDING;
        for(int dx:new int[]{0,r.width}) for(int dy:new int[]{0,r.height}) {
            if(Math.abs(p.x-r.x-dx)<=tolerance && Math.abs(p.y-r.y-dy)<=tolerance) {
                original=r;
                resizeAnchor=new Point(r.x+r.width-dx,r.y+r.height-dy);
                return true;
            }
        }
        return false;
    }

    private static void setBoundsOf(BoundedShape shape,Rectangle r) {
        shape.translate(r.x-shape.getStartX(),r.y-shape.getStartY());
        shape.extendTo(r.x+r.width,r.y+r.height);
    }

    private void resizeTo(Point p) {
        int w=Math.max(150, Math.abs(p.x-resizeAnchor.x));
        int h=Math.max(120, Math.abs(p.y-resizeAnchor.y));
        setBoundsOf((BoundedShape)selectedShape, new Rectangle(
                resizeAnchor.x==original.x?original.x:resizeAnchor.x-w,
                resizeAnchor.y==original.y?original.y:resizeAnchor.y-h,w,h));
        repaint();
    }

    private boolean spaceDown;

    void select(MyShape s) {
        controller.setTool(ToolType.SELECT);
        selectedShape = s;
        fireSelectionChanged();
        repaint();
    }

    void view(double z, double x, double y) {
        zoom = z; panX = x; panY = y;
        firePropertyChange("zoomPercent", -1, (int)Math.round(zoom*100));
        repaint();
    }

    void zoomAt(double factor, int x, int y) {
        double z = Math.max(.05, Math.min(8, zoom*factor));
        view(z, x-(x-panX)*z/zoom, y-(y-panY)*z/zoom);
    }

    Rectangle contentBounds() {
        Rectangle area = null;
        for (MyShape s : controller.getShapes()) if (s.isVisible()) {
            Rectangle r = new Rectangle(s.getBounds());
            r.grow(s.getStrokeWidth()+8, s.getStrokeWidth()+8);
            area = area == null ? r : area.union(r);
        }
        return area == null ? new Rectangle(0,0,getWidth(),getHeight()) : area;
    }

    void fit() {
        Rectangle r = contentBounds();
        double z = Math.max(.05, Math.min(8, Math.min(getWidth()/(double)r.width,getHeight()/(double)r.height)));
        view(z, getWidth()/2.-r.getCenterX()*z, getHeight()/2.-r.getCenterY()*z);
    }

    Point world(MouseEvent e) {
        return new Point((int)Math.round((e.getX()-panX)/zoom),(int)Math.round((e.getY()-panY)/zoom));
    }

    private MouseEvent map(MouseEvent e) {
        Point p = world(e);
        return new MouseEvent(this,e.getID(),e.getWhen(),e.getModifiersEx(),p.x,p.y,
                e.getClickCount(),e.isPopupTrigger(),e.getButton());
    }
    private Point selectionPressPoint;
    private int moveDx;
    private int moveDy;

    /** 右键（或 M 工具左键 / Shift+左键）拖动三维曲面图形时的实时旋转状态。 */
    private Function3DShape rotating3DShape;
    private Function3DConfig rotating3DStartConfig;
    private Point rotate3DPressPoint;
    private boolean rotating3DWithLeftButton;

    /** 三维画笔/三维几何工具正在三维空间中绘制的状态。 */
    private Function3DShape activeBrush3DTarget;
    private Stroke3D activeStroke3D;
    private ToolType active3DTool;
    private Double lastBrush3DCamDepth;
    private Function3DShape hover3DTarget;
    private Point hoverMousePoint;
    private String hover2DCoordText;

    private CommitListener commitListener;
    private StatusListener statusListener;
    private SelectionListener selectionListener;
    private TextInputProvider textInputProvider;
    private FunctionEditListener functionEditListener;

    /** 图形提交（正式画入画布）后的回调，用于状态栏提示等界面反馈。 */
    public interface CommitListener {
        void shapeCommitted(ToolType toolType);
    }

    /** 画布希望向外界显示一条提示消息（通常写到状态栏）。 */
    public interface StatusListener {
        void showStatus(String message);
    }

    /** 选中状态变化回调，用于菜单项启用/禁用。 */
    public interface SelectionListener {
        void selectionChanged(boolean hasSelection);
    }

    /** 文字输入来源；默认弹出输入框，测试中可以注入固定文本。 */
    public interface TextInputProvider {
        String requestText();
    }

    /** 双击画布上已有的二维/三维函数图形时触发的编辑回调。 */
    public interface FunctionEditListener {
        void editFunctionShape(MyShape functionShape);
    }

    public CanvasPanel(DrawingController controller) {
        if (controller == null) {
            throw new IllegalArgumentException("控制器不能为空");
        }
        this.controller = controller;
        setBackground(PAPER_COLOR);
        setOpaque(true);
        setPreferredSize(new Dimension(900, 520));
        setFocusable(true);
        updateCursor();

        this.mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton()==MouseEvent.BUTTON2 || spaceDown) {
                    panStart=e.getPoint(); return;
                }
                handlePressed(map(e));
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (panStart!=null) {
                    view(zoom,panX+e.getX()-panStart.x,panY+e.getY()-panStart.y);
                    panStart=e.getPoint(); return;
                }
                handleDragged(map(e));
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (panStart!=null) { panStart=null; return; }
                handleReleased(map(e));
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                handleMoved(map(e));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverMousePoint = null;
                hover2DCoordText = null;
                clearHover3D();
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (controller.getTool()==ToolType.BRUSH_3D && !e.isControlDown()) {
                    Point p=world(e);
                    e.translatePoint(p.x-e.getX(),p.y-e.getY());
                    handleWheel(e);
                } else zoomAt(Math.pow(1.12,-e.getPreciseWheelRotation()),e.getX(),e.getY());
            }
        };
        addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent e) { if (e.getKeyCode()==32) spaceDown=true; }
            public void keyReleased(java.awt.event.KeyEvent e) { if (e.getKeyCode()==32) spaceDown=false; }
        });
        addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) { spaceDown=false; panStart=null; }
        });
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
        addMouseWheelListener(mouseHandler);

        installKeyBindings();

        // 状态变化（新增图形、撤销、切换颜色、切换3D落笔平面等）都同步刷新一次
        controller.addChangeListener(new Runnable() {
            @Override
            public void run() {
                syncSelectionWithModel();
                syncAll3DPlanesWithController();
                if (!is3DDrawableTool(controller.getTool())) {
                    clearHover3D();
                }
                updateCursor();
                repaint();
            }
        });
    }

    /** 默认的文字输入实现：弹出输入框；子类或测试可以替换。 */
    private TextInputProvider defaultTextInputProvider() {
        return new TextInputProvider() {
            @Override
            public String requestText() {
                return JOptionPane.showInputDialog(CanvasPanel.this,
                        "请输入要添加的文字：", "文字工具", JOptionPane.PLAIN_MESSAGE);
            }
        };
    }

    /** 用 Lambda/匿名类替换文字输入方式；传入 null 恢复默认输入框。 */
    public void setTextInputProvider(TextInputProvider textInputProvider) {
        this.textInputProvider = textInputProvider;
    }

    /** 设置图形提交后的回调；传入 null 表示取消回调。 */
    public void setCommitListener(CommitListener commitListener) {
        this.commitListener = commitListener;
    }

    /** 设置提示消息回调；传入 null 表示取消回调。 */
    public void setStatusListener(StatusListener statusListener) {
        this.statusListener = statusListener;
    }

    /** 设置选中状态变化回调；传入 null 表示取消回调。 */
    public void setSelectionListener(SelectionListener selectionListener) {
        this.selectionListener = selectionListener;
    }

    /** 设置双击二维/三维函数图形时的编辑回调。 */
    public void setFunctionEditListener(FunctionEditListener functionEditListener) {
        this.functionEditListener = functionEditListener;
    }

    private void handlePressed(MouseEvent e) {
        // 右键按下：如果未在进行左键绘制，且点中了三维曲面图形，则进入 3D 视角旋转模式
        if (e.getButton() == MouseEvent.BUTTON3) {
            if (previewShape == null && activeStroke3D == null) {
                Function3DShape hit3D = findFunction3DAt(e.getX(), e.getY());
                if (hit3D != null) {
                    beginRotate3D(hit3D, e.getPoint(), false);
                }
            }
            return;
        }
        if (e.getButton() != MouseEvent.BUTTON1) {
            return;
        }
        requestFocusInWindow();
        // 若上一次拖动没有收到释放事件（例如窗口失焦），丢弃残留预览，避免卡住
        previewShape = null;

        ToolType tool = controller.getTool();

        // 按住 Shift + 左键点击三维图形时，在任意工具下都可直接旋转 3D 视角
        if (e.isShiftDown()) {
            Function3DShape hit3D = findFunction3DAt(e.getX(), e.getY());
            if (hit3D != null) {
                beginRotate3D(hit3D, e.getPoint(), true);
                return;
            }
        }

        // 三维画笔工具（BRUSH_3D）：始终在三维函数曲面或三维空间中作画
        if (tool == ToolType.BRUSH_3D) {
            beginBrush3D(findOrCreateFunction3DTarget(e.getX(), e.getY()),
                    ToolType.BRUSH_3D, e.getX(), e.getY());
            return;
        }

        // 在已有的三维函数空间内部使用画笔、直线、箭头、矩形、椭圆、三角形、菱形、五角星等工具时，
        // 自动按当前「3D落笔」模式直接绘制到该三维空间中！
        if (is3DDrawableTool(tool)) {
            Function3DShape hit3D = findFunction3DAt(e.getX(), e.getY());
            if (hit3D != null) {
                if (tool == ToolType.FREEHAND) {
                    beginBrush3D(hit3D, ToolType.FREEHAND, e.getX(), e.getY());
                } else {
                    beginGeometry3D(hit3D, tool, e.getX(), e.getY());
                }
                return;
            }
        }

        // 三维函数工具（FUNCTION_3D）：若左键直接点在已有的三维函数内部，则直接左键旋转视角；若点在空白处则拖拽新建
        if (tool == ToolType.FUNCTION_3D) {
            Function3DShape existing3D = findFunction3DAt(e.getX(), e.getY());
            if (existing3D != null && existing3D.getBounds().width >= 40) {
                beginRotate3D(existing3D, e.getPoint(), true);
                return;
            }
        }

        if (tool == ToolType.SELECT) {
            if(startResize(e.getPoint())) return;
            beginSelection(e.getX(), e.getY());
            if (e.getClickCount() == 2 && functionEditListener != null
                    && (selectedShape instanceof Function2DShape
                    || selectedShape instanceof Function3DShape)) {
                selectionPressPoint = null;
                functionEditListener.editFunctionShape(selectedShape);
            }
            return;
        }
        if (tool == ToolType.TEXT) {
            startTextInput(e.getX(), e.getY());
            return;
        }
        if (tool == ToolType.EYEDROPPER) {
            pickColorAt(e.getX(), e.getY());
            return;
        }
        if (!tool.canDragCreate()) {
            return;
        }

        pressPoint = e.getPoint();
        maxDragDistance = 0;
        previewShape = controller.createShape(tool, e.getX(), e.getY());
        repaint();
    }

    private void handleDragged(MouseEvent e) {
        if(resizeAnchor!=null) { resizeTo(e.getPoint()); return; }
        if (rotating3DShape != null && rotate3DPressPoint != null && previewShape == null) {
            double dYaw = (e.getX() - rotate3DPressPoint.x) * 0.6;
            double dPitch = (e.getY() - rotate3DPressPoint.y) * 0.6;
            Function3DConfig rotated = rotating3DStartConfig.withAngles(
                    rotating3DStartConfig.getYawDegrees() + dYaw,
                    rotating3DStartConfig.getPitchDegrees() + dPitch);
            rotating3DShape.setConfig(rotated);
            showStatus(String.format(Locale.ROOT,
                    "正在旋转三维视角：水平角 Yaw = %.0f°，俯仰角 Pitch = %.0f°",
                    rotated.getYawDegrees(), rotated.getPitchDegrees()));
            repaint();
            return;
        }
        if (activeStroke3D != null && activeBrush3DTarget != null) {
            if (active3DTool == ToolType.BRUSH_3D || active3DTool == ToolType.FREEHAND) {
                continueBrush3D(e.getX(), e.getY());
            } else {
                continueGeometry3D(e.getX(), e.getY());
            }
            return;
        }
        ToolType tool = controller.getTool();
        if (tool == ToolType.SELECT) {
            if (selectedShape != null && selectionPressPoint != null) {
                moveDx = e.getX() - selectionPressPoint.x;
                moveDy = e.getY() - selectionPressPoint.y;
                repaint();
            }
            return;
        }
        if (previewShape == null) {
            return;
        }
        if (pressPoint != null) {
            maxDragDistance = Math.max(maxDragDistance,
                    (int) Math.round(pressPoint.distance(e.getPoint())));
        }
        previewShape.extendTo(e.getX(), e.getY());
        repaint();
    }

    private void handleReleased(MouseEvent e) {
        if(resizeAnchor!=null) {
            BoundedShape shape=(BoundedShape)selectedShape;
            Rectangle before=original, after=shape.getBounds();
            resizeAnchor=null;
            if(!before.equals(after)) controller.change("调整图表大小",
                    ()->setBoundsOf(shape,after),()->setBoundsOf(shape,before));
            return;
        }
        if (e.getButton() == MouseEvent.BUTTON3) {
            if (rotating3DShape != null && !rotating3DWithLeftButton && previewShape == null) {
                finishRotate3D();
            }
            return;
        }
        if (e.getButton() != MouseEvent.BUTTON1) {
            return;
        }
        if (rotating3DShape != null && rotating3DWithLeftButton) {
            finishRotate3D();
            return;
        }
        if (activeStroke3D != null && activeBrush3DTarget != null) {
            if (active3DTool == ToolType.BRUSH_3D || active3DTool == ToolType.FREEHAND) {
                finishBrush3D(e.getX(), e.getY());
            } else {
                finishGeometry3D(e.getX(), e.getY());
            }
            return;
        }
        if (previewShape != null) {
            finishDrawing(e.getX(), e.getY());
            return;
        }
        if (controller.getTool() == ToolType.SELECT && selectedShape != null) {
            finishMove();
            return;
        }
        pressPoint = null;
        selectionPressPoint = null;
        moveDx = 0;
        moveDy = 0;
        repaint();
    }

    private void finishDrawing(int x, int y) {
        previewShape.extendTo(x, y);
        MyShape finished = previewShape;
        previewShape = null;
        pressPoint = null;
        boolean meaningful = isMeaningful(finished);
        maxDragDistance = 0;
        if (meaningful) {
            controller.commitShape(finished);
            if (commitListener != null) {
                commitListener.shapeCommitted(finished.getToolType());
            }
            showStatus("已绘制：" + finished.getToolType().getDisplayName() + "（按 Ctrl+Z 可撤销）");
        }
        repaint();
    }

    private void beginSelection(int x, int y) {
        MyShape picked = shapeAt(x, y);
        boolean changed = picked != selectedShape;
        selectedShape = picked;
        selectionPressPoint = new Point(x, y);
        moveDx = 0;
        moveDy = 0;
        if (changed) {
            fireSelectionChanged();
        }
        if (picked == null) {
            showStatus("没有点中图形：先用选择工具点击图形，再拖动或按 Delete 删除");
        } else {
            showStatus("已选中：" + picked.getToolType().getDisplayName()
                    + "（拖动可移动，Delete 删除，Esc 取消）");
        }
        repaint();
    }

    private void finishMove() {
        int dx = moveDx;
        int dy = moveDy;
        MyShape moved = selectedShape;
        selectionPressPoint = null;
        moveDx = 0;
        moveDy = 0;
        if (dx != 0 || dy != 0) {
            if (controller.commitMove(moved, dx, dy)) {
                showStatus("已移动：" + moved.getToolType().getDisplayName() + "（按 Ctrl+Z 可撤销）");
            }
        }
        repaint();
    }

    private void startTextInput(int x, int y) {
        TextInputProvider provider = textInputProvider;
        if (provider == null) {
            provider = defaultTextInputProvider();
        }
        String text = provider.requestText();
        if (text == null || text.trim().isEmpty()) {
            showStatus("已取消输入文字");
            return;
        }
        TextShape shape = ShapeFactory.createText(x, y, text.trim(), controller.getCurrentStyle());
        controller.commitShape(shape);
        if (commitListener != null) {
            commitListener.shapeCommitted(ToolType.TEXT);
        }
        showStatus("已添加文字：" + shape.getText() + "（按 Ctrl+Z 可撤销）");
        repaint();
    }

    private void pickColorAt(int x, int y) {
        Color color = colorAt(x, y);
        if (color != null) {
            controller.setColor(color);
            showStatus("已取色：" + Colors.toHex(color) + "（再次点击可继续取色）");
        }
    }

    /**
     * 返回画布坐标处的颜色（白底渲染后的像素值）。
     * 取色器使用，也方便测试验证。
     */
    public Color colorAt(int x, int y) {
        BufferedImage image = ImageExporter.render(controller.getShapes(), new Rectangle(x-1,y-1,3,3),1);
        return new Color(image.getRGB(1,1));
    }

    private void beginRotate3D(Function3DShape target, Point press, boolean leftButton) {
        clearHover3D();
        rotating3DShape = target;
        rotating3DStartConfig = target.getConfig();
        rotate3DPressPoint = press;
        rotating3DWithLeftButton = leftButton;
        showStatus("正在旋转三维视角：拖动鼠标 360° 调整角度，松开完成");
    }

    private void finishRotate3D() {
        if (rotating3DShape == null || rotating3DStartConfig == null) {
            return;
        }
        Function3DShape target = rotating3DShape;
        Function3DConfig startCfg = rotating3DStartConfig;
        Function3DConfig endCfg = target.getConfig();
        rotating3DShape = null;
        rotating3DStartConfig = null;
        rotate3DPressPoint = null;
        rotating3DWithLeftButton = false;
        if (Math.abs(startCfg.getYawDegrees() - endCfg.getYawDegrees()) > 1e-3
                || Math.abs(startCfg.getPitchDegrees() - endCfg.getPitchDegrees()) > 1e-3) {
            controller.commitUpdateFunction3D(target, startCfg, endCfg, "旋转三维函数视角");
            showStatus("已旋转三维函数视角（按 Ctrl+Z 可撤销）");
        }
        repaint();
    }

    private static boolean is3DDrawableTool(ToolType tool) {
        if (tool == null) {
            return false;
        }
        switch (tool) {
            case BRUSH_3D:
            case FREEHAND:
            case LINE:
            case ARROW:
            case RECTANGLE:
            case ROUNDED_RECTANGLE:
            case ELLIPSE:
            case TRIANGLE:
            case DIAMOND:
            case STAR:
                return true;
            default:
                return false;
        }
    }

    private void syncAll3DPlanesWithController() {
        Brush3DMode mode = controller.getBrush3DMode();
        double depth = controller.getPlaneDepth3D();
        boolean showTicks = controller.isAxisTicksVisible();
        boolean showCoords = controller.isCursorCoordsVisible();
        List<MyShape> shapes = controller.getShapes();
        for (int i = 0; i < shapes.size(); i++) {
            MyShape s = shapes.get(i);
            if (s instanceof Function3DShape) {
                Function3DShape s3d = (Function3DShape) s;
                s3d.syncPlaneState(mode, depth);
                s3d.setShowAxisTicksOverlay(showTicks);
                s3d.setShowCursorCoordinatesOverlay(showCoords);
            } else if (s instanceof Function2DShape) {
                ((Function2DShape) s).setShowAxisTicksOverlay(showTicks);
            }
        }
    }

    private void beginBrush3D(Function3DShape target, ToolType tool, int x, int y) {
        Brush3DMode mode = controller.getBrush3DMode();
        double planeDepth = controller.getPlaneDepth3D();
        Point3D p0 = target.screenToPoint3D(x, y, mode, planeDepth, null);
        boolean snapped = (mode == Brush3DMode.SURFACE_SNAP)
                && (target.getConfig().getColorMode() != Function3DConfig.ColorMode.SPACE_ONLY);

        activeBrush3DTarget = target;
        active3DTool = tool;
        lastBrush3DCamDepth = Double.valueOf(p0.getCamDepthHint());
        activeStroke3D = new Stroke3D(tool, p0, controller.getCurrentStyle(), snapped, false);
        target.setPreviewStroke3D(activeStroke3D);
        target.setHoverCursor3D(p0, mode, planeDepth, mode != Brush3DMode.SURFACE_SNAP);
        showStatus(String.format(Locale.ROOT,
                "三维画笔作画中 [%s]：起点 3D 坐标 %s", mode.getDisplayName(), p0.toString()));
        repaint();
    }

    private void continueBrush3D(int x, int y) {
        Brush3DMode mode = controller.getBrush3DMode();
        double planeDepth = controller.getPlaneDepth3D();
        Point3D pt = activeBrush3DTarget.screenToPoint3D(x, y, mode, planeDepth, lastBrush3DCamDepth);
        lastBrush3DCamDepth = Double.valueOf(pt.getCamDepthHint());
        activeStroke3D.addPoint(pt);
        activeBrush3DTarget.setHoverCursor3D(pt, mode, planeDepth, mode != Brush3DMode.SURFACE_SNAP);
        repaint();
    }

    private void finishBrush3D(int x, int y) {
        Brush3DMode mode = controller.getBrush3DMode();
        double planeDepth = controller.getPlaneDepth3D();
        Point3D pt = activeBrush3DTarget.screenToPoint3D(x, y, mode, planeDepth, lastBrush3DCamDepth);
        activeStroke3D.addPoint(pt);

        Function3DShape target = activeBrush3DTarget;
        Stroke3D finished = activeStroke3D;
        ToolType committedTool = active3DTool != null ? active3DTool : ToolType.BRUSH_3D;
        target.setPreviewStroke3D(null);
        activeBrush3DTarget = null;
        activeStroke3D = null;
        active3DTool = null;
        lastBrush3DCamDepth = null;

        controller.commitStroke3D(target, finished);
        if (commitListener != null) {
            commitListener.shapeCommitted(committedTool);
        }
        showStatus("已在三维空间绘制一笔（共 " + target.getStroke3DCount()
                + " 个 3D 图形，右键或 M 工具拖动可 360° 旋转视角观察，Ctrl+Z 撤销）");
        repaint();
    }

    private void beginGeometry3D(Function3DShape target, ToolType tool, int x, int y) {
        Brush3DMode mode = controller.getBrush3DMode();
        double planeDepth = controller.getPlaneDepth3D();
        pressPoint = new Point(x, y);
        maxDragDistance = 0;
        activeBrush3DTarget = target;
        active3DTool = tool;
        activeStroke3D = Stroke3D.createGeometry3D(
                tool, x, y, x, y, controller.getCurrentStyle(), mode, planeDepth, target);
        target.setPreviewStroke3D(activeStroke3D);
        Point3D cursor = target.screenToPoint3D(x, y, mode, planeDepth, null);
        target.setHoverCursor3D(cursor, mode, planeDepth, mode != Brush3DMode.SURFACE_SNAP);
        showStatus("正在三维空间绘制「三维" + tool.getDisplayName()
                + "」[" + mode.getDisplayName() + "]：拖动预览，松开完成");
        repaint();
    }

    private void continueGeometry3D(int x, int y) {
        if (pressPoint != null) {
            maxDragDistance = Math.max(maxDragDistance,
                    (int) Math.round(pressPoint.distance(x, y)));
        }
        Brush3DMode mode = controller.getBrush3DMode();
        double planeDepth = controller.getPlaneDepth3D();
        activeStroke3D = Stroke3D.createGeometry3D(
                active3DTool, pressPoint.x, pressPoint.y, x, y,
                controller.getCurrentStyle(), mode, planeDepth, activeBrush3DTarget);
        activeBrush3DTarget.setPreviewStroke3D(activeStroke3D);
        Point3D cursor = activeBrush3DTarget.screenToPoint3D(x, y, mode, planeDepth, null);
        activeBrush3DTarget.setHoverCursor3D(cursor, mode, planeDepth, mode != Brush3DMode.SURFACE_SNAP);
        repaint();
    }

    private void finishGeometry3D(int x, int y) {
        Function3DShape target = activeBrush3DTarget;
        ToolType tool = active3DTool;
        Brush3DMode mode = controller.getBrush3DMode();
        double planeDepth = controller.getPlaneDepth3D();
        Stroke3D finished = Stroke3D.createGeometry3D(
                tool, pressPoint.x, pressPoint.y, x, y,
                controller.getCurrentStyle(), mode, planeDepth, target);

        target.setPreviewStroke3D(null);
        activeBrush3DTarget = null;
        activeStroke3D = null;
        active3DTool = null;
        pressPoint = null;
        boolean meaningful = maxDragDistance >= MIN_DRAG_DISTANCE;
        maxDragDistance = 0;

        if (meaningful) {
            controller.commitStroke3D(target, finished);
            if (commitListener != null) {
                commitListener.shapeCommitted(tool);
            }
            showStatus("已在三维空间绘制：三维" + tool.getDisplayName()
                    + "（右键或 M 工具拖动可 360° 旋转视角观察，Ctrl+Z 撤销）");
        }
        repaint();
    }

    private void handleMoved(MouseEvent e) {
        hoverMousePoint = e.getPoint();
        Function3DShape target3D = findFunction3DAt(e.getX(), e.getY());
        if (target3D != null) {
            hover2DCoordText = null;
            if (!is3DDrawableTool(controller.getTool()) && !controller.isCursorCoordsVisible()) {
                clearHover3D();
                return;
            }
            Brush3DMode mode = controller.getBrush3DMode();
            double planeDepth = controller.getPlaneDepth3D();
            if (hover3DTarget != null && hover3DTarget != target3D) {
                hover3DTarget.setHoverCursor3D(null, mode, planeDepth, mode != Brush3DMode.SURFACE_SNAP);
            }
            hover3DTarget = target3D;
            Point3D cursor = target3D.screenToPoint3D(e.getX(), e.getY(), mode, planeDepth, null);
            target3D.setHoverCursor3D(cursor, mode, planeDepth, mode != Brush3DMode.SURFACE_SNAP);
            target3D.setShowCursorCoordinatesOverlay(controller.isCursorCoordsVisible());
            repaint();
            return;
        }

        clearHover3D();
        if (controller.isCursorCoordsVisible()) {
            Function2DShape target2D = findFunction2DAt(e.getX(), e.getY());
            if (target2D != null) {
                double[] w = target2D.screenToWorld(e.getX(), e.getY());
                hover2DCoordText = String.format(Locale.ROOT, "(x: %.2f, y: %.2f)", w[0], w[1]);
            } else {
                hover2DCoordText = "(" + e.getX() + ", " + e.getY() + ")";
            }
            repaint();
        } else if (hover2DCoordText != null) {
            hover2DCoordText = null;
            repaint();
        }
    }

    /** 查找坐标处最上层的二维函数图形；没有命中时返回 null。 */
    private Function2DShape findFunction2DAt(int x, int y) {
        List<MyShape> shapes = controller.getShapes();
        for (int i = shapes.size() - 1; i >= 0; i--) {
            MyShape shape = shapes.get(i);
            if (!shape.isVisible()) continue;
            if (shape instanceof Function2DShape && shape.hitTest(x, y, 4)) {
                return (Function2DShape) shape;
            }
        }
        return null;
    }

    private void handleWheel(MouseWheelEvent e) {
        Function3DShape target = findFunction3DAt(e.getX(), e.getY());
        if (target == null) {
            List<MyShape> shapes = controller.getShapes();
            for (int i = shapes.size() - 1; i >= 0; i--) {
                if (shapes.get(i).isVisible() && shapes.get(i) instanceof Function3DShape) {
                    target = (Function3DShape) shapes.get(i);
                    break;
                }
            }
        }
        if (target == null) {
            return;
        }
        if (controller.getBrush3DMode() == Brush3DMode.SURFACE_SNAP) {
            controller.setBrush3DMode(Brush3DMode.VIEW_PLANE);
        }
        double nextDepth = Math.max(-0.82, Math.min(0.82,
                controller.getPlaneDepth3D() - e.getWheelRotation() * 0.08));
        controller.setPlaneDepth3D(nextDepth);
        Brush3DMode mode = controller.getBrush3DMode();
        Point3D cursor = is3DDrawableTool(controller.getTool())
                ? target.screenToPoint3D(e.getX(), e.getY(), mode, nextDepth, null)
                : null;
        hover3DTarget = target;
        target.setHoverCursor3D(cursor, mode, nextDepth, true);
        showStatus(String.format(Locale.ROOT,
                "已推拉三维基准平面 [%s]：深度 d = %+.2f（平面已自由穿过 3D 函数曲面）",
                mode.getDisplayName(), nextDepth));
        repaint();
    }

    private void clearHover3D() {
        if (hover3DTarget != null) {
            Brush3DMode mode = controller.getBrush3DMode();
            double depth = controller.getPlaneDepth3D();
            hover3DTarget.setHoverCursor3D(null, mode, depth, mode != Brush3DMode.SURFACE_SNAP);
            hover3DTarget = null;
            repaint();
        }
    }

    /** 查找坐标处最上层的三维函数图形；没有命中时返回 null。 */
    private Function3DShape findFunction3DAt(int x, int y) {
        List<MyShape> shapes = controller.getShapes();
        for (int i = shapes.size() - 1; i >= 0; i--) {
            MyShape shape = shapes.get(i);
            if (!shape.isVisible()) continue;
            if (shape instanceof Function3DShape && shape.hitTest(x, y, 6)) {
                return (Function3DShape) shape;
            }
        }
        return null;
    }

    /**
     * 查找鼠标位置处的三维图形；若鼠标处没有，则取画布上最上层的三维图形；
     * 若画布上还没有任何三维图形，则自动创建一个大幅三维函数空间并提交。
     */
    private Function3DShape findOrCreateFunction3DTarget(int x, int y) {
        Function3DShape hit = findFunction3DAt(x, y);
        if (hit != null) {
            return hit;
        }
        List<MyShape> shapes = controller.getShapes();
        for (int i = shapes.size() - 1; i >= 0; i--) {
            if (shapes.get(i).isVisible() && shapes.get(i) instanceof Function3DShape) {
                return (Function3DShape) shapes.get(i);
            }
        }
        int cw = Math.max(360, getWidth());
        int ch = Math.max(260, getHeight());
        int mx = Math.max(24, (int) (cw * 0.08));
        int my = Math.max(20, (int) (ch * 0.06));
        Function3DShape created = ShapeFactory.createFunction3D(
                mx, my, controller.getCurrentStyle(), controller.getFunction3DConfig());
        created.extendTo(cw - mx, ch - my);
        controller.commitShape(created);
        return created;
    }
    /**
     * 查找坐标处最上层的图形；没有命中时返回 null。
     * 命中容差随线宽变化，细线也能比较容易点中。
     */
    public MyShape shapeAt(int x, int y) {
        List<MyShape> shapes = controller.getShapes();
        for (int i = shapes.size() - 1; i >= 0; i--) {
            MyShape shape = shapes.get(i);
            if (!shape.isVisible()) continue;
            int tolerance = Math.max(6, shape.getStrokeWidth() + 3);
            if (shape.hitTest(x, y, tolerance)) {
                return shape;
            }
        }
        return null;
    }

    /** 删除当前选中的图形；没有选中时只提示，不抛异常。 */
    public boolean deleteSelected() {
        if (selectedShape == null) {
            showStatus("没有选中的图形：先用选择工具点击图形");
            return false;
        }
        if(resizeAnchor!=null) cancelDrawing();
        MyShape target = selectedShape;
        boolean deleted = controller.deleteShape(target);
        if (deleted) {
            selectedShape = null;
            fireSelectionChanged();
            showStatus("已删除：" + target.getToolType().getDisplayName() + "（按 Ctrl+Z 可撤销）");
            repaint();
        }
        return deleted;
    }

    /** 取消选择。 */
    public void clearSelection() {
        if(resizeAnchor!=null) cancelDrawing();
        if (selectedShape == null) {
            return;
        }
        selectedShape = null;
        selectionPressPoint = null;
        moveDx = 0;
        moveDy = 0;
        fireSelectionChanged();
        repaint();
    }

    /** 当前选中的图形，没有选中时返回 null。 */
    public MyShape getSelectedShape() {
        return selectedShape;
    }

    /** 当前是否有选中的图形。 */
    public boolean hasSelection() {
        return selectedShape != null;
    }

    /**
     * 取消进行中的绘制或移动：丢弃预览与位移，不写入模型和历史。
     *
     * <p>窗口失去焦点（例如 Alt+Tab）时可能收不到鼠标释放事件，
     * 主窗口会在这种情况下调用本方法，避免画布上残留半成品预览。</p>
     */
    public void cancelDrawing() {
        if(resizeAnchor!=null) {
            setBoundsOf((BoundedShape)selectedShape,original);
            resizeAnchor=null;
            repaint();
        }
        if (rotating3DShape != null && rotating3DStartConfig != null) {
            rotating3DShape.setConfig(rotating3DStartConfig);
        }
        if (activeBrush3DTarget != null) {
            activeBrush3DTarget.setPreviewStroke3D(null);
        }
        clearHover3D();
        boolean changed = previewShape != null || moveDx != 0 || moveDy != 0
                || rotating3DShape != null || activeStroke3D != null;
        previewShape = null;
        pressPoint = null;
        selectionPressPoint = null;
        rotating3DShape = null;
        rotating3DStartConfig = null;
        rotate3DPressPoint = null;
        rotating3DWithLeftButton = false;
        activeBrush3DTarget = null;
        activeStroke3D = null;
        active3DTool = null;
        lastBrush3DCamDepth = null;
        maxDragDistance = 0;
        moveDx = 0;
        moveDy = 0;
        if (changed) {
            repaint();
        }
    }

    /** 判断一次拖动是否值得记录为一步操作。 */
    private boolean isMeaningful(MyShape shape) {
        ToolType tool = shape.getToolType();
        if (tool == ToolType.FREEHAND || tool == ToolType.ERASER) {
            return true;
        }
        return maxDragDistance >= MIN_DRAG_DISTANCE;
    }

    /** 当前是否正在拖动绘制（界面测试用）。 */
    public boolean isDrawingInProgress() {
        return previewShape != null || resizeAnchor!=null || activeStroke3D!=null || rotating3DShape!=null;
    }

    /** 当前画布上用于导出的宽度。 */
    public int getCanvasWidth() {
        return getWidth();
    }

    /** 当前画布上用于导出的高度。 */
    public int getCanvasHeight() {
        return getHeight();
    }

    /** 注册叠加层；传入 null 会抛出异常。 */
    public void addOverlay(CanvasOverlay overlay) {
        if (overlay == null) {
            throw new IllegalArgumentException("叠加层不能为空");
        }
        overlays.add(overlay);
        repaint();
    }

    /** 移除指定叠加层。 */
    public boolean removeOverlay(CanvasOverlay overlay) {
        boolean removed = overlays.remove(overlay);
        if (removed) {
            repaint();
        }
        return removed;
    }

    /** 当前叠加层数量（测试插件安装结果时使用）。 */
    public int getOverlayCount() {
        return overlays.size();
    }

    /** 当前是否显示网格。 */
    public boolean isGridVisible() {
        return controller.isGridVisible();
    }

    /** 画布使用的控制器，供插件或测试读取状态。 */
    public DrawingController getController() {
        return controller;
    }

    private void showStatus(String message) {
        if (statusListener != null) {
            statusListener.showStatus(message);
        }
    }

    private void fireSelectionChanged() {
        if (selectionListener != null) {
            selectionListener.selectionChanged(selectedShape != null);
        }
    }

    private void syncSelectionWithModel() {
        if (resizeAnchor!=null && !controller.getShapes().contains(selectedShape)) cancelDrawing();
        if (selectedShape != null && !controller.getShapes().contains(selectedShape)) {
            selectedShape = null;
            selectionPressPoint = null;
            moveDx = 0;
            moveDy = 0;
            fireSelectionChanged();
        }
    }

    private void updateCursor() {
        ToolType tool = controller.getTool();
        switch (tool) {
            case SELECT:
                setCursor(Cursor.getDefaultCursor());
                break;
            case TEXT:
                setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
                break;
            case EYEDROPPER:
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                break;
            default:
                setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                break;
        }
    }

    private void installKeyBindings() {
        InputMap inputMap = getInputMap(WHEN_FOCUSED);
        ActionMap actionMap = getActionMap();
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteSelected");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "deleteSelected");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancelSelection");
        actionMap.put("deleteSelected", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelected();
            }
        });
        actionMap.put("cancelSelection", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                cancelDrawing();
                clearSelection();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setColor(PAPER_COLOR);
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(panX,panY);
            g2.scale(zoom,zoom);
            if (controller.isGridVisible()) {
                drawGrid(g2);
            }
            for (MyShape shape : controller.getShapes()) {
                if (shape.isVisible()) shape.draw(g2);
            }
            for (CanvasOverlay overlay : overlays) {
                overlay.paintOverlay(g2, getWidth(), getHeight());
            }
            drawSelection(g2);
            if (previewShape != null) {
                previewShape.draw(g2);
            }
            if (controller.isCursorCoordsVisible() && hoverMousePoint != null
                    && hover2DCoordText != null && hover3DTarget == null) {
                drawCursorCoordTag(g2, hoverMousePoint.x, hoverMousePoint.y, hover2DCoordText);
            }
            if (controller.getShapes().isEmpty() && previewShape == null && (getComponentCount()==0 || !getComponent(0).isVisible())) {
                g2.setTransform(((Graphics2D)g).getTransform());
                drawEmptyHint(g2);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawGrid(Graphics2D g2) {
        g2.setColor(GRID_COLOR);
        g2.setStroke(new BasicStroke(1f));
        Rectangle r=g2.getClipBounds();
        int step=zoom<.3 ? GRID_SIZE*5 : GRID_SIZE;
        for (int x=Math.floorDiv(r.x,step)*step;x<r.x+r.width;x+=step)
            g2.drawLine(x,r.y,x,r.y+r.height);
        for (int y=Math.floorDiv(r.y,step)*step;y<r.y+r.height;y+=step)
            g2.drawLine(r.x,y,r.x+r.width,y);
    }

    private void drawSelection(Graphics2D g2) {
        if (selectedShape == null) {
            return;
        }
        if (!selectedShape.isVisible()) return;
        Rectangle bounds = selectedShape.getBounds();
        if (bounds == null) {
            return;
        }
        Rectangle display = new Rectangle(bounds.x + moveDx, bounds.y + moveDy,
                bounds.width, bounds.height);
        display = new Rectangle(display.x - SELECTION_PADDING, display.y - SELECTION_PADDING,
                display.width + SELECTION_PADDING * 2, display.height + SELECTION_PADDING * 2);
        g2.setColor(SELECTION_COLOR);
        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[] {5f, 4f}, 0f));
        if(selectedShape instanceof Function2DShape || selectedShape instanceof Function3DShape) {
            g2.setStroke(new BasicStroke((float)(1.3/zoom)));
            g2.draw(display);
            int r=Math.max(1,(int)Math.round(4/zoom));
            for(int x:new int[]{display.x,display.x+display.width})
                for(int y:new int[]{display.y,display.y+display.height}) {
                    g2.setColor(Color.WHITE); g2.fillRect(x-r,y-r,2*r,2*r);
                    g2.setColor(SELECTION_COLOR); g2.drawRect(x-r,y-r,2*r,2*r);
                }
        } else g2.draw(display);
    }

    private void drawCursorCoordTag(Graphics2D g2, int mx, int my, String text) {
        Font f = new Font(Font.SANS_SERIF, Font.BOLD, 11);
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text) + 12;
        int th = fm.getHeight() + 4;
        int tx = mx + 12;
        int ty = my - th - 6;
        if (tx + tw > getWidth() - 4) {
            tx = mx - tw - 10;
        }
        if (ty < 4) {
            ty = my + 14;
        }
        g2.setColor(new Color(30, 41, 59, 205));
        g2.fillRoundRect(tx, ty, tw, th, 8, 8);
        g2.setColor(new Color(144, 202, 249, 180));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(tx, ty, tw, th, 8, 8);
        g2.setColor(Color.WHITE);
        g2.drawString(text, tx + 6, ty + fm.getAscent() + 2);
    }

    /** 空画布时在中间显示操作提示，降低新手的学习成本。 */
    private void drawEmptyHint(Graphics2D g2) {
        String title = "MiniDraw  4.0";
        String subtitle = "从示例库开始，或按 F 绘制曲线、M 绘制曲面";

        Font baseFont = getFont();
        if (baseFont == null) {
            baseFont = new Font(Font.SANS_SERIF, Font.PLAIN, 18);
        }
        Font titleFont = baseFont.deriveFont(Font.PLAIN, 18f);
        Font subtitleFont = baseFont.deriveFont(Font.PLAIN, 13f);

        g2.setFont(titleFont);
        FontMetrics titleMetrics = g2.getFontMetrics();
        g2.setFont(subtitleFont);
        FontMetrics subtitleMetrics = g2.getFontMetrics();

        int centerX = getWidth() / 2;
        int titleWidth = titleMetrics.stringWidth(title);
        int subtitleWidth = subtitleMetrics.stringWidth(subtitle);
        int gap = 10;
        int blockHeight = titleMetrics.getHeight() + gap + subtitleMetrics.getHeight();
        int titleBaseline = Math.max(titleMetrics.getAscent(),
                (getHeight() - blockHeight) / 2 + titleMetrics.getAscent());

        g2.setColor(HINT_COLOR);
        g2.setFont(titleFont);
        g2.drawString(title, Math.max(0, centerX - titleWidth / 2), titleBaseline);
        g2.setFont(subtitleFont);
        g2.drawString(subtitle, Math.max(0, centerX - subtitleWidth / 2),
                titleBaseline + gap + subtitleMetrics.getAscent());
    }
}
