package minidraw.model;

import minidraw.shape.MyShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 画布数据模型：按绘制顺序保存所有图形。
 *
 * <p>本类属于「模型」层，不依赖任何 Swing 组件，方便单独测试。
 * 界面通过 {@link #addChangeListener(Runnable)} 注册回调，
 * 模型内容变化时自动收到通知并重绘画布。</p>
 */
public class DrawingModel {

    private final List<MyShape> shapes = new ArrayList<MyShape>();
    private final List<MyShape> readOnlyShapes = Collections.unmodifiableList(shapes);
    private final List<Runnable> listeners = new ArrayList<Runnable>();

    /** 追加一个图形到最上层。 */
    public void addShape(MyShape shape) {
        if (shape == null) {
            throw new IllegalArgumentException("图形不能为空");
        }
        shapes.add(shape);
        fireChanged();
    }

    /**
     * 在指定位置插入图形，用于撤销「删除图形」时恢复图层顺序。
     *
     * @param index 插入位置，0 表示最底层，范围 0 到当前图形数量
     * @param shape 要插入的图形
     */
    public void addShape(int index, MyShape shape) {
        if (shape == null) {
            throw new IllegalArgumentException("图形不能为空");
        }
        if (index < 0 || index > shapes.size()) {
            throw new IllegalArgumentException("插入位置超出范围：" + index);
        }
        shapes.add(index, shape);
        fireChanged();
    }

    /** 返回图形在列表中的位置；不存在或传入 null 时返回 -1。 */
    public int indexOf(MyShape shape) {
        if (shape == null) {
            return -1;
        }
        return shapes.indexOf(shape);
    }

    /** 移除指定图形；图形不存在时不触发通知。 */
    public void removeShape(MyShape shape) {
        if (shape == null) {
            return;
        }
        if (shapes.remove(shape)) {
            fireChanged();
        }
    }

    /**
     * 批量追加图形，保持列表原有顺序，用于撤销「清空画布」。
     * null 元素与列表中已经存在的图形会被跳过，只有真正新增图形才通知监听器。
     */
    public void addAllShapes(List<MyShape> newShapes) {
        if (newShapes == null) {
            throw new IllegalArgumentException("图形列表不能为空");
        }
        boolean changed = false;
        for (MyShape shape : newShapes) {
            if (shape != null && !shapes.contains(shape)) {
                shapes.add(shape);
                changed = true;
            }
        }
        if (changed) {
            fireChanged();
        }
    }

    /** 清空画布；本来就是空的时候不触发通知。 */
    public void clear() {
        if (shapes.isEmpty()) {
            return;
        }
        shapes.clear();
        fireChanged();
    }

    /**
     * 返回只读的图形列表。
     * 界面遍历绘制时使用该列表，任何试图直接修改它的代码都会抛出异常。
     */
    public List<MyShape> getShapes() {
        return readOnlyShapes;
    }

    public boolean isEmpty() {
        return shapes.isEmpty();
    }

    public int size() {
        return shapes.size();
    }

    /** 注册模型变化监听器；传入 null 会被忽略。 */
    public void addChangeListener(Runnable listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    private void fireChanged() {
        // 复制一份再遍历，避免监听器在回调中增删监听器导致并发修改异常
        for (Runnable listener : new ArrayList<Runnable>(listeners)) {
            listener.run();
        }
    }
}
