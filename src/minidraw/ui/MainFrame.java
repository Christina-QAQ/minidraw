package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.io.ImageExporter;
import minidraw.model.EditAction;
import minidraw.plugin.MiniDrawContext;
import minidraw.plugin.PluginManager;
import minidraw.shape.Function3DShape;
import minidraw.shape.MyShape;
import minidraw.shape.ShapeFactory;
import minidraw.shape.ToolType;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.InputMap;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 主窗口：组装两行工具栏、画布、状态栏和菜单，并统一处理菜单/工具栏动作。
 *
 * <p>主窗口同时是 {@link MiniDrawContext} 的实现者，插件通过它注册
 * 菜单项、叠加层和状态栏提示，而无需直接依赖本类。</p>
 */
public class MainFrame extends JFrame implements DrawingActions, MiniDrawContext {

    private static final long serialVersionUID = 1L;

    private static final String APP_TITLE = "MiniDraw 简易画图工具";

    private final DrawingController controller;
    private final CanvasPanel canvasPanel;
    private final StatusBarPanel statusBar;
    private final ToolBarPanel toolBar;

    private final PluginManager pluginManager;

    private JMenuItem undoMenuItem;
    private JMenuItem redoMenuItem;
    private JMenuItem clearMenuItem;
    private JMenuItem deleteSelectedMenuItem;
    private JMenuItem copyMenuItem;
    private JCheckBoxMenuItem gridCheckMenuItem;
    private JCheckBoxMenuItem axisTicksCheckMenuItem;
    private JCheckBoxMenuItem cursorCoordsCheckMenuItem;
    private JMenu pluginMenu;

    /** 记住上一次导出图片所在的目录，方便连续导出。 */
    private File lastSaveDirectory;

    /** 使用默认控制器创建主窗口。 */
    public MainFrame() {
        this(new DrawingController());
    }

    /** 使用指定控制器创建主窗口，便于测试时注入。 */
    public MainFrame(DrawingController controller) {
        super(APP_TITLE);
        if (controller == null) {
            throw new IllegalArgumentException("控制器不能为空");
        }
        this.controller = controller;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        applyAdaptiveSize();

        this.canvasPanel = new CanvasPanel(controller);
        this.statusBar = new StatusBarPanel();
        this.toolBar = new ToolBarPanel(controller);
        documents = new Documents(this);
        buildMenuBar();
        studio = new Studio(this,toolBar,statusBar,documents);
        java.awt.Container drawing=getContentPane();
        graph=new GraphPanel(this,documents);
        setContentPane(pages);
        pages.add(drawing,"draw");pages.add(graph,"graph");
        installCanvasListeners();
        installToolShortcuts();

        // 插件机制：内置插件在界面就绪后安装，插件只依赖 MiniDrawContext。
        this.pluginManager = PluginManager.createDefault();
        pluginManager.installAll(this);
        if (pluginMenu.getItemCount() == 0) {
            JMenuItem noneItem = new JMenuItem("（没有可用插件）");
            noneItem.setEnabled(false);
            pluginMenu.add(noneItem);
        }

        controller.addChangeListener(new Runnable() {
            @Override
            public void run() {
                refreshUi();
            }
        });
        refreshUi();
        setLocationRelativeTo(null);
        graphMode(true);
    }

    /** 根据屏幕大小选择一个合适的初始窗口尺寸，避免在小屏幕上超出边界。 */
    private void applyAdaptiveSize() {
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int width = Math.min(1520, Math.max(900, screen.width - 56));
        int height = Math.min(980, Math.max(600, screen.height - 96));
        setSize(width, height);
        // 工具栏使用横向滚动，因此窗口可以缩小到较小的尺寸
        setMinimumSize(new Dimension(Math.min(900, width), Math.min(560, height)));
    }

