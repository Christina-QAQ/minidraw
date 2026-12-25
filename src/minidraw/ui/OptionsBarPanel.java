package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.shape.Brush3DMode;
import minidraw.shape.LineStyle;
import minidraw.util.Colors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;

/**
 * 第二行工具栏：颜色、预设色、线条粗细、线型、填充、文字字号、网格，
 * 以及撤销 / 重做 / 清空 / 保存 PNG 四个常用动作。
 *
 * <p>所有控件都由 {@link DrawingController} 驱动；控件事件用 syncing
 * 保护，避免“控制器反向刷新界面”时又触发一次设置，形成死循环。</p>
 */
public class OptionsBarPanel extends JToolBar {

    private static final long serialVersionUID = 1L;

    private static final Color[] PRESET_COLORS = {
            Color.BLACK, new Color(0x555555), new Color(0xD32F2F), new Color(0xF57C00),
            new Color(0x388E3C), new Color(0x1976D2), new Color(0x8E24AA), new Color(0x795548)
    };

    private final DrawingController controller;
    private final DrawingActions actions;

    private final JButton colorButton = new JButton("颜色");
    private final JSpinner thicknessSpinner;
    private final JComboBox<LineStyle> lineStyleCombo;
    private final JToggleButton fillToggle = new JToggleButton("填充");
    private final JSpinner fontSizeSpinner;
    private final JCheckBox gridCheck = new JCheckBox("网格");
    private final JCheckBox axisTicksCheck = new JCheckBox("轴刻度", true);
    private final JCheckBox cursorCoordsCheck = new JCheckBox("光标坐标", true);
    private final JComboBox<Brush3DMode> brush3DModeCombo =
            new JComboBox<Brush3DMode>(Brush3DMode.values());
    private final JButton functionStudioButton = new JButton("函数工作台");
    private final JButton undoButton = new JButton(IconFactory.undo());
    private final JButton redoButton = new JButton(IconFactory.redo());
    private final JButton clearButton = new JButton(IconFactory.clear());
    private final JButton saveButton = new JButton(IconFactory.save());

    private Runnable functionStudioAction;
    private boolean syncing;

