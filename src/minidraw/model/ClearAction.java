package minidraw.model;

import minidraw.shape.MyShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 「清空画布」对应的可撤销操作。
 *
 * <p>执行清空前先保存画布上所有图形的快照；
 * 撤销时按原顺序把图形加回模型，重做时再次清空。</p>
 */
public class ClearAction implements EditAction {

    private final DrawingModel model;
    private final List<MyShape> removedShapes;

    /**
     * @param model         被操作的模型
     * @param removedShapes 清空前画布上的图形快照
     */
    public ClearAction(DrawingModel model, List<MyShape> removedShapes) {
        if (model == null || removedShapes == null) {
            throw new IllegalArgumentException("模型和图形快照不能为空");
        }
        this.model = model;
        this.removedShapes = Collections.unmodifiableList(new ArrayList<MyShape>(removedShapes));
    }

    @Override
    public void undo() {
        model.addAllShapes(removedShapes);
    }

    @Override
    public void redo() {
        model.clear();
    }

    @Override
    public String getDescription() {
        return "清空画布";
    }

    /** 被清空的图形数量。 */
    public int getShapeCount() {
        return removedShapes.size();
    }
}
