package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.shape.*;
import com.formdev.flatlaf.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.*;

import static javax.swing.BorderFactory.createEmptyBorder;

/** Desktop shell. CanvasPanel remains responsible for drawing and hit tests. */
public final class Studio {
    static final Color BLUE = new Color(0x2264EB);
    static final Color CORAL = new Color(0xF26451);
    final MainFrame frame;
    final DrawingController model;
    final CanvasPanel canvas;
    private final JPanel objects=column(), welcome=column();
    private final JScrollPane left, right;
    private final Inspector inspector;
    private final JLabel zoom=new JLabel("100%");
    private final JButton undo,redo;
    private final Documents docs;
    private boolean dark;
    private ToolType tool;
    private MyShape selected;
    private long revision=-1;

    public static void theme(boolean dark) {
        if(dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource("Microsoft YaHei UI",Font.PLAIN,14));
        UIManager.put("Panel.background", new javax.swing.plaf.ColorUIResource(dark?0x202A39:0xFFFFFF));
        UIManager.put("MenuBar.background",UIManager.getColor("Panel.background"));
        UIManager.put("ToolBar.background",UIManager.getColor("Panel.background"));
        UIManager.put("Viewport.background",UIManager.getColor("Panel.background"));
        UIManager.put("ToolBar.hoverButtonGroupBackground",UIManager.getColor("Panel.background"));
        UIManager.put("Button.toolbar.selectedBackground",new javax.swing.plaf.ColorUIResource(dark?0x294878:0xDFECFF));
        UIManager.put("Button.arc",12);
        UIManager.put("Component.arc",10);
        UIManager.put("TextComponent.arc",10);
        UIManager.put("Component.focusWidth",1);
        UIManager.put("ScrollBar.width",9);
        UIManager.put("Button.default.background",BLUE);
        UIManager.put("Button.default.foreground",Color.WHITE);
        UIManager.put("ToggleButton.selectedBackground",dark?new Color(0x294878):new Color(0xDFECFF));
        UIManager.put("ToggleButton.selectedForeground",dark?Color.WHITE:BLUE);
    }

    static JPanel column() {
        JPanel p=new JPanel();
        p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        return p;
    }
    static JPanel row() { return new JPanel(new BorderLayout(7,0)); }
    static JButton button(String label,Runnable action) {
        JButton b=new JButton(label);
        b.setFocusable(false);
        b.addActionListener(e->action.run());
        return b;
    }
    static JButton flat(String label, Icon icon, Runnable action) {
        JButton b=button(label,action);
        b.setIcon(icon);
        b.putClientProperty("JButton.buttonType","toolBarButton");
        b.setMargin(new Insets(5,8,5,8));
        b.setIconTextGap(7);
        return b;
    }
    static void primary(JButton b) {
        b.setBackground(BLUE); b.setForeground(Color.WHITE);
        b.setMargin(new Insets(6,14,6,14));
    }
    static void line(JPanel p,JComponent c,int height) {
        c.setAlignmentX(0f);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
        c.setPreferredSize(new Dimension(100,height));
        p.add(c);
    }
    static JLabel heading(String label) {
        JLabel l=new JLabel(label);
        l.setFont(l.getFont().deriveFont(Font.BOLD,16f));
        return l;
    }
    static JScrollPane scroll(JComponent c,int width) {
        JScrollPane s=new JScrollPane(c,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setPreferredSize(new Dimension(width,100));
        s.setBorder(null);
        s.getVerticalScrollBar().setUnitIncrement(18);
        return s;
    }

    Studio(MainFrame frame,ToolBarPanel tools,StatusBarPanel status,Documents docs) {
        this.frame=frame; this.docs=docs;
        model=frame.getController(); canvas=frame.getCanvasPanel();
        inspector=new Inspector(this);
        objects.setBorder(createEmptyBorder(8,12,12,12));
        left=scroll(objects,214); right=scroll(inspector,248);
        right.setVisible(frame.getWidth()>=1080);
        left.setVisible(frame.getWidth()>=970);
        Container root=frame.getContentPane();
        JPanel bar=new JPanel(new FlowLayout(FlowLayout.LEFT,5,6));
        undo=flat("",IconFactory.undo(),frame::undo); undo.setToolTipText("撤销  Ctrl+Z");
        redo=flat("",IconFactory.redo(),frame::redo); redo.setToolTipText("重做  Ctrl+Y");
        bar.add(undo); bar.add(redo);
        bar.add(flat("坐标系",null,()->frame.graphMode(true)));
        bar.add(flat("二维函数",IconFactory.tool(ToolType.FUNCTION_2D),()->plot(0)));
        bar.add(flat("三维曲面",IconFactory.tool(ToolType.FUNCTION_3D),()->plot(1)));
        bar.add(flat("示例库",null,this::examples));
        JPanel commands=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,6));
        commands.add(flat("对象",null,()->toggle(left)));
        commands.add(flat("属性",null,()->toggle(right)));
        commands.add(flat("主题",null,this::switchTheme));
        commands.add(flat("保存",IconFactory.save(),()->docs.save(false)));
        JButton export=button("导出 PNG",frame::savePng);
        primary(export); commands.add(export);
        JPanel top=row(); top.add(bar); top.add(commands,BorderLayout.EAST);
        top.setBorder(BorderFactory.createMatteBorder(1,0,1,0,UIManager.getColor("Component.borderColor")));
        root.add(top,BorderLayout.NORTH);

