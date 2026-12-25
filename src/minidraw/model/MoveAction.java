package minidraw.model;

import minidraw.shape.MyShape;

/**
 * 「移动一个图形」对应的可撤销操作，供选择/移动工具使用。
 *
 * <p>重做 = 再平移 (dx, dy)，撤销 = 反向平移 (-dx, -dy)。
 * 图形对象本身没有变，只是坐标改变，所以不需要从模型里增删。</p>
 */
public class MoveAction implements EditAction {

    private final DrawingModel model;
    private final MyShape shape;
    private final int dx;
    private final int dy;

    public MoveAction(DrawingModel model, MyShape shape, int dx, int dy) {
        if (model == null || shape == null) {
            throw new IllegalArgumentException("模型和图形不能为空");
        }
        this.model = model;
        this.shape = shape;
        this.dx = dx;
        this.dy = dy;
    }

    @Override
    public void undo() {
        shape.translate(-dx, -dy);
    }

    @Override
    public void redo() {
        shape.translate(dx, dy);
    }

    @Override
    public String getDescription() {
        return "移动图形";
    }

    public DrawingModel getModel() {
        return model;
    }

    public MyShape getShape() {
        return shape;
    }

    public int getDx() {
        return dx;
    }

    public int getDy() {
        return dy;
    }
}
