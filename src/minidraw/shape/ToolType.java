package minidraw.shape;

/**
 * 绘图工具类型。
 *
 * <p>枚举把「工具」「界面上显示的中文名称」「快捷键」绑定在一起，
 * 界面层不需要再写 switch 去翻译工具名称；工具栏按枚举顺序生成按钮，
 * 新增工具时只要在这里加一个枚举值，再在工厂里补一个分支即可。</p>
 *
 * <p>{@link #canDragCreate()} 用来区分两类工具：</p>
 * <ul>
 *   <li>拖动创建图形的工具（画笔、直线、矩形……），鼠标按下时立即创建预览；</li>
 *   <li>特殊交互工具（选择、文字、取色器），由画布单独处理鼠标事件。</li>
 * </ul>
 */
public enum ToolType {

    /** 选择/移动：点击图形选中，拖动移动，Delete 删除。 */
    SELECT("选择/移动", 'V', false),

    /** 自由画笔：按住鼠标拖动，记录连续的轨迹点。 */
    FREEHAND("自由画笔", 'P', true),

    /** 直线：从按下点画到松开点。 */
    LINE("直线", 'L', true),

    /** 箭头：直线 + 末端箭头。 */
    ARROW("箭头", 'A', true),

    /** 矩形：以按下点和松开点为对角线画矩形。 */
    RECTANGLE("矩形", 'R', true),

    /** 圆角矩形：以按下点和松开点为对角线画圆角矩形。 */
    ROUNDED_RECTANGLE("圆角矩形", 'U', true),

    /** 椭圆：以按下点和松开点为对角线所在的外接矩形画椭圆。 */
    ELLIPSE("椭圆", 'O', true),

    /** 三角形：底边在下、顶点在上的等腰三角形。 */
    TRIANGLE("三角形", 'G', true),

    /** 菱形：四个顶点分别位于包围盒四边中点。 */
    DIAMOND("菱形", 'D', true),

    /** 五角星：在包围盒内绘制十顶点星形。 */
    STAR("五角星", 'S', true),

    /** 二维函数：在包围盒内绘制直角坐标 y=f(x)、极坐标 r=f(t) 或参数方程曲线。 */
    FUNCTION_2D("二维函数", 'F', true),

    /** 三维函数：在包围盒内绘制二元函数 z=f(x,y) 的三维透视光照曲面或网格。 */
    FUNCTION_3D("三维函数", 'M', true),

    /** 三维画笔：在三维函数曲面上或三维空间任意视角平面上作画，笔迹保存在三维空间并随视角同步旋转。 */
    BRUSH_3D("三维画笔", 'B', false),

    /** 文字：在点击位置弹出输入框，输入后写入画布。 */
    TEXT("文字", 'T', false),

    /** 橡皮擦：用白色自由画笔覆盖，可撤销。 */
    ERASER("橡皮擦", 'E', true),

    /** 取色器：点击画布任意位置，把该处颜色设为当前颜色。 */
    EYEDROPPER("取色器", 'I', false);

    private final String displayName;
    private final char shortcut;
    private final boolean dragCreate;

    ToolType(String displayName, char shortcut, boolean dragCreate) {
        this.displayName = displayName;
        this.shortcut = shortcut;
        this.dragCreate = dragCreate;
    }

    /** 返回工具在界面上显示的中文名称。 */
    public String getDisplayName() {
        return displayName;
    }

    /** 工具快捷键字母（大写，不带修饰键）。 */
    public char getShortcut() {
        return shortcut;
    }

    /** 是否可以通过「按下—拖动—松开」创建图形。 */
    public boolean canDragCreate() {
        return dragCreate;
    }

    /**
     * 根据快捷键字母查找工具，找不到时返回 null。
     * 菜单绑定快捷键时使用。
     */
    public static ToolType forShortcut(char key) {
        char upper = Character.toUpperCase(key);
        for (ToolType type : values()) {
            if (type.shortcut == upper) {
                return type;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
