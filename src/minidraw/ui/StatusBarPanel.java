package minidraw.ui;

import minidraw.shape.LineStyle;
import minidraw.shape.ToolType;
import minidraw.util.Colors;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

/**
 * 底部状态栏：左侧显示当前工具、颜色、粗细、线型、填充和图形数量，
 * 中间显示操作提示，右侧显示鼠标坐标。
 */
public class StatusBarPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color BACKGROUND = new Color(0xF7F7F7);
    private static final Color BORDER_COLOR = new Color(0xD8D8D8);
    private static final Color TEXT_COLOR = new Color(0x555555);

    private final JLabel settingsLabel = new JLabel();
    private final JLabel messageLabel = new JLabel();
    private final JLabel coordinateLabel = new JLabel();

    /** 创建状态栏并放上初始提示。 */
    public StatusBarPanel() {
        super(new BorderLayout(12, 0));
        
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));

        Font font = UIManager.getFont("Label.font");
        if (font == null) {
            font = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
        font = font.deriveFont(Font.PLAIN, 12f);
        settingsLabel.setFont(font);
        messageLabel.setFont(font);
        coordinateLabel.setFont(font);
        
        
        

        add(settingsLabel, BorderLayout.WEST);
        add(messageLabel, BorderLayout.CENTER);
        add(coordinateLabel, BorderLayout.EAST);
        clearCoordinate();
        setMessage("滚轮缩放    中键平移    双击函数编辑    Ctrl+S 保存工程");
    }

    /**
     * 显示当前绘图参数。
     *
     * @param tool       当前工具
     * @param color      当前颜色
     * @param strokeWidth 当前线条粗细
     * @param lineStyle  当前线型
     * @param filled     是否填充
     * @param shapeCount 画布上的图形数量
     */
    public void setSettings(ToolType tool, Color color, int strokeWidth,
                            LineStyle lineStyle, boolean filled, int shapeCount) {
        String toolName = tool == null ? "未知" : tool.getDisplayName();
        String styleName = lineStyle == null ? "实线" : lineStyle.getDisplayName();
        settingsLabel.setText("  "+toolName+"     ·     "+shapeCount+" 个对象   ");
    }

    /** 兼容旧调用的简化版本：默认实线、不填充。 */
    public void setSettings(ToolType tool, Color color, int strokeWidth, int shapeCount) {
        setSettings(tool, color, strokeWidth, LineStyle.SOLID, false, shapeCount);
    }

    /** 设置中间区域的提示文字。 */
    public void setMessage(String message) {
        messageLabel.setText(message == null ? "" : message);
    }

    /** 右侧显示鼠标坐标。 */
    public void setCoordinate(int x, int y) {
        coordinateLabel.setText("x: " + x + ", y: " + y);
    }

    /** 鼠标离开画布后清空坐标显示。 */
    public void clearCoordinate() {
        coordinateLabel.setText("x: -, y: -");
    }
}
