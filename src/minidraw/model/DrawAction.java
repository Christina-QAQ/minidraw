package minidraw.model;

import minidraw.shape.MyShape;

/**
 * 「绘制一个图形」对应的可撤销操作。
 *
 * <p>撤销 = 从模型里移除该图形；重做 = 再把它加回模型。
 * 注意重做时图形会被追加到最上层，这符合用户对「重做」的直觉。</p>
 */
public class DrawAction implements EditAction {

    private final DrawingModel model;
    private final MyShape shape;

    public DrawAction(DrawingModel model, MyShape shape) {
        if (model == null || shape == null) {
            throw new IllegalArgumentException("模型和图形不能为空");
        }
        this.model = model;
        this.shape = shape;
    }

    @Override
    public void undo() {
        model.removeShape(shape);
    }

    @Override
    public void redo() {
        model.addShape(shape);
    }

    @Override
    public String getDescription() {
        return shape.getToolType().getDisplayName();
    }

    /** 本次操作绘制的图形。 */
    public MyShape getShape() {
        return shape;
    }
}
