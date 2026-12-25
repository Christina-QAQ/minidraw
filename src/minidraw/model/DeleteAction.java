package minidraw.model;

import minidraw.shape.MyShape;

/**
 * 「删除一个图形」对应的可撤销操作。
 *
 * <p>删除时记录图形原来的索引，撤销时按原位置插回模型，
 * 这样恢复后的图层顺序与删除前一致，不会把图形错误地放到最上层。</p>
 */
public class DeleteAction implements EditAction {

    private final DrawingModel model;
    private final MyShape shape;
    private final int index;

    public DeleteAction(DrawingModel model, MyShape shape, int index) {
        if (model == null || shape == null) {
            throw new IllegalArgumentException("模型和图形不能为空");
        }
        if (index < 0) {
            throw new IllegalArgumentException("图形索引不能为负");
        }
        this.model = model;
        this.shape = shape;
        this.index = index;
    }

    @Override
    public void undo() {
        model.addShape(index, shape);
    }

    @Override
    public void redo() {
        model.removeShape(shape);
    }

    @Override
    public String getDescription() {
        return "删除图形";
    }

    public MyShape getShape() {
        return shape;
    }

    public int getIndex() {
        return index;
    }
}
