package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.math.MathExpression;
import minidraw.shape.Function2DConfig;
import minidraw.shape.Function2DShape;
import minidraw.shape.Function3DConfig;
import minidraw.shape.Function3DShape;
import minidraw.shape.MyShape;
import minidraw.shape.ShapeFactory;
import minidraw.shape.ShapeStyle;
import minidraw.shape.ToolType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;

/**
 * 二维与三维数学函数交互绘图工作台对话框。
 *
 * <p>功能亮点：</p>
 * <ul>
 *   <li>支持二维直角坐标 {@code y=f(x)}、极坐标 {@code r=f(t)}、参数方程 {@code (x(t),y(t))}；</li>
 *   <li>支持三维二元曲面 {@code z=f(x,y)} 的彩虹高度渐变、主题色光照和三维透视线框绘制；</li>
 *   <li>右侧提供实时交互预览画布，在三维模式下支持直接按住鼠标拖动 360° 旋转视角；</li>
 *   <li>区间输入框支持直接填写数学常数表达式（如 {@code -2*pi}、{@code 2*pi}）；</li>
 *   <li>既可一键插入到主画布，也可将配置绑定到工具栏的「二维函数 / 三维函数」工具在画布任意拖拽绘制，
 *       还可以双击画布上已有的函数图形进行二次编辑。</li>
 * </ul>
 */
