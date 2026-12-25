package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.shape.*;
import javax.swing.*;
import java.awt.*;
import java.util.function.*;
import static minidraw.ui.Studio.*;

final class Inspector extends JPanel {
    private final Studio studio;
    private final DrawingController model;
    private MyShape target;
    private boolean updating;

    Inspector(Studio studio) {
        this.studio=studio; model=studio.model;
        setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(8,16,16,16));
    }

    private void section(String title) {
        add(Box.createVerticalStrut(10));
        line(this,new JSeparator(),6);
        JLabel l=new JLabel(title);
        l.setFont(l.getFont().deriveFont(Font.BOLD,14f));
        line(this,l,35);
    }

    private void field(String label,JComponent value) {
        JPanel p=row(); p.setBorder(BorderFactory.createEmptyBorder(4,0,4,0));
        p.add(new JLabel(label),BorderLayout.WEST); p.add(value);
        line(this,p,40);
    }

    private void check(String label,boolean value,Consumer<Boolean> callback) {
        JCheckBox c=new JCheckBox(label,value);
        c.addActionListener(e->callback.accept(c.isSelected()));
        line(this,c,32);
    }

    private <T> void combo(String label,T[] choices,T value,Consumer<T> update) {
        JComboBox<T> box=new JComboBox<>(choices);
        box.setSelectedItem(value);
        box.addActionListener(e->{ if(!updating) update.accept(box.getItemAt(box.getSelectedIndex())); });
        field(label,box);
    }

    private void slider(String label,int low,int high,int value,IntConsumer change) {
        JSlider s=new JSlider(low,high,Math.max(low,Math.min(high,value)));
        JLabel number=new JLabel(""+value,SwingConstants.RIGHT);
        number.setPreferredSize(new Dimension(32,28));
        JPanel p=row(); p.add(s); p.add(number,BorderLayout.EAST);
        s.addChangeListener(e->{
            number.setText(""+s.getValue());
            if(!s.getValueIsAdjusting() && !updating) change.accept(s.getValue());
        });
        field(label,p);
    }

    void refresh(MyShape shape) {
        if(updating) return;
        updating=true;
        try {
            target=shape; removeAll();
            ToolType t=shape==null?model.getTool():shape.getToolType();
            line(this,heading("属性"),40);
            JLabel label=new JLabel(shape==null?t.getDisplayName():shape.getToolType().getDisplayName(),
                    IconFactory.tool(t),SwingConstants.LEFT);
            label.setFont(label.getFont().deriveFont(Font.BOLD,14f));
            line(this,label,34);
            if(shape instanceof Function3DShape) surface((Function3DShape)shape);
            else {
                if(shape instanceof Function2DShape) {
                    Function2DShape f=(Function2DShape)shape;
                    formula(f.getConfig().getFormulaLabel(),0,f);
                    if(f.getConfig().getMode()==Function2DConfig.Mode.CARTESIAN)
                        line(this,button("＋  同轴曲线",()->studio.editCurve(f,null)),34);
                }
                if(t==ToolType.FUNCTION_3D || t==ToolType.FUNCTION_2D) {
                    if(shape==null) line(this,button("配置函数",()->studio.frame.openFunctionPlotDialog(
                            t==ToolType.FUNCTION_3D?1:0,null)),34);
                }
                if(t!=ToolType.SELECT && t!=ToolType.EYEDROPPER) style(t);
                if(shape==null && (t==ToolType.BRUSH_3D || (model.getShapes().stream().anyMatch(s->s instanceof Function3DShape) && t.canDragCreate())))
                    combo("3D 落笔",Brush3DMode.values(),model.getBrush3DMode(),model::setBrush3DMode);
            }
            if(shape!=null) {
                add(Box.createVerticalStrut(16));
                line(this,button("删除对象",()->model.deleteShape(shape)),34);
            }
            section("画布");
            check("显示网格",model.isGridVisible(),model::setGridVisible);
            check("坐标轴刻度",model.isAxisTicksVisible(),model::setAxisTicksVisible);
            check("光标坐标",model.isCursorCoordsVisible(),model::setCursorCoordsVisible);
            revalidate(); repaint();
        } finally { updating=false; }
    }

    private void formula(String text,int tab,MyShape s) {
        line(this,new JLabel("表达式"),29);
        JButton edit=button(text,()->studio.frame.openFunctionPlotDialog(tab,s));
        edit.setToolTipText("编辑公式与范围");
        edit.setHorizontalAlignment(SwingConstants.LEFT);
        line(this,edit,37); add(Box.createVerticalStrut(10));
    }

    private void apply(ShapeStyle next) {
        MyShape s=target;
        if(s==null) {
            model.setColor(next.getColor()); model.setStrokeWidth(next.getStrokeWidth());
            model.setLineStyle(next.getLineStyle()); model.setFilled(next.isFilled());
            model.setFontSize(next.getFontSize());
        } else {
            ShapeStyle old=s.getStyle();
            model.change("修改样式",()->s.setStyle(next),()->s.setStyle(old));
        }
    }

    private void style(ToolType t) {
        ShapeStyle st=target==null?model.getCurrentStyle():target.getStyle();
        section("外观");
        if(t!=ToolType.ERASER) {
            JButton color=button(String.format("#%06X",st.getColor().getRGB()&0xffffff),()->{
                Color c=JColorChooser.showDialog(this,"选择颜色",st.getColor());
                if(c!=null) apply(st.withColor(c));
            });
            color.setIcon(IconFactory.colorSwatch(st.getColor(),15)); field("颜色",color);
            JPanel palette=new JPanel(new GridLayout(1,6,5,0));
            for(int rgb:new int[]{0x1E293B,0x2463EB,0xE85649,0x0C9677,0x8959DB,0xF59A23}) {
                Color c=new Color(rgb);
                JButton swatch=button("",()->apply(st.withColor(c)));
                swatch.setBackground(c); swatch.setToolTipText(String.format("#%06X",rgb));
                palette.add(swatch);
            }
            line(this,palette,26);
        }
        if(t==ToolType.TEXT) slider("字号",12,72,st.getFontSize(),v->apply(st.withFontSize(v)));
        else {
            slider("线宽",1,30,st.getStrokeWidth(),v->apply(st.withStrokeWidth(v)));
            if(t!=ToolType.ERASER) {
                combo("线型",LineStyle.values(),st.getLineStyle(),l->apply(st.withLineStyle(l)));
                if(t!=ToolType.LINE && t!=ToolType.FREEHAND && t!=ToolType.ARROW)
                    check("填充",st.isFilled(),v->apply(st.withFilled(v)));
            }
        }
    }

    private void surface(Function3DShape s) {
        Function3DConfig c=s.getConfig();
        Consumer<Function3DConfig> change=v->model.commitUpdateFunction3D(s,c,v,"调整曲面");
        formula(c.getFormulaLabel().replace("sqrt(","√(").replace("^2","²"),1,s);
        JTextField[] limits=new JTextField[4];
        double[] values={c.getMinX(),c.getMaxX(),c.getMinY(),c.getMaxY()};
        for(int i=0;i<4;i++) limits[i]=new JTextField(""+values[i]);
        for(int i=0;i<4;i+=2) {
            JPanel p=new JPanel(new GridLayout(1,2,6,0));
            p.add(limits[i]); p.add(limits[i+1]);
            field(i==0?"X 范围":"Y 范围",p);
        }
        Runnable update=()->{
            try {
                double[] input=new double[4];
                for(int i=0;i<4;i++) input[i]=FunctionPlotDialog.parseBound(limits[i].getText(),"坐标范围");
                change.accept(config(c,input,c.getGridSteps(),c.isShowAxesBox()));
            } catch(IllegalArgumentException e) { JOptionPane.showMessageDialog(this,"请检查坐标范围  "+e.getMessage()); }
        };
        for(JTextField l:limits) l.addActionListener(e->update.run());
        line(this,button("应用范围",update),31);
        section("外观");
        combo("配色",Function3DConfig.ColorMode.values(),c.getColorMode(),v->change.accept(c.withColorMode(v)));
        slider("网格密度",8,60,c.getGridSteps(),v->change.accept(config(c,values,v,c.isShowAxesBox())));
        check("显示坐标轴",c.isShowAxesBox(),v->change.accept(config(c,values,c.getGridSteps(),v)));
        check("显示刻度",c.isShowTicks(),v->change.accept(c.withShowTicks(v)));
        section("视角");
        slider("旋转角",0,360,(int)Math.round((c.getYawDegrees()+360)%360),v->change.accept(c.withAngles(v,c.getPitchDegrees())));
        slider("俯仰角",-85,85,(int)Math.round(c.getPitchDegrees()),v->change.accept(c.withAngles(c.getYawDegrees(),v)));
        line(this,button("重置视角",()->change.accept(c.withAngles(38,28))),33);
        if(c.getColorMode()==Function3DConfig.ColorMode.THEME_SHADED) style(ToolType.FUNCTION_3D);
    }

    private static Function3DConfig config(Function3DConfig c,double[] v,int steps,boolean axes) {
        return new Function3DConfig(c.getExpression(),v[0],v[1],v[2],v[3],c.isAutoZRange(),
                c.getMinZ(),c.getMaxZ(),steps,c.getYawDegrees(),c.getPitchDegrees(),
                c.getColorMode(),axes,c.isShowTicks(),c.isShowFormula());
    }
}
