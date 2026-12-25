package minidraw.model;

import minidraw.shape.Function3DShape;
import minidraw.shape.Stroke3D;

/**
 * 「在三维空间/三维函数曲面上画一笔」对应的可撤销操作（命令模式）。
 */
public class AddStroke3DAction implements EditAction {

    private final Function3DShape targetShape;
    private final Stroke3D stroke;

    public AddStroke3DAction(Function3DShape targetShape, Stroke3D stroke) {
        if (targetShape == null || stroke == null) {
            throw new IllegalArgumentException("三维目标图形与三维笔迹不能为空");
        }
        this.targetShape = targetShape;
        this.stroke = stroke;
    }

    @Override
    public void undo() {
        targetShape.removeStroke3D(stroke);
    }

    @Override
    public void redo() {
        targetShape.addStroke3D(stroke);
    }

    @Override
    public String getDescription() {
        if (stroke.getToolType() == null
                || stroke.getToolType() == minidraw.shape.ToolType.BRUSH_3D) {
            return "三维空间画笔";
        }
        return "三维" + stroke.getToolType().getDisplayName();
    }

    public Function3DShape getTargetShape() {
        return targetShape;
    }

    public Stroke3D getStroke() {
        return stroke;
    }
}