public class FunctionPlotDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final DrawingController controller;
    private final CanvasPanel canvasPanel;
    private final MyShape editingShape;

    private final JTabbedPane tabbedPane = new JTabbedPane();
    private final PreviewPanel previewPanel = new PreviewPanel();
    private final JLabel statusHintLabel = new JLabel(" ");

    // ---------- 2D 控件 ----------
    private JComboBox<Function2DConfig.Preset> preset2DCombo;
    private JComboBox<Function2DConfig.Mode> mode2DCombo;
    private JLabel primary2DLabel;
    private JTextField primary2DField;
    private JLabel secondary2DLabel;
    private JTextField secondary2DField;
    private JTextField minVar2DField;
    private JTextField maxVar2DField;
    private JCheckBox autoY2DCheck;
    private JTextField minY2DField;
    private JTextField maxY2DField;
    private JSpinner samples2DSpinner;
    private JCheckBox axes2DCheck;
    private JCheckBox formula2DCheck;
    private JCheckBox fill2DCheck;

    // ---------- 3D 控件 ----------
    private JComboBox<Function3DConfig.Preset> preset3DCombo;
    private JTextField expr3DField;
    private JTextField minX3DField;
    private JTextField maxX3DField;
    private JTextField minY3DField;
    private JTextField maxY3DField;
    private JCheckBox autoZ3DCheck;
    private JTextField minZ3DField;
    private JTextField maxZ3DField;
    private JComboBox<Function3DConfig.ColorMode> colorMode3DCombo;
    private JSpinner gridSteps3DSpinner;
    private JSlider yaw3DSlider;
    private JSlider pitch3DSlider;
    private JCheckBox axesBox3DCheck;
    private JCheckBox ticks3DCheck;
    private JCheckBox formula3DCheck;

    private boolean syncingControls;

    /**
     * 打开函数绘图工作台。
     *
     * @param owner        父窗口
     * @param controller   绘图控制器
     * @param canvasPanel  主画布
     * @param initialTab   初始标签页（0 = 二维函数，1 = 三维曲面）
     * @param editingShape 若由双击画布上已有函数图形打开，则传入该图形；否则传 null
     */
    public FunctionPlotDialog(JFrame owner,
                              DrawingController controller,
                              CanvasPanel canvasPanel,
                              int initialTab,
                              MyShape editingShape) {
        super(owner, "函数工作台", true);
        this.controller = controller;
        this.canvasPanel = canvasPanel;
        this.editingShape = editingShape;

        setLayout(new BorderLayout(10, 10));
        JPanel root = new JPanel(new BorderLayout(12, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        setContentPane(root);

        tabbedPane.addTab("二维函数绘制 (2D)", build2DPanel());
        tabbedPane.addTab("三维曲面绘制 (3D)", build3DPanel());
        tabbedPane.setPreferredSize(new Dimension(436, 480));

        JPanel rightPanel = new JPanel(new BorderLayout(0, 6));
        rightPanel.setBorder(BorderFactory.createTitledBorder("实时预览"));
        rightPanel.add(previewPanel, BorderLayout.CENTER);
        statusHintLabel.setPreferredSize(new Dimension(200,25));
        statusHintLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        statusHintLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        rightPanel.add(statusHintLabel, BorderLayout.SOUTH);

        root.add(tabbedPane, BorderLayout.WEST);
        root.add(rightPanel, BorderLayout.CENTER);
        root.add(buildBottomButtons(), BorderLayout.SOUTH);

        // 初始化表单数据
        if (editingShape instanceof Function2DShape) {
            load2DConfig(((Function2DShape) editingShape).getConfig());
            fill2DCheck.setSelected(editingShape.isFilled());
            load3DConfig(controller.getFunction3DConfig());
            tabbedPane.setSelectedIndex(0);
        } else if (editingShape instanceof Function3DShape) {
            load2DConfig(controller.getFunction2DConfig());
            load3DConfig(((Function3DShape) editingShape).getConfig());
            tabbedPane.setSelectedIndex(1);
        } else {
            load2DConfig(controller.getFunction2DConfig());
            fill2DCheck.setSelected(controller.isFilled());
            load3DConfig(controller.getFunction3DConfig());
            tabbedPane.setSelectedIndex(initialTab == 1 ? 1 : 0);
        }

        tabbedPane.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                refreshPreview();
            }
        });

        refreshPreview();
        setSize(Math.min(1040,owner.getWidth()),Math.min(740,owner.getHeight()));
        setMinimumSize(new Dimension(820, 540));
        setLocationRelativeTo(owner);
    }

    private JPanel build2DPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 4, 2, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;

        List<Function2DConfig.Preset> presets = Function2DConfig.presets();
        preset2DCombo = new JComboBox<Function2DConfig.Preset>(
                presets.toArray(new Function2DConfig.Preset[0]));
        preset2DCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (syncingControls) {
                    return;
                }
                Object selected = preset2DCombo.getSelectedItem();
                if (selected instanceof Function2DConfig.Preset) {
                    load2DConfig(((Function2DConfig.Preset) selected).getConfig());
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "经典函数预设：", preset2DCombo);

        mode2DCombo = new JComboBox<Function2DConfig.Mode>(Function2DConfig.Mode.values());
        mode2DCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                update2DModeLabels();
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "坐标系类型：", mode2DCombo);

        primary2DLabel = new JLabel("函数 y = f(x)：");
        primary2DField = new JTextField("sin(x) + 0.5*cos(3*x)", 22);
        attachLiveRebuild(primary2DField);
        addFormRow(panel, gbc, row++, primary2DLabel, primary2DField);

        secondary2DLabel = new JLabel("纵坐标 y = g(t)：");
        secondary2DField = new JTextField("cos(t)", 22);
        attachLiveRebuild(secondary2DField);
        addFormRow(panel, gbc, row++, secondary2DLabel, secondary2DField);

        JPanel domainPanel = new JPanel(new java.awt.GridLayout(1,2,8,0));
        minVar2DField = new JTextField("-2*pi", 7);
        maxVar2DField = new JTextField("2*pi", 7);
        attachLiveRebuild(minVar2DField);
        attachLiveRebuild(maxVar2DField);
        domainPanel.add(minVar2DField);
        domainPanel.add(maxVar2DField);
        addFormRow(panel, gbc, row++, "自变量区间：", domainPanel);

        autoY2DCheck = new JCheckBox("自动缩放最佳 Y 轴范围", true);
        autoY2DCheck.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean manual = !autoY2DCheck.isSelected();
                minY2DField.setEnabled(manual);
                maxY2DField.setEnabled(manual);
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "纵轴自适应：", autoY2DCheck);

        JPanel yRangePanel = new JPanel(new java.awt.GridLayout(1,2,8,0));
        minY2DField = new JTextField("-3.0", 6);
        maxY2DField = new JTextField("3.0", 6);
        minY2DField.setEnabled(false);
        maxY2DField.setEnabled(false);
        attachLiveRebuild(minY2DField);
        attachLiveRebuild(maxY2DField);
        yRangePanel.add(minY2DField);
        yRangePanel.add(maxY2DField);
        addFormRow(panel, gbc, row++, "手动纵轴区间：", yRangePanel);

        samples2DSpinner = new JSpinner(new SpinnerNumberModel(
                Function2DConfig.DEFAULT_SAMPLES,
                Function2DConfig.MIN_SAMPLES,
                Function2DConfig.MAX_SAMPLES, 50));
        samples2DSpinner.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "采样精度点数：", samples2DSpinner);

        JPanel optionsPanel = new JPanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        axes2DCheck = new JCheckBox("显示直角坐标轴、箭头与参考网格", true);
        formula2DCheck = new JCheckBox("显示公式图例", true);
        fill2DCheck = new JCheckBox("填充积分区域或闭合曲线", false);
        ActionListener optListener = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        };
        axes2DCheck.addActionListener(optListener);
        formula2DCheck.addActionListener(optListener);
        fill2DCheck.addActionListener(optListener);
        optionsPanel.add(axes2DCheck);
        optionsPanel.add(formula2DCheck);
        optionsPanel.add(fill2DCheck);
        addFormRow(panel, gbc, row++, "显示与积分填充：", optionsPanel);

        JLabel syntaxTip = new JLabel(
                "<html><span style='color:#607D8B;font-size:10px'>"
                        + "支持语法：+ - * / ^ ( )，隐式乘法（如 2x、3sin(x)），常数 pi、e；<br>"
                        + "内置函数：sin cos tan cot asin acos atan sinh cosh tanh exp ln log sqrt cbrt abs sinc"
                        + "</span></html>");
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.weighty = 1.0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        panel.add(syntaxTip, gbc);

        update2DModeLabels();
        return panel;
    }

    private JPanel build3DPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 4, 2, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;

        List<Function3DConfig.Preset> presets = Function3DConfig.presets();
        preset3DCombo = new JComboBox<Function3DConfig.Preset>(
                presets.toArray(new Function3DConfig.Preset[0]));
        preset3DCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (syncingControls) {
                    return;
                }
                Object selected = preset3DCombo.getSelectedItem();
                if (selected instanceof Function3DConfig.Preset) {
                    load3DConfig(((Function3DConfig.Preset) selected).getConfig());
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "经典曲面预设：", preset3DCombo);

        expr3DField = new JTextField("sinc(sqrt(x^2 + y^2))", 22);
        attachLiveRebuild(expr3DField);
        addFormRow(panel, gbc, row++, "二元函数 z=f(x,y)：", expr3DField);

        JPanel xDomainPanel = new JPanel(new java.awt.GridLayout(1,2,8,0));
        minX3DField = new JTextField("-8", 6);
        maxX3DField = new JTextField("8", 6);
        attachLiveRebuild(minX3DField);
        attachLiveRebuild(maxX3DField);
        xDomainPanel.add(minX3DField);
        xDomainPanel.add(maxX3DField);
        addFormRow(panel, gbc, row++, "X 轴定义域：", xDomainPanel);

        JPanel yDomainPanel = new JPanel(new java.awt.GridLayout(1,2,8,0));
        minY3DField = new JTextField("-8", 6);
        maxY3DField = new JTextField("8", 6);
        attachLiveRebuild(minY3DField);
        attachLiveRebuild(maxY3DField);
        yDomainPanel.add(minY3DField);
        yDomainPanel.add(maxY3DField);
        addFormRow(panel, gbc, row++, "Y 轴定义域：", yDomainPanel);

        autoZ3DCheck = new JCheckBox("自动缩放最佳 Z 轴高度范围", true);
        autoZ3DCheck.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean manual = !autoZ3DCheck.isSelected();
                minZ3DField.setEnabled(manual);
                maxZ3DField.setEnabled(manual);
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "Z 轴自适应：", autoZ3DCheck);

        JPanel zRangePanel = new JPanel(new java.awt.GridLayout(1,2,8,0));
        minZ3DField = new JTextField("-1.0", 6);
        maxZ3DField = new JTextField("1.0", 6);
        minZ3DField.setEnabled(false);
        maxZ3DField.setEnabled(false);
        attachLiveRebuild(minZ3DField);
        attachLiveRebuild(maxZ3DField);
        zRangePanel.add(minZ3DField);
        zRangePanel.add(maxZ3DField);
        addFormRow(panel, gbc, row++, "手动 Z 轴范围：", zRangePanel);

        colorMode3DCombo = new JComboBox<Function3DConfig.ColorMode>(
                Function3DConfig.ColorMode.values());
        colorMode3DCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "曲面着色模式：", colorMode3DCombo);

        gridSteps3DSpinner = new JSpinner(new SpinnerNumberModel(
                Function3DConfig.DEFAULT_GRID_STEPS,
                Function3DConfig.MIN_GRID_STEPS,
                Function3DConfig.MAX_GRID_STEPS, 2));
        gridSteps3DSpinner.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "三维网格细分：", gridSteps3DSpinner);

        yaw3DSlider = new JSlider(-180, 180, 38);
        yaw3DSlider.setMajorTickSpacing(90);
        yaw3DSlider.setPaintTicks(true);
        yaw3DSlider.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "水平旋转角 Yaw：", yaw3DSlider);

        pitch3DSlider = new JSlider(-85, 85, 28);
        pitch3DSlider.setMajorTickSpacing(45);
        pitch3DSlider.setPaintTicks(true);
        pitch3DSlider.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
        addFormRow(panel, gbc, row++, "俯仰观察角 Pitch：", pitch3DSlider);

        JPanel opt3DPanel = new JPanel();
        opt3DPanel.setLayout(new BoxLayout(opt3DPanel, BoxLayout.Y_AXIS));
        axesBox3DCheck = new JCheckBox("显示三维空间坐标盒与 X/Y/Z 轴", true);
        ticks3DCheck = new JCheckBox("显示坐标范围与刻度", true);
        formula3DCheck = new JCheckBox("显示函数公式与观察角度标签", true);
        ActionListener opt3DListener = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        };
        axesBox3DCheck.addActionListener(opt3DListener);
        ticks3DCheck.addActionListener(opt3DListener);
        formula3DCheck.addActionListener(opt3DListener);
        opt3DPanel.add(axesBox3DCheck);
        opt3DPanel.add(ticks3DCheck);
        opt3DPanel.add(formula3DCheck);
        addFormRow(panel, gbc, row++, "空间辅助显示：", opt3DPanel);

        JLabel tip3D = new JLabel(
                "<html><span style='color:#607D8B;font-size:10px'>"
                        + "拖动预览图可旋转曲面，范围可输入 pi 等表达式。"
                        + "</span></html>");
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.weighty = 1.0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        panel.add(tip3D, gbc);

        return panel;
    }

    private JPanel buildBottomButtons() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));

        if (editingShape instanceof Function2DShape || editingShape instanceof Function3DShape) {
            JButton updateBtn = new JButton("更新图表");
            updateBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    applyToEditingShape();
                }
            });
            Studio.primary(updateBtn);
            bar.add(updateBtn);
        }

        JButton useToolBtn = new JButton("在画布上框选");
        useToolBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                activateAsTool();
            }
        });
        bar.add(useToolBtn);

        JButton insertBtn = new JButton("插入新图");
        insertBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                insertDirectlyToCanvas();
            }
        });
        if(editingShape==null) Studio.primary(insertBtn);
        bar.add(insertBtn);

        JButton closeBtn = new JButton("关闭");
        closeBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        bar.add(Box.createHorizontalStrut(4));
        bar.add(closeBtn);
        return bar;
    }

    private static void addFormRow(JPanel panel, GridBagConstraints gbc,
                                   int row, String labelText, java.awt.Component field) {
        addFormRow(panel, gbc, row, new JLabel(labelText), field);
    }

    private static void addFormRow(JPanel panel, GridBagConstraints gbc,
                                   int row, JLabel label, java.awt.Component field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.weightx = 0.0;
        gbc.weighty = 0.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }

    private void attachLiveRebuild(JTextField field) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                if (!syncingControls) {
                    refreshPreview();
                }
            }
        });
    }

    private void update2DModeLabels() {
        Function2DConfig.Mode mode = (Function2DConfig.Mode) mode2DCombo.getSelectedItem();
        if (mode == Function2DConfig.Mode.POLAR) {
            primary2DLabel.setText("极径 r = f(t)：");
            secondary2DLabel.setEnabled(false);
            secondary2DField.setEnabled(false);
        } else if (mode == Function2DConfig.Mode.PARAMETRIC) {
            primary2DLabel.setText("横坐标 x = f(t)：");
            secondary2DLabel.setEnabled(true);
            secondary2DField.setEnabled(true);
        } else {
            primary2DLabel.setText("函数 y = f(x)：");
            secondary2DLabel.setEnabled(false);
            secondary2DField.setEnabled(false);
        }
    }

    private void load2DConfig(Function2DConfig cfg) {
        syncingControls = true;
        try {
            mode2DCombo.setSelectedItem(cfg.getMode());
            update2DModeLabels();
            primary2DField.setText(cfg.getPrimaryExpression());
            if (!cfg.getSecondaryExpression().isEmpty()) {
                secondary2DField.setText(cfg.getSecondaryExpression());
            }
            minVar2DField.setText(formatBound(cfg.getMinVar()));
            maxVar2DField.setText(formatBound(cfg.getMaxVar()));
            autoY2DCheck.setSelected(cfg.isAutoYRange());
            minY2DField.setText(formatBound(cfg.getMinY()));
            maxY2DField.setText(formatBound(cfg.getMaxY()));
            minY2DField.setEnabled(!cfg.isAutoYRange());
            maxY2DField.setEnabled(!cfg.isAutoYRange());
            samples2DSpinner.setValue(Integer.valueOf(cfg.getSampleCount()));
            axes2DCheck.setSelected(cfg.isShowAxes());
            formula2DCheck.setSelected(cfg.isShowFormula());
        } finally {
            syncingControls = false;
        }
    }

    private void load3DConfig(Function3DConfig cfg) {
        syncingControls = true;
        try {
            expr3DField.setText(cfg.getExpression());
            minX3DField.setText(formatBound(cfg.getMinX()));
            maxX3DField.setText(formatBound(cfg.getMaxX()));
            minY3DField.setText(formatBound(cfg.getMinY()));
            maxY3DField.setText(formatBound(cfg.getMaxY()));
            autoZ3DCheck.setSelected(cfg.isAutoZRange());
            minZ3DField.setText(formatBound(cfg.getMinZ()));
            maxZ3DField.setText(formatBound(cfg.getMaxZ()));
            minZ3DField.setEnabled(!cfg.isAutoZRange());
            maxZ3DField.setEnabled(!cfg.isAutoZRange());
            colorMode3DCombo.setSelectedItem(cfg.getColorMode());
            gridSteps3DSpinner.setValue(Integer.valueOf(cfg.getGridSteps()));
            yaw3DSlider.setValue((int) Math.round(cfg.getYawDegrees()));
            pitch3DSlider.setValue((int) Math.round(cfg.getPitchDegrees()));
            axesBox3DCheck.setSelected(cfg.isShowAxesBox());
            ticks3DCheck.setSelected(cfg.isShowTicks());
            formula3DCheck.setSelected(cfg.isShowFormula());
        } finally {
            syncingControls = false;
        }
    }

    private static String formatBound(double val) {
        double piRatio = val / Math.PI;
        if (Math.abs(val) > 1e-4 && Math.abs(piRatio - Math.round(piRatio)) < 1e-4) {
            long k = Math.round(piRatio);
            if (k == 1) {
                return "pi";
            }
            if (k == -1) {
                return "-pi";
            }
            return k + "*pi";
        }
        if (Math.abs(val - Math.round(val)) < 1e-6) {
            return String.valueOf(Math.round(val));
        }
        return String.format(Locale.ROOT, "%.2f", val);
    }

    static double parseBound(String text, String fieldName) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " 不能为空");
        }
        double val = MathExpression.compile(text.trim()).evaluate(0.0);
        if (Double.isNaN(val) || Double.isInfinite(val)) {
            throw new IllegalArgumentException(fieldName + " 数值无效");
        }
        return val;
    }

    private Function2DConfig buildCurrent2DConfig() {
        Function2DConfig.Mode mode = (Function2DConfig.Mode) mode2DCombo.getSelectedItem();
        String primary = primary2DField.getText();
        String secondary = secondary2DField.getText();
        double minVar = parseBound(minVar2DField.getText(), "自变量下界");
        double maxVar = parseBound(maxVar2DField.getText(), "自变量上界");
        boolean autoY = autoY2DCheck.isSelected();
        double minY = autoY ? -2.0 : parseBound(minY2DField.getText(), "纵轴下界 minY");
        double maxY = autoY ? 2.0 : parseBound(maxY2DField.getText(), "纵轴上界 maxY");
        int samples = ((Number) samples2DSpinner.getValue()).intValue();
        return new Function2DConfig(mode, primary, secondary,
                minVar, maxVar, autoY, minY, maxY,
                samples, axes2DCheck.isSelected(), formula2DCheck.isSelected());
    }

    private Function3DConfig buildCurrent3DConfig() {
        String expr = expr3DField.getText();
        double minX = parseBound(minX3DField.getText(), "minX");
        double maxX = parseBound(maxX3DField.getText(), "maxX");
        double minY = parseBound(minY3DField.getText(), "minY");
        double maxY = parseBound(maxY3DField.getText(), "maxY");
        boolean autoZ = autoZ3DCheck.isSelected();
        double minZ = autoZ ? -1.0 : parseBound(minZ3DField.getText(), "minZ");
        double maxZ = autoZ ? 1.0 : parseBound(maxZ3DField.getText(), "maxZ");
        int steps = ((Number) gridSteps3DSpinner.getValue()).intValue();
        double yaw = yaw3DSlider.getValue();
        double pitch = pitch3DSlider.getValue();
        Function3DConfig.ColorMode colorMode =
                (Function3DConfig.ColorMode) colorMode3DCombo.getSelectedItem();
        return new Function3DConfig(expr, minX, maxX, minY, maxY,
                autoZ, minZ, maxZ,
                steps, yaw, pitch, colorMode,
                axesBox3DCheck.isSelected(), ticks3DCheck.isSelected(), formula3DCheck.isSelected());
    }

    private void refreshPreview() {
        try {
            if (tabbedPane.getSelectedIndex() == 0) {
                Function2DConfig cfg = buildCurrent2DConfig();
                ShapeStyle style = controller.getCurrentStyle().withFilled(fill2DCheck.isSelected());
                Function2DShape shape = new Function2DShape(16, 16, style, cfg);
                previewPanel.setPreviewShape(shape);
                statusHintLabel.setForeground(new Color(0x2E7D32));
                statusHintLabel.setText("二维函数就绪：" + cfg.getFormulaLabel());
            } else {
                Function3DConfig cfg = buildCurrent3DConfig();
                ShapeStyle style = controller.getCurrentStyle();
                Function3DShape shape = new Function3DShape(16, 16, style, cfg);
                previewPanel.setPreviewShape(shape);
                statusHintLabel.setForeground(new Color(0x1565C0));
                statusHintLabel.setText("三维曲面就绪：" + cfg.getFormulaLabel()
                        + "（按住预览图拖动可旋转 3D 视角）");
            }
        } catch (IllegalArgumentException ex) {
            statusHintLabel.setForeground(new Color(0xC62828));
            statusHintLabel.setText("表达式或区间提示：" + ex.getMessage());
            previewPanel.repaint();
        }
    }

    private void insertDirectlyToCanvas() {
        try {
            int cw = Math.max(400, canvasPanel.getCanvasWidth());
            int ch = Math.max(280, canvasPanel.getCanvasHeight());
            int boxW = Math.min(440, (int) (cw * 0.56));
            int boxH = Math.min(320, (int) (ch * 0.64));
            int offset = (controller.getShapeCount() % 5) * 18;
            int x1 = (int)((cw/2.0-canvasPanel.panX)/canvasPanel.zoom) - boxW/2 + offset;
            int y1 = (int)((ch/2.0-canvasPanel.panY)/canvasPanel.zoom) - boxH/2 + offset;

            if (tabbedPane.getSelectedIndex() == 0) {
                Function2DConfig cfg = buildCurrent2DConfig();
                controller.setFunction2DConfig(cfg);
                controller.setFilled(fill2DCheck.isSelected());
                ShapeStyle style = controller.getCurrentStyle().withFilled(fill2DCheck.isSelected());
                Function2DShape shape = ShapeFactory.createFunction2D(x1, y1, style, cfg);
                shape.extendTo(x1 + boxW, y1 + boxH);
                controller.commitShape(shape);
                canvasPanel.select(shape);
            } else {
                Function3DConfig cfg = buildCurrent3DConfig();
                controller.setFunction3DConfig(cfg);
                ShapeStyle style = controller.getCurrentStyle();
                Function3DShape shape = ShapeFactory.createFunction3D(x1, y1, style, cfg);
                shape.extendTo(x1 + boxW, y1 + boxH);
                controller.commitShape(shape);
                canvasPanel.select(shape);
            }
            dispose();
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "函数参数有误", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void activateAsTool() {
        try {
            if (tabbedPane.getSelectedIndex() == 0) {
                Function2DConfig cfg = buildCurrent2DConfig();
                controller.setFunction2DConfig(cfg);
                controller.setFilled(fill2DCheck.isSelected());
                controller.setTool(ToolType.FUNCTION_2D);
            } else {
                Function3DConfig cfg = buildCurrent3DConfig();
                controller.setFunction3DConfig(cfg);
                controller.setTool(ToolType.FUNCTION_3D);
            }
            dispose();
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "函数参数有误", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void applyToEditingShape() {
        try {
            if (editingShape instanceof Function2DShape && tabbedPane.getSelectedIndex() == 0) {
                Function2DShape s2d = (Function2DShape) editingShape;
                Function2DConfig newCfg = buildCurrent2DConfig();
                if(!s2d.getCurves().isEmpty() && newCfg.getMode()!=Function2DConfig.Mode.CARTESIAN)
                    throw new IllegalArgumentException("此图包含同轴曲线，请先移除附加曲线或另行插入新图。");
                Function2DConfig previous=s2d.getConfig();
                ShapeStyle old=s2d.getStyle(), next=old.withFilled(fill2DCheck.isSelected());
                controller.change("修改二维函数",()->{s2d.setConfig(newCfg);s2d.setStyle(next);},
                        ()->{s2d.setConfig(previous);s2d.setStyle(old);});
                controller.setFunction2DConfig(newCfg);
                dispose();
            } else if (editingShape instanceof Function3DShape && tabbedPane.getSelectedIndex() == 1) {
                Function3DShape s3d = (Function3DShape) editingShape;
                Function3DConfig newCfg = buildCurrent3DConfig();
                controller.commitUpdateFunction3D(s3d, s3d.getConfig(), newCfg, "修改三维函数");
                controller.setFunction3DConfig(newCfg);
                dispose();
            } else {
                insertDirectlyToCanvas();
            }
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "函数参数有误", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** 右侧实时交互预览画布，支持在 3D 模式下直接鼠标拖拽旋转 Yaw 与 Pitch。 */
    private final class PreviewPanel extends JPanel {

        private static final long serialVersionUID = 1L;

        private MyShape previewShape;
        private Point dragLast;

        PreviewPanel() {
            setBackground(Color.WHITE);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    dragLast = e.getPoint();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragLast == null || tabbedPane.getSelectedIndex() != 1) {
                        return;
                    }
                    int dx = e.getX() - dragLast.x;
                    int dy = e.getY() - dragLast.y;
                    dragLast = e.getPoint();

                    int newYaw = yaw3DSlider.getValue() + dx;
                    if (newYaw > 180) {
                        newYaw -= 360;
                    } else if (newYaw < -180) {
                        newYaw += 360;
                    }
                    int newPitch = Math.max(-85, Math.min(85, pitch3DSlider.getValue() + dy));

                    syncingControls = true;
                    try {
                        yaw3DSlider.setValue(newYaw);
                        pitch3DSlider.setValue(newPitch);
                    } finally {
                        syncingControls = false;
                    }
                    refreshPreview();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    dragLast = null;
                }
            };
            addMouseListener(adapter);
            addMouseMotionListener(adapter);
        }

        void setPreviewShape(MyShape shape) {
            this.previewShape = shape;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (previewShape != null) {
                    int margin = 14;
                    previewShape.extendTo(Math.max(margin + 20, getWidth() - margin),
                            Math.max(margin + 20, getHeight() - margin));
                    previewShape.draw(g2);
                }
            } finally {
                g2.dispose();
            }
        }
    }
}