        tools.setOrientation(JToolBar.VERTICAL);
        tools.setLayout(new GridLayout(0,1,0,3));
        tools.setBorder(createEmptyBorder(6,6,6,6));
        tools.setPreferredSize(new Dimension(50,Math.min(582,Math.max(505,frame.getHeight()-155))));
        for(ToolType t:ToolType.values()) {
            JToggleButton b=tools.getToolButton(t);
            b.putClientProperty("JButton.buttonType","toolBarButton");
            b.setMargin(new Insets(4,4,4,4));
            b.addActionListener(e->{ welcome.setVisible(false); canvas.requestFocusInWindow(); });
        }
        JPanel rail=new JPanel(new BorderLayout());
        rail.add(tools,BorderLayout.NORTH);
        JPanel west=row();
        west.add(scroll(rail,58),BorderLayout.WEST); west.add(left);
        root.add(west,BorderLayout.WEST); root.add(right,BorderLayout.EAST);
        JPanel paper=new JPanel(new BorderLayout());
        paper.setBorder(createEmptyBorder(10,10,10,10));
        paper.setBackground(new Color(0xEAF0F8));
        paper.add(canvas); root.add(paper);
        JPanel bottom=row(); bottom.add(status);
        JPanel navigation=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,1));
        navigation.add(flat("−",null,()->zoom(1/1.2))); navigation.add(zoom);
        navigation.add(flat("+",null,()->zoom(1.2)));
        navigation.add(flat("适应",null,canvas::fit));
        navigation.add(flat("复位",null,()->canvas.view(1,0,0)));
        bottom.add(navigation,BorderLayout.EAST); root.add(bottom,BorderLayout.SOUTH);
        canvas.addPropertyChangeListener("zoomPercent",e->zoom.setText(e.getNewValue()+"%"));
        canvas.setLayout(new GridBagLayout());
        welcome.setBackground(Color.WHITE);
        welcome.setOpaque(true);
        welcome.setBorder(createEmptyBorder(24,16,24,16));
        JLabel brand=new JLabel("MiniDraw  4.5",SwingConstants.CENTER);
        brand.setFont(brand.getFont().deriveFont(Font.BOLD,32f)); brand.setForeground(BLUE);
        line(welcome,brand,58);
        JLabel subtitle=new JLabel("绘制曲线、探索曲面，或从空白画布开始",SwingConstants.CENTER);
        subtitle.setForeground(new Color(0x51647D));
        line(welcome,subtitle,36); welcome.add(Box.createVerticalStrut(18));
        JButton demo=button("打开示例   ·   波动研究",this::demo);
        primary(demo); line(welcome,demo,40);
        welcome.add(Box.createVerticalStrut(10));
        JPanel choices=new JPanel(new GridLayout(1,2,10,0)); choices.setOpaque(false);
        choices.add(button("自由绘图",()->{welcome.setVisible(false);model.setTool(ToolType.FREEHAND);canvas.requestFocusInWindow();}));
        choices.add(button("打开工程",docs::open)); line(welcome,choices,36);
        welcome.setPreferredSize(new Dimension(340,250));
        canvas.add(welcome);
        canvas.addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { welcome.setVisible(false); }
        });
        canvas.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("control 0"),"fit");
        canvas.getActionMap().put("fit",new AbstractAction() {
            public void actionPerformed(ActionEvent e) {canvas.fit();}
        });
        model.addChangeListener(this::refresh);
        refresh();
    }

    private void zoom(double factor) { canvas.zoomAt(factor,canvas.getWidth()/2,canvas.getHeight()/2); }
    private void toggle(JScrollPane panel) {
        panel.setVisible(!panel.isVisible());
        frame.validate();
        if(model.getShapeCount()>0) canvas.fit();
    }
    void switchTheme() {
        dark=!dark; theme(dark); FlatLaf.updateUI();
        for(Component c:frame.getJMenuBar().getComponents()) if(c instanceof JLabel)
            c.setForeground(dark?new Color(0x83B7FF):BLUE);
        canvas.setBackground(Color.WHITE);
        canvas.getParent().setBackground(dark?new Color(0x111827):new Color(0xEAF0F8));
        revision=-1; refresh();
    }
    private void plot(int tab) { frame.openFunctionPlotDialog(tab,null); }
    void refresh() {
        MyShape s=canvas.getSelectedShape();
        if(model.getShapeCount()==0 && revision>=0 && revision!=model.getRevision() && !model.canUndo() && !model.canRedo()) welcome.setVisible(true);
        if(model.getShapeCount()>0 || (tool!=null && tool!=model.getTool())) welcome.setVisible(false);
        undo.setEnabled(model.canUndo()); redo.setEnabled(model.canRedo());
        boolean rebuild=selected!=s || revision!=model.getRevision() || tool!=model.getTool();
        selected=s; revision=model.getRevision(); tool=model.getTool();
        if(rebuild) buildList();
        inspector.refresh(tool==ToolType.SELECT?s:null);
    }

    private void buildList() {
        objects.removeAll();
        JPanel title=row(); title.add(heading("函数与对象"));
        title.add(flat("+",null,()->plot(0)),BorderLayout.EAST);
        line(objects,title,40);
        for(int group=0;group<3;group++) {
            boolean first=true;
            for(MyShape s:model.getShapes()) {
                int type=s instanceof Function2DShape?0:s instanceof Function3DShape?1:2;
                if(group!=type) continue;
                if(first) {
                    line(objects,new JLabel(new String[]{"二维曲线","三维曲面","绘图对象"}[group]),36);
                    first=false;
                }
                String name=s.getToolType().getDisplayName();
                if(type==0) name=((Function2DShape)s).getConfig().getFormulaLabel();
                if(type==1) name=((Function3DShape)s).getConfig().getFormulaLabel().replace("sinc(sqrt(x^2+y^2))","sinc(r)");
                if(s instanceof TextShape) name=((TextShape)s).getText();
                boolean visible=s.isVisible();
                if(type==0 && visible && !((Function2DShape)s).getCurves().isEmpty()) {
                    Function2DShape groupPlot=(Function2DShape)s;
                    boolean hidden=groupPlot.isPrimaryHidden();
                    objectRow(s,name,s.getColor(),!hidden,()->model.change("主曲线可见性",
                            ()->groupPlot.setPrimaryHidden(!hidden),()->groupPlot.setPrimaryHidden(hidden)),()->canvas.select(s));
                } else objectRow(s,name,s.getColor(),visible,()->model.change("切换可见性",
                        ()->s.setVisible(!visible),()->s.setVisible(visible)),()->canvas.select(s));
                if(type==0) {
                    Function2DShape f=(Function2DShape)s;
                    if(f.getConfig().getMode()!=Function2DConfig.Mode.CARTESIAN) continue;
                    for(Function2DShape.Curve c:f.getCurves()) {
                        objectRow(s,"y = "+c.formula,c.color,c.visible,()->curve(f,c,
                                new Function2DShape.Curve(c.formula,c.color,!c.visible)),()->editCurve(f,c));
                    }
                }
            }
        }
        objects.add(Box.createVerticalStrut(14));
        line(objects,button("＋  添加函数",()->plot(0)),35);
        if(selected instanceof Function2DShape && ((Function2DShape)selected).getConfig().getMode()==Function2DConfig.Mode.CARTESIAN) {
            Function2DShape f=(Function2DShape)selected;
            objects.add(Box.createVerticalStrut(8));
            line(objects,button("＋  同轴曲线",()->editCurve(f,null)),35);
        }
        objects.revalidate(); objects.repaint();
    }

    private void objectRow(MyShape s,String name,Color color,boolean visible,Runnable toggle,Runnable click) {
        JPanel p=row();
        JButton label=flat(name,IconFactory.colorSwatch(color,13),click);
        label.putClientProperty("html.disable",true);
        label.setHorizontalAlignment(SwingConstants.LEFT);
        label.setToolTipText(name.startsWith("<")?null:name);
        if(selected==s) {
            p.setBackground(UIManager.getColor("ToggleButton.selectedBackground"));
            label.setForeground(dark?Color.WHITE:BLUE);
        }
        p.add(label);
        JButton eye=flat("",new Eye(visible),toggle);
        eye.setToolTipText(visible?"隐藏":"显示");
        p.add(eye,BorderLayout.EAST);
        line(objects,p,39);
    }

    private static final class Eye implements Icon {
        final boolean show;
        Eye(boolean show) { this.show=show; }
        public int getIconWidth(){return 17;}
        public int getIconHeight(){return 17;}
        public void paintIcon(Component c,Graphics g,int x,int y) {
            Graphics2D a=(Graphics2D)g.create();
            a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            a.setColor(c.getForeground()); a.setStroke(new BasicStroke(1.5f));
            a.drawOval(x+1,y+4,15,9); a.fillOval(x+6,y+6,5,5);
            if(!show) a.drawLine(x+1,y+1,x+16,y+16);
            a.dispose();
        }
    }

    private void curve(Function2DShape f,Function2DShape.Curve old,Function2DShape.Curve next) {
        List<Function2DShape.Curve> before=f.getCurves(),after=new ArrayList<>(before);
        if(old==null) after.add(next);
        else if(next==null) after.remove(old);
        else after.set(after.indexOf(old),next);
        model.change("同轴曲线",()->f.setCurves(after),()->f.setCurves(before));
    }

    void editCurve(Function2DShape f,Function2DShape.Curve old) {
        JTextField field=new JTextField(old==null?"cos(x)":old.formula,20);
        JButton color=button("颜色",()->{});
        Color initial=old==null?new Color[]{CORAL,new Color(0x099674),new Color(0x874ED2)}[f.getCurves().size()%3]:old.color;
        color.setBackground(initial); color.setForeground(Color.WHITE);
        color.addActionListener(e->{Color c=JColorChooser.showDialog(frame,"曲线颜色",color.getBackground());
            if(c!=null) color.setBackground(c);});
        Object[] options=old==null?new String[]{"添加","取消"}:new String[]{"应用","取消","删除","复制"};
        while(true) {
            int n=JOptionPane.showOptionDialog(frame,new Object[]{"与主曲线共用坐标范围    y =",field,color},
                    "同轴曲线",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,options,options[0]);
            if(n==2) { curve(f,old,null); return; }
            if(n!=0 && n!=3) return;
            try {
                curve(f,n==3?null:old,new Function2DShape.Curve(field.getText().trim(),color.getBackground(),true));
                return;
            } catch(IllegalArgumentException ex) { JOptionPane.showMessageDialog(frame,ex.getMessage()); }
        }
    }

    private void examples() {
        JDialog d=new JDialog(frame,"示例库 · 插入当前工程",true);
        JPanel grid=new JPanel(new GridLayout(0,3,12,12));
        grid.setBorder(createEmptyBorder(16,16,16,16));
        JButton demo=button("波动研究 · 二维与三维",()->{d.dispose();demo();});
        primary(demo); grid.add(demo);
        ShapeStyle st=ShapeStyle.of(BLUE,2);
        for(Function2DConfig.Preset p:Function2DConfig.presets())
            sample(d,grid,p.getName(),new Function2DShape(2,2,st,p.getConfig().withShowFormula(false)),
                    ()->insert(new Function2DShape(20,20,st,p.getConfig())));
        for(Function3DConfig.Preset p:Function3DConfig.presets())
            sample(d,grid,p.getName(),new Function3DShape(2,2,st,p.getConfig()),
                    ()->insert(new Function3DShape(20,20,st,p.getConfig())));
        d.add(new JScrollPane(grid)); d.setSize(780,Math.min(frame.getHeight(),610));
        d.setLocationRelativeTo(frame); d.setVisible(true);
    }

    private void sample(JDialog d,JPanel grid,String title,MyShape s,Runnable action) {
        title=title.split("：",2)[0];
        s.extendTo(187,102);
        JButton b=button(title,()->{d.dispose();action.run();});
        b.setIcon(new ImageIcon(minidraw.io.ImageExporter.renderImage(Collections.singletonList(s),190,106)));
        b.setVerticalTextPosition(SwingConstants.BOTTOM); b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setPreferredSize(new Dimension(220,150)); b.setToolTipText(title); grid.add(b);
    }

    private void insert(MyShape s) {
        if(model.getShapeCount()>0) {
            Rectangle r=canvas.contentBounds();
            s.translate(0,r.y+r.height);
        }
        Rectangle r=s.getBounds();
        s.extendTo(r.x+Math.max(420,canvas.getWidth()-40),r.y+Math.max(320,canvas.getHeight()-40));
        model.commitShape(s); canvas.select(s); canvas.fit();
    }

    public void demo() {
        int w=Math.max(520,canvas.getWidth()-32), h=Math.max(480,canvas.getHeight()-32);
        int y=model.getShapeCount()==0?16:canvas.contentBounds().y+canvas.contentBounds().height+14;
        ShapeStyle style=ShapeStyle.of(BLUE,2);
        Function2DShape a=new Function2DShape(16,y,style,Function2DConfig.cartesian("sin(x)",-2*Math.PI,2*Math.PI));
        a.setCurves(Collections.singletonList(new Function2DShape.Curve("cos(x)",CORAL,true)));
        a.extendTo(w+16,y+h*2/5-10);
        Function3DShape b=new Function3DShape(16,y+h*2/5+10,ShapeStyle.of(new Color(0x008D92),1),
                new Function3DConfig("sinc(sqrt(x^2+y^2))",-8,8,-8,8,48,38,28,
                        Function3DConfig.ColorMode.SPECTRUM,true,true));
        b.extendTo(w+16,y+h);
        model.commitShape(a); model.commitShape(b); canvas.select(b); canvas.fit();
    }
}
