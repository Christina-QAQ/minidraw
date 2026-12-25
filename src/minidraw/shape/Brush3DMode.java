package minidraw.shape;

/**
 * 三维空间画笔的落笔投射模式。
 *
 * <p>因为鼠标输入是二维屏幕坐标 {@code (sx, sy)}，对应三维空间的一条视线射线，
 * 通过选择不同的三维约束方式，可将鼠标轨迹精确转化为三维空间点 {@code (x, y, z)}：</p>
 * <ul>
 *   <li>{@link #SURFACE_SNAP}：射线与三维函数曲面 {@code z = f(x, y)} 求交，笔迹直接贴合在三维曲面上；</li>
 *   <li>{@link #VIEW_PLANE}：落笔在正对当前相机视角的垂直三维平面上（滚轮可前后推拉深度，旋转视角后可在不同角度层层立体作画）；</li>
 *   <li>{@link #HORIZONTAL_Z}：落笔在三维水平基准面 {@code Z = d} 上（滚轮可上下升降该平面）；</li>
 *   <li>{@link #VERTICAL_Y}：落笔在三维竖直基准面 {@code Y = d} 上（滚轮可前后移动该平面）。</li>
 * </ul>
 */
public enum Brush3DMode {

    SURFACE_SNAP("吸附三维曲面"),
    VIEW_PLANE("视角垂直平面"),
    HORIZONTAL_Z("水平基准面 Z"),
    VERTICAL_Y("竖直基准面 Y");

    private final String displayName;

    Brush3DMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