    private void buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        javax.swing.JLabel brand = new javax.swing.JLabel("   MiniDraw 4.5    ");
        brand.setFont(brand.getFont().deriveFont(java.awt.Font.BOLD,16f));
        brand.setForeground(Studio.BLUE);
        menuBar.add(brand);
        JMenu fileMenu = new JMenu("文件");
        documents.menu(fileMenu);
        JMenuItem saveItem = new JMenuItem("导出为 PNG...");
        saveItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E, menuShortcutMask()));
        saveItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                savePng();
            }
        });
        fileMenu.add(saveItem);

        copyMenuItem = new JMenuItem("复制图片到剪贴板");
        copyMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_C,
                menuShortcutMask() | InputEvent.SHIFT_DOWN_MASK));
        copyMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copyToClipboard();
            }
        });
        fileMenu.add(copyMenuItem);
        fileMenu.addSeparator();
        JMenuItem exitItem = new JMenuItem("退出");
        exitItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                documents.close();
            }
        });
        fileMenu.add(exitItem);
        menuBar.add(fileMenu);

        JMenu editMenu = new JMenu("编辑");
        undoMenuItem = new JMenuItem("撤销");
        undoMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menuShortcutMask()));
        undoMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                undo();
            }
        });
        redoMenuItem = new JMenuItem("重做");
        redoMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Y, menuShortcutMask()));
        redoMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if(!graphActive) redo();
            }
        });
        deleteSelectedMenuItem = new JMenuItem("删除选中的图形");
        deleteSelectedMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        deleteSelectedMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelectedShape();
            }
        });
        clearMenuItem = new JMenuItem("清空画布");
        clearMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                clearCanvas();
            }
        });
        editMenu.add(undoMenuItem);
        editMenu.add(redoMenuItem);
        editMenu.addSeparator();
        editMenu.add(deleteSelectedMenuItem);
        editMenu.add(clearMenuItem);
        menuBar.add(editMenu);

        JMenu viewMenu = new JMenu("视图");
        gridCheckMenuItem = new JCheckBoxMenuItem("显示网格");
        gridCheckMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_G, menuShortcutMask()));
        gridCheckMenuItem.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                controller.setGridVisible(gridCheckMenuItem.isSelected());
            }
        });
        viewMenu.add(gridCheckMenuItem);

        axisTicksCheckMenuItem = new JCheckBoxMenuItem("显示函数 X/Y/Z 轴范围与刻度", true);
        axisTicksCheckMenuItem.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                controller.setAxisTicksVisible(axisTicksCheckMenuItem.isSelected());
            }
        });
        viewMenu.add(axisTicksCheckMenuItem);

        cursorCoordsCheckMenuItem = new JCheckBoxMenuItem("显示光标所在点坐标", true);
        cursorCoordsCheckMenuItem.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                controller.setCursorCoordsVisible(cursorCoordsCheckMenuItem.isSelected());
            }
        });
        viewMenu.add(cursorCoordsCheckMenuItem);
        menuBar.add(viewMenu);

        JMenu functionMenu = new JMenu("函数绘图");
        JMenuItem plot2DItem = new JMenuItem("二维函数绘图工作台 (y=f(x) / 极坐标 / 参数方程)...");
        plot2DItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openFunctionPlotDialog(0, canvasPanel.getSelectedShape());
            }
        });
        JMenuItem plot3DItem = new JMenuItem("三维曲面绘图工作台 (z=f(x,y) 光照曲面)...");
        plot3DItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openFunctionPlotDialog(1, canvasPanel.getSelectedShape());
            }
        });
        JMenuItem tool2DItem = new JMenuItem("切换到二维函数拖拽工具 (快捷键 F)");
        tool2DItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                controller.setTool(ToolType.FUNCTION_2D);
                statusBar.setMessage("已切换到二维函数工具：在画布上按住左键拖动即可绘制当前二维函数");
            }
        });
        JMenuItem tool3DItem = new JMenuItem("切换到三维函数工具 (快捷键 M：空白拖拽新建，点已有3D图左键旋转)");
        tool3DItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                controller.setTool(ToolType.FUNCTION_3D);
                statusBar.setMessage("已切换到三维函数工具(M)：在空白处左键拖动新建，在已有三维图上左键或右键拖动 360° 旋转");
            }
        });
        JMenuItem brush3DItem = new JMenuItem("切换到三维空间画笔 (快捷键 B：在三维函数曲面上作画)");
        brush3DItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                controller.setTool(ToolType.BRUSH_3D);
                statusBar.setMessage("已切换到三维画笔(B)：左键在三维曲面或空间平面上作画，右键拖动 360° 旋转视角观察");
            }
        });
        JMenuItem full3DSpaceItem = new JMenuItem("一键新建全画布三维函数与自由手绘空间");
        full3DSpaceItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createFullCanvas3DSpace();
            }
        });
        functionMenu.add(plot2DItem);
        functionMenu.add(plot3DItem);
        functionMenu.addSeparator();
        functionMenu.add(full3DSpaceItem);
        functionMenu.add(tool2DItem);
        functionMenu.add(tool3DItem);
        functionMenu.add(brush3DItem);
        menuBar.add(functionMenu);

        pluginMenu = new JMenu("插件");
        menuBar.add(pluginMenu);

        JMenu helpMenu = new JMenu("帮助");
        JMenuItem usageItem = new JMenuItem("使用说明");
        usageItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showUsage();
            }
        });
        JMenuItem aboutItem = new JMenuItem("关于 MiniDraw");
        aboutItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showAbout();
            }
        });
        helpMenu.add(usageItem);
        helpMenu.add(aboutItem);
        menuBar.add(helpMenu);

        setJMenuBar(menuBar);
        bindExtraShortcuts();
    }

    /** Ctrl+Y 已由菜单加速键占用，这里额外注册 Ctrl+Shift+Z 作为重做快捷键。 */
    private void bindExtraShortcuts() {
        final String redoKey = "minidraw.redo";
        InputMap inputMap = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,
                menuShortcutMask() | InputEvent.SHIFT_DOWN_MASK), redoKey);
        getRootPane().getActionMap().put(redoKey, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                if(!graphActive) redo();
            }
        });
    }

    /** 为每个工具注册字母快捷键（V 选择、P 画笔、R 矩形……）。 */
    private void installToolShortcuts() {
        InputMap inputMap = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        for (final ToolType toolType : ToolType.values()) {
            final int keyCode = KeyEvent.getExtendedKeyCodeForChar(
                    Character.toUpperCase(toolType.getShortcut()));
            if (keyCode == KeyEvent.VK_UNDEFINED) {
                continue;
            }
            final String actionKey = "minidraw.tool." + toolType.name();
            inputMap.put(KeyStroke.getKeyStroke(keyCode, 0), actionKey);
            getRootPane().getActionMap().put(actionKey, new AbstractAction() {
                private static final long serialVersionUID = 1L;

                @Override
                public void actionPerformed(ActionEvent e) {
                    // 粗细/字号输入框、下拉框获得焦点时不切换工具，避免用户输入内容时误触
                    if (graphActive || isTextInputFocused()) {
                        return;
                    }
                    controller.setTool(toolType);
                }
            });
        }
    }

    /** 当前焦点是否在文本输入控件（JSpinner 编辑器、JComboBox 等）中。 */
    private static boolean isTextInputFocused() {
        Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focusOwner == null) {
            return false;
        }
        if (focusOwner instanceof JTextComponent || focusOwner instanceof JComboBox) {
            return true;
        }
        return SwingUtilities.getAncestorOfClass(JComboBox.class, focusOwner) != null;
    }

    /** 当前平台的菜单快捷键修饰符（Windows/Linux 为 Ctrl，macOS 为 Command）。 */
    @SuppressWarnings("deprecation")
    private static int menuShortcutMask() {
        return Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
    }

    private Studio studio;
    final GraphPanel graph;
    private final javax.swing.JPanel pages=new javax.swing.JPanel(new java.awt.CardLayout());
    private boolean graphActive;
    boolean isGraphMode(){return graphActive;}
    public void graphMode(boolean enabled){
        graphActive=enabled;
        if(!enabled)graph.stop();
        getJMenuBar().setVisible(!enabled);
        ((java.awt.CardLayout)pages.getLayout()).show(pages,enabled?"graph":"draw");
        validate();
        if(enabled)graph.plane.requestFocusInWindow();else canvasPanel.requestFocusInWindow();
    }
    private final Documents documents;
    public void toggleTheme() {studio.switchTheme();}
    public void showDemo() { studio.demo(); }

    private void installCanvasListeners() {
        MouseAdapter coordinateListener = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                statusBar.setCoordinate(canvasPanel.world(e).x, canvasPanel.world(e).y);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                statusBar.setCoordinate(canvasPanel.world(e).x, canvasPanel.world(e).y);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                statusBar.clearCoordinate();
            }
        };
        canvasPanel.addMouseMotionListener(coordinateListener);
        canvasPanel.addMouseListener(coordinateListener);

        canvasPanel.setStatusListener(new CanvasPanel.StatusListener() {
            @Override
            public void showStatus(String message) {
                statusBar.setMessage(message);
            }
        });

        canvasPanel.setSelectionListener(new CanvasPanel.SelectionListener() {
            @Override
            public void selectionChanged(boolean hasSelection) {
                if (studio!=null) studio.refresh();
                if (deleteSelectedMenuItem != null) {
                    deleteSelectedMenuItem.setEnabled(hasSelection);
                }
            }
        });

        canvasPanel.setFunctionEditListener(new CanvasPanel.FunctionEditListener() {
            @Override
            public void editFunctionShape(MyShape functionShape) {
                int tab = (functionShape instanceof Function3DShape) ? 1 : 0;
                openFunctionPlotDialog(tab, functionShape);
            }
        });

        addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                canvasPanel.cancelDrawing();
            }
        });
    }

    /** 控制器状态变化后刷新菜单可用状态、工具栏和状态栏。 */
    private void refreshUi() {
        undoMenuItem.setEnabled(controller.canUndo());
        redoMenuItem.setEnabled(controller.canRedo());
        clearMenuItem.setEnabled(controller.getShapeCount() > 0);
        deleteSelectedMenuItem.setEnabled(canvasPanel.hasSelection());
        copyMenuItem.setEnabled(controller.getShapeCount() > 0);
        gridCheckMenuItem.setSelected(controller.isGridVisible());
        if (axisTicksCheckMenuItem != null) {
            axisTicksCheckMenuItem.setSelected(controller.isAxisTicksVisible());
        }
        if (cursorCoordsCheckMenuItem != null) {
            cursorCoordsCheckMenuItem.setSelected(controller.isCursorCoordsVisible());
        }
        statusBar.setSettings(controller.getTool(), controller.getColor(),
                controller.getStrokeWidth(), controller.getLineStyle(),
                controller.isFilled(), controller.getShapeCount());
        toolBar.refreshFromController();

    }

    @Override
    public void undo() {
        EditAction action = controller.undo();
        if (action == null) {
            statusBar.setMessage("没有可以撤销的操作了");
        } else {
            statusBar.setMessage("已撤销：" + action.getDescription() + "（按 Ctrl+Y 可重做）");
        }
    }

    @Override
    public void redo() {
        EditAction action = controller.redo();
        if (action == null) {
            statusBar.setMessage("没有可以重做的操作了");
        } else {
            statusBar.setMessage("已重做：" + action.getDescription());
        }
    }

    @Override
    public void clearCanvas() {
        if (controller.clearCanvas()) {
            statusBar.setMessage("画布已清空，按 Ctrl+Z 可以撤销这次清空");
        } else {
            statusBar.setMessage("画布已经是空的了");
        }
    }

    /** 删除当前选中的图形；没有选中时给出操作提示。 */
    public void deleteSelectedShape() {
        if (!canvasPanel.deleteSelected() && !canvasPanel.hasSelection()) {
            statusBar.setMessage("没有选中的图形：先按 V 切换到选择工具，再点击图形");
        }
    }

    /** 把当前画布内容复制为图片到系统剪贴板。 */
    public void copyToClipboard() {
        try {
            BufferedImage image = ImageExporter.render(controller.getShapes(),canvasPanel.contentBounds(),1);
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            clipboard.setContents(new ImageSelection(image), null);
            statusBar.setMessage("已复制图片到剪贴板：" + image.getWidth() + " × " + image.getHeight()
                    + " 像素");
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "复制到剪贴板失败：\n" + ex.getMessage(),
                    "复制失败", JOptionPane.ERROR_MESSAGE);
            statusBar.setMessage("复制到剪贴板失败：" + ex.getMessage());
        }
    }

    @Override
    public void savePng() {
        JFileChooser chooser = new JFileChooser(lastSaveDirectory);
        chooser.setDialogTitle("导出为 PNG 图片");
        javax.swing.JComboBox<String> scale = new javax.swing.JComboBox<>(new String[]{"原始尺寸","2 × 高清","4 × 高清"});
        javax.swing.JCheckBox only = new javax.swing.JCheckBox("仅导出选中对象");
        MyShape selected=canvasPanel.getSelectedShape();
        only.setEnabled(selected!=null && selected.isVisible());
        JPanel accessory = new JPanel(new GridLayout(2,1,0,8));
        accessory.add(scale); accessory.add(only);
        JPanel holder=new JPanel(); holder.add(accessory);
        chooser.setAccessory(holder);
        chooser.setFileFilter(new FileNameExtensionFilter("PNG 图片 (*.png)", "png"));
        chooser.setSelectedFile(new File(defaultPngFileName()));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = ensurePngExtension(chooser.getSelectedFile());
        lastSaveDirectory = file.getAbsoluteFile().getParentFile();
        if (file.exists()) {
            int overwrite = JOptionPane.showConfirmDialog(this,
                    "文件已存在，是否覆盖？" + System.lineSeparator() + file.getAbsolutePath(),
                    "确认覆盖", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (overwrite != JOptionPane.YES_OPTION) {
                statusBar.setMessage("已取消导出");
                return;
            }
        }
        if (controller.getShapeCount() == 0) {
            int exportEmpty = JOptionPane.showConfirmDialog(this,
                    "画布当前是空的，导出的图片将是纯白背景。仍然导出吗？",
                    "导出空画布", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (exportEmpty != JOptionPane.YES_OPTION) {
                statusBar.setMessage("已取消导出");
                return;
            }
        }
        try {
            java.awt.Rectangle area = canvasPanel.contentBounds();
            java.util.List<MyShape> items = controller.getShapes();
            if(only.isSelected()) {
                area = new java.awt.Rectangle(selected.getBounds());
                area.grow(selected.getStrokeWidth()+6,selected.getStrokeWidth()+6);
                items = java.util.Collections.singletonList(selected);
            } else area=area.union(new java.awt.Rectangle(0,0,canvasPanel.getWidth(),canvasPanel.getHeight()));
            BufferedImage output=ImageExporter.render(items,area,1<<scale.getSelectedIndex());
            javax.imageio.ImageIO.write(output,"png",file);
            statusBar.setMessage("已导出：" + file.getAbsolutePath());
        } catch (IOException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, "导出 PNG 失败：\n" + ex.getMessage(),
                    "导出失败", JOptionPane.ERROR_MESSAGE);
            statusBar.setMessage("导出失败：" + ex.getMessage());
        }
    }

    private String defaultPngFileName() {
        return "MiniDraw_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date()) + ".png";
    }

    private File ensurePngExtension(File file) {
        if (file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
            return file;
        }
        return new File(file.getAbsolutePath() + ".png");
    }

    /** 打开二维/三维数学函数交互绘图工作台。 */
    public void openFunctionPlotDialog(int initialTab, MyShape editingShape) {
        FunctionPlotDialog dialog = new FunctionPlotDialog(
                this, controller, canvasPanel, initialTab, editingShape);
        dialog.setVisible(true);
    }

    /** 在画布中央创建一个大幅三维函数空间并自动切换到三维画笔（B），方便立即在函数上作画并旋转观察。 */
    private void createFullCanvas3DSpace() {
        int cw = Math.max(480, canvasPanel.getCanvasWidth());
        int ch = Math.max(320, canvasPanel.getCanvasHeight());
        int mx = Math.max(24, (int) (cw * 0.06));
        int my = Math.max(18, (int) (ch * 0.05));
        Function3DShape space = ShapeFactory.createFunction3D(
                mx, my, controller.getCurrentStyle(), controller.getFunction3DConfig());
        space.extendTo(cw - mx, ch - my);
        controller.commitShape(space);
        controller.setTool(ToolType.BRUSH_3D);
        statusBar.setMessage("已创建三维函数手绘空间并切换为「三维画笔(B)」：左键在函数上画画，右键拖动自由旋转三维视角！");
    }

    private void showUsage() {
        String message = "<html><body style='width:500px;font-family:sans-serif'>"
                + "<h3>MiniDraw 使用说明</h3>"
                + "<p><b>1. 绘制：</b>左栏选择工具，右栏设置颜色/粗细/线型/填充/字号，"
                + "然后在画布上按住鼠标左键拖动即可。</p>"
                + "<ul>"
                + "<li>自由画笔 / 橡皮擦：拖动绘制，单击留下一个点；</li>"
                + "<li>直线 / 箭头 / 矩形 / 圆角矩形 / 椭圆 / 三角形 / 菱形 / 五角星：拖动预览，松开完成；</li>"
                + "<li><b>二维函数 F</b>：拖动绘制二维函数图像（支持直角坐标 y=f(x)、极坐标 r=f(t)、参数方程 x(t),y(t)，开启「填充」可渲染积分阴影面积）；</li>"
                + "<li><b>三维函数 M</b>：拖动绘制二元函数 z=f(x,y) 的三维透视光照曲面（在三维图上<b>按住右键拖动</b>可 360° 旋转视角）；</li>"
                + "<li><b>函数工作台</b>：点击第二行工具栏「函数工作台」或「函数绘图」菜单，可自定义任意数学表达式、定义域、网格精度与 3D 视角，使用选择工具双击画布上已有的函数图也可再次编辑公式；</li>"
                + "<li>文字：点击画布后输入文字，字号由第二行“字号”控制；</li>"
                + "<li>选择 <b>V</b>：点击选中图形，拖动移动，按 Delete 或菜单删除；</li>"
                + "<li>取色器 <b>I</b>：点击画布任意位置取色；</li>"
                + "<li>填充：对矩形、圆角矩形、椭圆、三角形、菱形、五角星及二维函数积分区域生效；</li>"
                + "<li>网格：视图菜单可显示 20 像素网格（仅显示，不导出）。</li>"
                + "</ul>"
                + "<p><b>2. 编辑：</b>一次绘制、移动、旋转 3D 函数视角或删除各记为一步，可以撤销 / 重做；"
                + "清空画布也可以撤销。</p>"
                + "<p><b>3. 文件：</b>Ctrl+S 保存工程，Ctrl+E 导出 PNG；Ctrl+Shift+C 复制图片到剪贴板。</p>"
                + "<p><b>4. 快捷键：</b>V 选择、P 画笔、L 直线、A 箭头、R 矩形、U 圆角矩形、"
                + "O 椭圆、G 三角形、D 菱形、S 五角星、<b>F 二维函数、M 三维函数</b>、T 文字、E 橡皮擦、I 取色；"
                + "Ctrl+Z 撤销、Ctrl+Y 重做、Ctrl+Shift+Z 也可重做。</p>"
                + "<p><b>5. 插件：</b>“插件”菜单中可使用内置示例插件（二维+三维函数展板、随机图形、水印）；"
                + "开发者可实现 MiniDrawPlugin 接口扩展新功能。</p>"
                + "</body></html>";
        JOptionPane.showMessageDialog(this, message, "使用说明", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showAbout() {
        String message = "<html><div style='width:400px'>"
                + "<h3>MiniDraw 科学画图与函数可视化工具 4.0</h3>"
                + "<p>Java Swing / Java2D 课程设计项目</p>"
                + "<p>Swing + FlatLaf，内置递归下降数学表达式编译引擎与三维画家算法曲面渲染器。</p>"
                + "<p>功能：16 种绘图工具（含<b>二维函数绘图</b>：显函数 / 极坐标 / 参数方程 / 积分面积填充；"
                + "<b>三维函数曲面绘图</b>：画家算法深度排序 / Lambertian 光照 / 青绿高度渐变 / 鼠标 360° 交互旋转）、"
                + "颜色、粗细、线型、填充、字号、网格、撤销 / 重做 / 清空、移动与删除、复制图片、导出 PNG，以及可扩展的插件机制。</p>"
                + "<p style='color:#777777'>面向 3-4 人小组的 Java 面向对象课程设计项目</p>"
                + "</div></html>";
        JOptionPane.showMessageDialog(this, message, "关于 MiniDraw", JOptionPane.INFORMATION_MESSAGE);
    }

    // ---------- MiniDrawContext：提供给插件使用 ----------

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
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("菜单名称不能为空");
        }
        if (action == null) {
            throw new IllegalArgumentException("菜单动作不能为空");
        }
        JMenuItem item = new JMenuItem(name);
        item.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
        pluginMenu.add(item);
        pluginMenu.revalidate();
    }

    @Override
    public void addOverlay(CanvasOverlay overlay) {
        canvasPanel.addOverlay(overlay);
    }

    @Override
    public void showStatus(String message) {
        statusBar.setMessage(message);
    }

    /** 把 BufferedImage 包装成剪贴板可传输的对象。 */
    private static final class ImageSelection implements Transferable, ClipboardOwner {

        private final BufferedImage image;

        ImageSelection(BufferedImage image) {
            this.image = image;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return image;
        }

        @Override
        public void lostOwnership(Clipboard clipboard, Transferable contents) {
            // 剪贴板内容被其他程序替换，无需处理
        }
    }
}
