package minidraw.model;

import minidraw.shape.Function2DConfig;
import minidraw.shape.Function2DShape;
import minidraw.shape.Function3DConfig;
import minidraw.shape.Function3DShape;

/**
 * 「修改二维/三维函数配置或旋转三维视角」对应的可撤销操作（命令模式）。
 */
public class UpdateFunctionAction implements EditAction {

    private final Function2DShape shape2D;
    private final Function2DConfig oldConfig2D;
    private final Function2DConfig newConfig2D;

    private final Function3DShape shape3D;
    private final Function3DConfig oldConfig3D;
    private final Function3DConfig newConfig3D;

    private final String description;

    public UpdateFunctionAction(Function2DShape shape2D,
                                Function2DConfig oldConfig,
                                Function2DConfig newConfig) {
        if (shape2D == null || oldConfig == null || newConfig == null) {
            throw new IllegalArgumentException("二维函数图形与配置不能为空");
        }
        this.shape2D = shape2D;
        this.oldConfig2D = oldConfig;
        this.newConfig2D = newConfig;
        this.shape3D = null;
        this.oldConfig3D = null;
        this.newConfig3D = null;
        this.description = "修改二维函数";
    }

    public UpdateFunctionAction(Function3DShape shape3D,
                                Function3DConfig oldConfig,
                                Function3DConfig newConfig,
                                String description) {
        if (shape3D == null || oldConfig == null || newConfig == null) {
            throw new IllegalArgumentException("三维函数图形与配置不能为空");
        }
        this.shape2D = null;
        this.oldConfig2D = null;
        this.newConfig2D = null;
        this.shape3D = shape3D;
        this.oldConfig3D = oldConfig;
        this.newConfig3D = newConfig;
        this.description = (description == null || description.isEmpty())
                ? "修改三维函数"
                : description;
    }

    @Override
    public void undo() {
        if (shape2D != null) {
            shape2D.setConfig(oldConfig2D);
        } else if (shape3D != null) {
            shape3D.setConfig(oldConfig3D);
        }
    }

    @Override
    public void redo() {
        if (shape2D != null) {
            shape2D.setConfig(newConfig2D);
        } else if (shape3D != null) {
            shape3D.setConfig(newConfig3D);
        }
    }

    @Override
    public String getDescription() {
        return description;
    }
}
