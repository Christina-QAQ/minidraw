package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.shape.ToolType;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.EnumMap;
import java.util.Map;

/**
 * 第一行工具栏：只放 16 种绘图工具按钮。
 *
 * <p>按钮由 {@link ToolType} 枚举驱动，新增工具时这里不需要改动：
 * 枚举里多一个值，工具栏就自动多一个按钮和快捷键提示。</p>
 */
public class ToolBarPanel extends JToolBar {

    private static final long serialVersionUID = 1L;

    private final DrawingController controller;
    private final Map<ToolType, JToggleButton> toolButtons =
            new EnumMap<ToolType, JToggleButton>(ToolType.class);
    private boolean syncing;

    /** 使用指定控制器创建工具行。 */
    public ToolBarPanel(DrawingController controller) {
        if (controller == null) {
            throw new IllegalArgumentException("控制器不能为空");
        }
        this.controller = controller;
        setFloatable(false);
        setRollover(true);
        setFocusable(false);
        setLayout(new FlowLayout(FlowLayout.LEFT, 2, 2));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xD8D8D8)),
                BorderFactory.createEmptyBorder(2, 8, 2, 8)));

        ButtonGroup group = new ButtonGroup();
        for (final ToolType toolType : ToolType.values()) {
            JToggleButton button = new JToggleButton(IconFactory.tool(toolType));
            button.setToolTipText("<html><b>" + toolType.getDisplayName()
                    + "</b>（快捷键 " + toolType.getShortcut() + "）<br>"
                    + hintFor(toolType) + "</html>");
            button.setFocusable(false);
            button.setPreferredSize(new Dimension(40, 32));
            button.addItemListener(new ItemListener() {
                @Override
                public void itemStateChanged(ItemEvent e) {
                    if (!syncing && e.getStateChange() == ItemEvent.SELECTED) {
                        controller.setTool(toolType);
                    }
                }
            });
            group.add(button);
            add(button);
            toolButtons.put(toolType, button);
        }

        controller.addChangeListener(new Runnable() {
            @Override
            public void run() {
                refreshFromController();
            }
        });
        refreshFromController();
    }

    private static String hintFor(ToolType toolType) {
        switch (toolType) {
            case SELECT:
                return "点击选中图形，拖动可移动，按 Delete 删除";
            case FREEHAND:
                return "按住鼠标左键拖动绘制连续线条，单击留下圆点";
            case TEXT:
                return "点击画布后输入文字，字号由右侧属性栏工具栏控制";
            case ERASER:
                return "按住鼠标左键拖动擦除（用白色笔迹覆盖）";
            case EYEDROPPER:
                return "点击画布任意位置，把该处颜色设为当前颜色";
            case FUNCTION_2D:
                return "按住左键拖动绘制二维函数图（y=f(x)/极坐标/参数方程）；点右侧属性栏「函数工作台」可自定义公式";
            case FUNCTION_3D:
                return "在空白处左键拖动新建三维函数曲面；在已有三维图上左键或右键拖动可 360° 自由旋转视角";
            case BRUSH_3D:
                return "在三维函数曲面上或三维空间中手绘（每一笔保存在三维空间！右键拖动旋转视角观察，滚轮调节三维深度）";
            default:
                return "按住鼠标左键拖动绘制，松开后固定";
        }
    }

    /** 根据控制器的当前工具同步按钮选中状态。 */
    public void refreshFromController() {
        syncing = true;
        try {
            JToggleButton button = toolButtons.get(controller.getTool());
            if (button != null) {
                button.setSelected(true);
            }
        } finally {
            syncing = false;
        }
    }

    /** 返回某个工具对应的按钮，便于测试或扩展。 */
    public JToggleButton getToolButton(ToolType toolType) {
        return toolButtons.get(toolType);
    }
}