    /** 创建第二行工具栏。 */
    public OptionsBarPanel(DrawingController controller, DrawingActions actions) {
        if (controller == null) {
            throw new IllegalArgumentException("控制器不能为空");
        }
        if (actions == null) {
            throw new IllegalArgumentException("界面动作不能为空");
        }
        this.controller = controller;
        this.actions = actions;
        this.thicknessSpinner = new JSpinner(new SpinnerNumberModel(
                controller.getStrokeWidth(),
                DrawingController.MIN_STROKE_WIDTH,
                DrawingController.MAX_STROKE_WIDTH, 1));
        this.fontSizeSpinner = new JSpinner(new SpinnerNumberModel(
                controller.getFontSize(),
                DrawingController.MIN_FONT_SIZE,
                DrawingController.MAX_FONT_SIZE, 1));
        this.lineStyleCombo = new JComboBox<LineStyle>(LineStyle.values());

        setFloatable(false);
        setRollover(true);
        setFocusable(false);
        setLayout(new FlowLayout(FlowLayout.LEFT, 1, 2));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xD8D8D8)),
                BorderFactory.createEmptyBorder(2, 4, 2, 4)));

        addActionButtons();
        addSeparator();
        addColorControls();
        addSeparator();
        addStrokeControls();
        addSeparator();
        addStyleControls();
        addSeparator();
        addExtraControls();

        controller.addChangeListener(new Runnable() {
            @Override
            public void run() {
                refreshFromController();
            }
        });
        refreshFromController();
    }

    private void addActionButtons() {
        configureActionButton(undoButton, "撤销 (Ctrl+Z)", new Runnable() {
            @Override
            public void run() {
                actions.undo();
            }
        });
        configureActionButton(redoButton, "重做 (Ctrl+Y)", new Runnable() {
            @Override
            public void run() {
                actions.redo();
            }
        });
        configureActionButton(clearButton, "清空画布", new Runnable() {
            @Override
            public void run() {
                actions.clearCanvas();
            }
        });
        configureActionButton(saveButton, "导出为 PNG 图片 (Ctrl+S)", new Runnable() {
            @Override
            public void run() {
                actions.savePng();
            }
        });
    }

    private void configureActionButton(JButton button, String tooltip, final Runnable action) {
        button.setToolTipText(tooltip);
        button.setFocusable(false);
        button.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
        add(button);
    }

    private void addColorControls() {
        colorButton.setToolTipText("选择绘制颜色");
        colorButton.setIcon(IconFactory.colorSwatch(controller.getColor(), 16));
        colorButton.setFocusable(false);
        colorButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Color chosen = JColorChooser.showDialog(OptionsBarPanel.this,
                        "选择绘制颜色", controller.getColor());
                if (chosen != null) {
                    controller.setColor(chosen);
                }
            }
        });
        add(colorButton);

        for (final Color preset : PRESET_COLORS) {
            JButton swatch = new JButton(IconFactory.colorSwatch(preset, 13));
            swatch.setToolTipText("颜色 " + Colors.toHex(preset));
            swatch.setPreferredSize(new Dimension(20, 22));
            swatch.setContentAreaFilled(false);
            swatch.setFocusable(false);
            swatch.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    controller.setColor(preset);
                }
            });
            add(swatch);
        }
    }

    private void addStrokeControls() {
        add(smallLabel("粗细"));
        thicknessSpinner.setPreferredSize(new Dimension(56, 26));
        thicknessSpinner.setToolTipText("线条粗细（1-30 像素），只影响之后绘制的图形");
        thicknessSpinner.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!syncing) {
                    controller.setStrokeWidth(((Number) thicknessSpinner.getValue()).intValue());
                }
            }
        });
        add(thicknessSpinner);
    }

    private void addStyleControls() {
        add(smallLabel("线型"));
        lineStyleCombo.setPreferredSize(new Dimension(78, 26));
        lineStyleCombo.setToolTipText("线型：实线 / 虚线 / 点线");
        lineStyleCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!syncing && lineStyleCombo.getSelectedItem() instanceof LineStyle) {
                    controller.setLineStyle((LineStyle) lineStyleCombo.getSelectedItem());
                }
            }
        });
        add(lineStyleCombo);

        fillToggle.setToolTipText("填充图形内部（对矩形/圆角矩形/椭圆/三角形/菱形/五角星生效）");
        fillToggle.setFocusable(false);
        fillToggle.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                if (!syncing) {
                    controller.setFilled(fillToggle.isSelected());
                }
            }
        });
        add(fillToggle);

        add(smallLabel("字号"));
        fontSizeSpinner.setPreferredSize(new Dimension(52, 26));
        fontSizeSpinner.setToolTipText("文字工具的字号（12-72）");
        fontSizeSpinner.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!syncing) {
                    controller.setFontSize(((Number) fontSizeSpinner.getValue()).intValue());
                }
            }
        });
        add(fontSizeSpinner);
    }

    private void addExtraControls() {
        gridCheck.setToolTipText("显示 / 隐藏 20 像素网格（仅显示，不会导出到 PNG）");
        gridCheck.setFocusable(false);
        gridCheck.setOpaque(false);
        gridCheck.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                if (!syncing) {
                    controller.setGridVisible(gridCheck.isSelected());
                }
            }
        });
        add(gridCheck);

        axisTicksCheck.setToolTipText("显示 / 隐藏画布上二维与三维函数的 X、Y、Z 轴刻度数值和范围信息");
        axisTicksCheck.setFocusable(false);
        axisTicksCheck.setOpaque(false);
        axisTicksCheck.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                if (!syncing) {
                    controller.setAxisTicksVisible(axisTicksCheck.isSelected());
                }
            }
        });
        add(axisTicksCheck);

        cursorCoordsCheck.setToolTipText("在画布光标所在点旁实时显示坐标（在 2D/3D 函数上自动显示真实数学坐标 x, y, z）");
        cursorCoordsCheck.setFocusable(false);
        cursorCoordsCheck.setOpaque(false);
        cursorCoordsCheck.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                if (!syncing) {
                    controller.setCursorCoordsVisible(cursorCoordsCheck.isSelected());
                }
            }
        });
        add(cursorCoordsCheck);

        addSeparator();
        add(smallLabel("3D落笔"));
        brush3DModeCombo.setPreferredSize(new Dimension(102, 26));
        brush3DModeCombo.setToolTipText("三维画笔(B)的落笔模式：可贴合在三维函数曲面上作画，或在三维视角平面/基准面上立体作画");
        brush3DModeCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!syncing && brush3DModeCombo.getSelectedItem() instanceof Brush3DMode) {
                    controller.setBrush3DMode((Brush3DMode) brush3DModeCombo.getSelectedItem());
                }
            }
        });
        add(brush3DModeCombo);

        functionStudioButton.setIcon(IconFactory.tool(minidraw.shape.ToolType.FUNCTION_3D));
        functionStudioButton.setToolTipText("打开二维/三维数学函数绘图工作台（支持自定义公式、极坐标、参数方程与 3D 曲面旋转）");
        functionStudioButton.setFocusable(false);
        functionStudioButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (functionStudioAction != null) {
                    functionStudioAction.run();
                }
            }
        });
        add(functionStudioButton);
    }

    /** 设置点击「函数工作台」按钮时的回调动作。 */
    public void setFunctionStudioAction(Runnable functionStudioAction) {
        this.functionStudioAction = functionStudioAction;
    }

    /** 获取「函数工作台」按钮，便于测试。 */
    public JButton getFunctionStudioButton() {
        return functionStudioButton;
    }

    private static JLabel smallLabel(String text) {
        JLabel label = new JLabel(text);
        Font base = javax.swing.UIManager.getFont("Label.font");
        if (base == null) {
            base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
        label.setFont(base.deriveFont(Font.PLAIN, 12f));
        return label;
    }

    /** 控制器状态变化后，把最新值同步回所有控件。 */
    public void refreshFromController() {
        syncing = true;
        try {
            colorButton.setIcon(IconFactory.colorSwatch(controller.getColor(), 16));
            colorButton.setToolTipText("当前颜色 " + Colors.toHex(controller.getColor())
                    + "，点击自定义");
            thicknessSpinner.setValue(Integer.valueOf(controller.getStrokeWidth()));
            lineStyleCombo.setSelectedItem(controller.getLineStyle());
            fillToggle.setSelected(controller.isFilled());
            fontSizeSpinner.setValue(Integer.valueOf(controller.getFontSize()));
            gridCheck.setSelected(controller.isGridVisible());
            axisTicksCheck.setSelected(controller.isAxisTicksVisible());
            cursorCoordsCheck.setSelected(controller.isCursorCoordsVisible());
            brush3DModeCombo.setSelectedItem(controller.getBrush3DMode());
            undoButton.setEnabled(controller.canUndo());
            redoButton.setEnabled(controller.canRedo());
            clearButton.setEnabled(controller.getShapeCount() > 0);
            saveButton.setEnabled(true);
        } finally {
            syncing = false;
        }
    }

    /** 获取撤销按钮，便于测试或外部同步。 */
    public JButton getUndoButton() {
        return undoButton;
    }

    /** 获取保存按钮，便于测试或外部同步。 */
    public JButton getSaveButton() {
        return saveButton;
    }
}
