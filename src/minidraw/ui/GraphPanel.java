package minidraw.ui;

import com.google.gson.Gson;
import minidraw.math.MathExpression;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.function.*;
import java.util.regex.*;
import static minidraw.ui.GraphBook.*;
import static minidraw.ui.Studio.button;
import static minidraw.ui.Studio.flat;

/** Live graph editor. The canvas and this worksheet share a single project. */
final class GraphPanel extends JPanel {
    GraphBook book=GraphBook.demo();
    private static final Gson JSON=new Gson();
    private static final Color INK=new Color(0x333333),PALE=new Color(0xF5F5F5),BORDER=new Color(0xD5D5D5);
    final GraphPlane plane=new GraphPlane(this);
    private final MainFrame frame;
    private final Documents docs;
    private final JPanel sidebar=new JPanel(new BorderLayout()),rows=Studio.column(),keypad=new JPanel(new GridLayout(0,5,4,4));
    private final JScrollPane list=Studio.scroll(rows,360);
    private final JButton undo,redo;
    private final List<Row> editors=new ArrayList<>();
    private final Deque<String> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    private final javax.swing.Timer timer=new javax.swing.Timer(42,e->animate());
    private int playing=-1,direction=1,lastEdit=-1;
    private long lastType;
    private boolean sync;
    private final JLabel mode=new JLabel();
    private final JButton dimensions=button("3D 曲面",this::dimension);
    private final JPanel solidTools=new JPanel(new BorderLayout(4,4)),head=new JPanel(new BorderLayout());
    private final JComboBox<Combine> operation=new JComboBox<>(Combine.values());
    private final JComboBox<String> section=new JComboBox<>(new String[]{"不剖切","沿 X 剖切","沿 Y 剖切","沿 Z 剖切"});
    private final JSlider cut=new JSlider(0,200,100);
    private boolean draggingCut;
    private final JPanel spatialBar=new JPanel(new BorderLayout(4,0));
    private final JCheckBox intersections=new JCheckBox("显示交线");
    private final JPanel mathBar=new JPanel(new GridLayout(1,0,2,0));
    private void dimension(){
        stop();remember();book.space=!book.space;
        if(book.space&&book.rows.stream().noneMatch(e->e.spatial()||e.region!=null)&&book.rows.size()<300){
            if(book.rows.size()==1&&book.rows.get(0).text.isEmpty()&&book.rows.get(0).table==null)book.rows.clear();
            book.active=book.rows.size();
            Entry wave=new Entry("z=sinc(sqrt(x^2+y^2))",book.active);
            wave.surfaceStyle=SurfaceStyle.SPECTRUM;wave.opacity=100;book.rows.add(wave);
        }
        book.compile();rebuild();docs.graphChanged();plane.requestFocusInWindow();
    }
    void viewChanged(){docs.graphChanged();}

    GraphPanel(MainFrame frame,Documents docs){
        super(new BorderLayout());
        this.frame=frame;this.docs=docs;
        JPanel bar=new JPanel(new BorderLayout());
        bar.setBackground(new Color(0x303133));
        JPanel left=flow(),right=flow();
        left.add(top("☰",()->{sidebar.setVisible(!sidebar.isVisible());revalidate();plane.refresh();}));
        JLabel brand=new JLabel(" MiniDraw  ");
        brand.setForeground(Color.WHITE);brand.setFont(new Font("SansSerif",Font.BOLD,21));left.add(brand);
        left.add(top("文件",()->fileMenu(left)));
        JButton save=button("保存",()->docs.save(false));
        save.setBackground(new Color(0x268643));save.setForeground(Color.WHITE);
        save.setMargin(new Insets(4,15,4,15));left.add(save);
        dimensions.setBackground(new Color(0x465970));dimensions.setForeground(Color.WHITE);
        dimensions.setMargin(new Insets(4,13,4,13));left.add(dimensions);
        JLabel title=new JLabel("图形计算器",SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD,16f));title.setForeground(Color.WHITE);
        right.add(top("示例",()->examples(right)));right.add(top("使用帮助",this::help));
        right.add(top("导出",this::export));right.add(top("画板与 3D  ›",()->frame.graphMode(false)));
        bar.add(left,BorderLayout.WEST);bar.add(title);bar.add(right,BorderLayout.EAST);
        add(bar,BorderLayout.NORTH);
        sidebar.setPreferredSize(new Dimension(Math.min(408,Math.max(320,frame.getWidth()/100*28)),100));
        sidebar.setBorder(BorderFactory.createMatteBorder(0,0,0,1,new Color(0xb8b8b8)));
        JPanel actions=new JPanel(new BorderLayout());actions.setBackground(PALE);
        actions.setBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDER));
        JPanel plus=flow(),history=flow(),tools=flow();
        JButton add=flat("＋",null,()->addMenu(plus));add.setFont(add.getFont().deriveFont(22f));
        add.setToolTipText("添加表达式、三维曲面、滑块或数据表");plus.add(add);
        plus.add(flat("清空",null,()->replace(GraphBook.of())));
        undo=flat("",IconFactory.undo(),()->travel(past,future));
        redo=flat("",IconFactory.redo(),()->travel(future,past));
        undo.setToolTipText("撤销 Ctrl+Z");redo.setToolTipText("重做 Ctrl+Y");
        history.add(undo);history.add(redo);
        tools.add(flat("整理",null,this::organize));
        tools.add(flat("«",null,()->{sidebar.setVisible(false);revalidate();}));
        actions.add(plus,BorderLayout.WEST);actions.add(history);actions.add(tools,BorderLayout.EAST);
        head.add(actions,BorderLayout.NORTH);
        spatialBar.setBackground(new Color(0xf6f9fc));
        spatialBar.setBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDER));
        JButton addZ=flat("＋ 曲面",null,this::addSurface);
        addZ.setForeground(new Color(0x215e9e));
        JButton addRule=flat("＋ 不等式",null,this::addRegion);
        addRule.setForeground(addZ.getForeground());
        addRule.setMargin(new Insets(4,4,4,5));addZ.setMargin(new Insets(4,6,4,4));
        JPanel newRows=new JPanel(new GridLayout(1,2));newRows.setOpaque(false);
        newRows.add(addZ);newRows.add(addRule);spatialBar.add(newRows,BorderLayout.WEST);
        intersections.setOpaque(false);intersections.setFocusable(false);
        intersections.addActionListener(a->{
            remember();book.intersections=intersections.isSelected();update();docs.graphChanged();
        });
        spatialBar.add(intersections);
        spatialBar.add(flat("全部显示",null,()->showSpatial(-1)),BorderLayout.EAST);
        head.add(spatialBar);sidebar.add(head,BorderLayout.NORTH);
        solidTools.setBackground(new Color(0xf6f9fc));
        solidTools.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDER),
                BorderFactory.createEmptyBorder(6,9,6,9)));
        JPanel solidLine=new JPanel(new BorderLayout(6,0));solidLine.setOpaque(false);
        JLabel regionLabel=new JLabel("立体区域");regionLabel.setForeground(new Color(0x2d4a68));
        solidLine.add(regionLabel,BorderLayout.WEST);solidLine.add(operation);solidLine.add(section,BorderLayout.EAST);
        solidTools.add(solidLine,BorderLayout.NORTH);
        operation.setToolTipText("交集保留满足所有可见不等式的部分。差集从第一行可见区域扣除后续区域。");
        operation.addActionListener(a->{
            if(sync||operation.getSelectedItem()==book.combine)return;
            stop();remember();book.combine=(Combine)operation.getSelectedItem();update();docs.graphChanged();
        });
        section.addActionListener(a->{
            if(sync||section.getSelectedIndex()==book.cutAxis)return;
            stop();remember();book.cutAxis=section.getSelectedIndex();update();docs.graphChanged();
        });
        cut.setOpaque(false);cut.setFocusable(false);
        cut.setToolTipText("保留剖切面下方的区域，金色表示截面");
        cut.getAccessibleContext().setAccessibleName("剖切位置");
        cut.addChangeListener(a->{
            if(sync)return;
            double position=cut.getValue()/200.;
            if(book.cutPosition!=position){
                if(!draggingCut){stop();remember();}
                book.cutPosition=position;plane.preview();docs.graphChanged();
                draggingCut=cut.getValueIsAdjusting();
            }
            if(!cut.getValueIsAdjusting())draggingCut=false;
        });
        solidTools.add(cut);
        rows.setBackground(Color.WHITE);list.getViewport().setBackground(Color.WHITE);
        sidebar.add(list);
        MouseAdapter append=new MouseAdapter(){public void mousePressed(MouseEvent e){next(book.rows.size()-1);}};
        list.getViewport().addMouseListener(append);rows.addMouseListener(append);
        JPanel footer=new JPanel(new BorderLayout());
        JPanel strip=new JPanel(new BorderLayout());
        strip.setBackground(PALE);strip.setBorder(BorderFactory.createMatteBorder(1,0,0,0,BORDER));
        strip.add(flat("键盘",null,()->{keypad.setVisible(!keypad.isVisible());revalidate();}),BorderLayout.WEST);
        for(String symbol:new String[]{"分式","√","xⁿ","x₁","→","原文"}){
            JButton b=button(symbol,()->key(symbol));
            b.setMargin(new Insets(5,0,5,0));
            if(!symbol.equals("分式")&&!symbol.equals("原文"))b.setFont(new Font("Cambria Math",Font.PLAIN,19));
            mathBar.add(b);
        }
        strip.add(mathBar);
        footer.add(strip,BorderLayout.NORTH);footer.add(keypad);
        keypad.setVisible(false);keypad.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));
        for(String k:new String[]{"x","y","π","θ","⌫","7","8","9","÷","√","4","5","6","×","^","1","2","3","−","=","0",".","(",")","+","sin","cos","tan","≤","≥","ln","abs","{","}","↵","∛","root",",","_","←","z","<",">","∧",";"})
            keypad.add(button(k,()->key(k)));
        sidebar.add(footer,BorderLayout.SOUTH);
        add(sidebar,BorderLayout.WEST);add(plane);
        bind("control S",()->docs.save(false));bind("control shift S",()->docs.save(true));
        bind("control N",docs::blank);bind("control O",docs::open);bind("control E",this::export);
        bind("control Z",()->travel(past,future));bind("control Y",()->travel(future,past));
        bind("control 0",plane::home);bind("alt EQUALS",()->plane.zoom(1.35));bind("alt MINUS",()->plane.zoom(.74));
        bind("ESCAPE",()->{select(-1);plane.requestFocusInWindow();});
        rebuild();
    }
    private JPanel flow(){
        JPanel p=new JPanel(new FlowLayout(FlowLayout.CENTER,4,5));p.setOpaque(false);return p;
    }
    private JButton top(String text,Runnable r){
        JButton b=button(text,r);b.setForeground(Color.WHITE);b.setBackground(new Color(0x303133));
        b.setBorder(BorderFactory.createEmptyBorder(7,9,7,9));
        if(text.equals("☰"))b.setFont(new Font("Segoe UI Symbol",Font.PLAIN,18));
        return b;
    }
    private void bind(String key,Runnable action) {
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key),key);
        getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){action.run();}});
    }
    private void fileMenu(Component anchor){
        JPopupMenu popup=new JPopupMenu();
        JMenu files=new JMenu(); docs.graphMenu(files);
        while(files.getItemCount()>0)popup.add(files.getMenuComponent(0));
        popup.show(anchor,8,anchor.getHeight());
    }
    JPopupMenu surfaceOptions(int row){return editors.get(row).options();}
    private void addRegion(){
        if(book.rows.size()>=300)return;
        stop();remember();book.space=true;
        if(book.rows.size()==1&&book.rows.get(0).text.isEmpty()&&book.rows.get(0).table==null)book.rows.clear();
        int i=book.rows.size();
        String example=book.rows.stream().anyMatch(e->e.region!=null)?"z≥0":"x^2+y^2+z^2≤16";
        book.rows.add(new Entry(example,i));
        book.compile();rebuild();docs.graphChanged();focus(i);
        FormulaField f=editors.get(i).field;
        SwingUtilities.invokeLater(f::selectAll);
    }
    private void addSurface(){
        if(book.rows.size()>=300)return;
        stop();remember();book.space=true;
        if(book.rows.size()==1&&book.rows.get(0).kind==Kind.EMPTY&&book.rows.get(0).text.isEmpty())book.rows.clear();
        int i=book.rows.size();book.rows.add(new Entry("z=",i));book.compile();
        rebuild();docs.graphChanged();focus(i);
        FormulaField f=editors.get(i).field;
        SwingUtilities.invokeLater(()->f.setCaretPosition(f.getText().length()));
    }
    private void showSpatial(int only){
        stop();remember();book.space=true;
        for(int j=0;j<book.rows.size();j++){
            Entry row=book.rows.get(j);
            if(row.spatial()||row.region!=null)row.hidden=only>=0&&only!=j;
        }
        update();docs.graphChanged();
    }
    private void addMenu(Component anchor) {
        JPopupMenu menu=new JPopupMenu();
        menu.add("表达式").addActionListener(e->append(""));
        menu.add("三维不等式").addActionListener(e->addRegion());
        menu.add("三维曲面").addActionListener(e->addSurface());
        menu.add("从画板导入三维函数").addActionListener(e->importSurfaces());
        menu.add("参数滑块").addActionListener(e->{
            for(char c:"abcdkmnuv".toCharArray())if(book.rows.stream().noneMatch(r->(""+c).equals(r.parameter))){append(c+"=1");return;}
        });
        menu.add("从画板导入二维函数").addActionListener(e->importPlots());
        menu.add("数据表").addActionListener(e->table(-1));
        menu.add("文字备注").addActionListener(e->append("# "));
        menu.show(anchor,4,anchor.getHeight());
    }
    private void importSurfaces(){
        List<Entry> items=new ArrayList<>();
        for(minidraw.shape.MyShape shape:frame.getController().getShapes()){
            if(!(shape instanceof minidraw.shape.Function3DShape))continue;
            minidraw.shape.Function3DConfig cfg=((minidraw.shape.Function3DShape)shape).getConfig();
            if(cfg.getColorMode()==minidraw.shape.Function3DConfig.ColorMode.SPACE_ONLY)continue;
            Entry item=new Entry("z="+cfg.getExpression(),items.size());
            item.rgb=shape.getColor().getRGB()&0xffffff;item.hidden=!shape.isVisible();
            switch(cfg.getColorMode()){
                case TRANSLUCENT:item.opacity=48;break;
                case SPECTRUM:item.surfaceStyle=SurfaceStyle.SPECTRUM;break;
                case WIREFRAME:item.surfaceStyle=SurfaceStyle.WIRE;break;
                default:break;
            }
            items.add(item);
        }
        if(items.isEmpty()){JOptionPane.showMessageDialog(this,"画板中还没有三维函数。");return;}
        if(items.size()+book.rows.size()>300){JOptionPane.showMessageDialog(this,"表达式超过 300 行");return;}
        stop();remember();book.space=true;int first=book.rows.size();book.rows.addAll(items);
        book.compile();rebuild();docs.graphChanged();focus(first);
    }
    private void importPlots(){
        List<Entry> imported=new ArrayList<>();
        for(minidraw.shape.MyShape s:frame.getController().getShapes()) {
            if(!(s instanceof minidraw.shape.Function2DShape)) continue;
            minidraw.shape.Function2DShape plot=(minidraw.shape.Function2DShape)s;
            minidraw.shape.Function2DConfig cfg=plot.getConfig();
            String f=cfg.getPrimaryExpression();
            switch(cfg.getMode()){
                case CARTESIAN:f="y="+f;break;
                case POLAR:f="r="+f;break;
                default:f="("+f+","+cfg.getSecondaryExpression()+")";
            }
            Entry e=new Entry(f,0);e.rgb=s.getColor().getRGB()&0xffffff;
            e.width=Math.min(9,s.getStrokeWidth());e.hidden=!s.isVisible()||plot.isPrimaryHidden();
            if(cfg.getMode()!=minidraw.shape.Function2DConfig.Mode.CARTESIAN){
                e.start=cfg.getMinVar();e.end=cfg.getMaxVar();
            }
            imported.add(e);
            for(minidraw.shape.Function2DShape.Curve c:plot.getCurves()){
                e=new Entry("y="+c.formula,0);e.rgb=c.color.getRGB()&0xffffff;e.hidden=!c.visible||!s.isVisible();
                imported.add(e);
            }
        }
        if(imported.isEmpty()){JOptionPane.showMessageDialog(this,"当前画板中还没有二维函数。");return;}
        if(imported.size()+book.rows.size()>300){JOptionPane.showMessageDialog(this,"表达式超过 300 行");return;}
        stop();remember();int first=book.rows.size();book.rows.addAll(imported);
        book.compile();rebuild();docs.graphChanged();focus(first);
    }

    private void examples(Component c){
        JPopupMenu menu=new JPopupMenu();
        JMenu solids=new JMenu("三维不等式");
        String[] names={"球体、圆柱与平面","双球交集","三圆柱交集","球体开孔与剖切","抛物面与斜平面"};
        for(int j=0;j<names.length;j++){
            final int example=j;solids.add(names[j]).addActionListener(e->replace(solidExample(example)));
        }
        menu.add(solids);
        menu.add("分式 · 根号与下标").addActionListener(e->replace(of("f(x)=(a_1*x)/(sqrt(1+x^2))","g(x)=(x^2-1)/(x^2+1)","a_1=3")));
        menu.add("三维 · 多曲面与截面").addActionListener(e->replace(GraphBook.layers()));
        menu.add("三维 · 球面与平面").addActionListener(e->{
            replace(GraphBook.sphere());
        });
        menu.add("三维 · 螺旋线与空间点").addActionListener(e->{
            GraphBook b=of("(3cos(t),3sin(t),t/3)","(3,0,0)","z=2{x^2+y^2<=16}");
            b.space=true;b.left=b.bottom=-5;b.right=b.top=5;
            Entry helix=b.rows.get(0);helix.start=0.;helix.end=6*Math.PI;helix.width=4;helix.opacity=100;
            b.rows.get(2).opacity=44;replace(b);
        });
        menu.add("三维 · 水波纹").addActionListener(e->spaceExample("z=sinc(sqrt(x^2+y^2))"));
        menu.add("三维 · 马鞍面").addActionListener(e->spaceExample("z=(x^2-y^2)/(4)"));
        menu.add("三维 · 波浪与滑块").addActionListener(e->spaceExample("z=sin(a_1*x)*cos(y)","a_1=1"));
        menu.add("函数与参数").addActionListener(e->replace(GraphBook.demo()));
        menu.add("正弦与余弦 · π 刻度").addActionListener(e->{
            GraphBook b=of("y=sin(x)","y=cos(x)");b.piX=true;b.stepX=Math.PI/2;b.sx=b.sy=92;replace(b);});
        menu.add("圆与直线").addActionListener(e->replace(of("x^2+y^2=16","y=x/2+1","(2,2)")));
        menu.add("不等式区域").addActionListener(e->replace(of("x^2+y^2<=16","y>x/2-1")));
        menu.add("函数与导数").addActionListener(e->replace(of("f(x)=x^3/6-2x","f'(x)","f(3)")));
        menu.add("分段函数").addActionListener(e->replace(of("y={x<0:-x,sin(x)}")));
        menu.add("定积分").addActionListener(e->replace(of("f(x)=sin(x)","integral(f(x),0,pi)")));
        menu.add("极坐标玫瑰线").addActionListener(e->{GraphBook b=of("r=5cos(3θ)");b.polar=true;replace(b);});
        menu.add("参数曲线").addActionListener(e->replace(of("(5cos(3t),4sin(2t))")));
        menu.add("定义域与渐近线").addActionListener(e->replace(of("y=tan(x){-6<x<6}","y=1/x")));
        menu.show(c,0,c.getHeight());
    }

    private String parameter(double value){
        if(book.degrees)return number(value)+"°";
        return GraphRenderer.tick(value,1,true).replace("-", "−");
    }
    private void spaceExample(String... expressions){
        GraphBook b=of(expressions);b.space=true;
        b.rows.get(0).surfaceStyle=SurfaceStyle.SPECTRUM;b.rows.get(0).opacity=100;replace(b);
    }
    private void help(){
        JOptionPane.showMessageDialog(this,new String[]{
            "按 / 建分式，输入 sqrt 或点 √ 建根式，^ 和 _ 分别插入上下标。用左右键或 Tab 退出，↑↓ 在分子分母间移动。",
            "选中内容再按 / 或 √ 可直接包裹选区。Ctrl+M 切换原文。支持粘贴简单 LaTeX 分式、根式与上下标。",
            "下标参数如 a_1=2。可用 root(3,8)、sum(x^2,1,10)、prod(x,1,5)、mean(1,2,3)、median 和 stdev。",
            "每行输入一个 z= 曲面，例如 z=x+y{x^2+y^2<=9} 和 z=1。点击样式选择配色，拖动不透明度滑块。",
            "将多行公式粘贴到空白行或已全选的公式中会自动分行。Ctrl+Z 可撤销整组粘贴。",
            "三维不等式如 x^2+y^2+z^2≤16、z≥0。可分行求交集，或输入 0≤z≤3、z≤4{x^2+y^2≤9}。",
            "三维中不含 z 的不等式沿 Z 轴延伸。差集从第一行可见区域扣除后续各行。剖切后显示剩余体积。",
            "体积和截面积为当前范围内的数值估算。严格不等式边界不包含在区域内。",
            "三维视图中拖动旋转，Shift + 拖动平移，滚轮以指针为中心缩放。Ctrl + 滚轮调整采样范围。",
            "点右侧 ▶ 自动旋转，点右下角 X、Y、Z 切换视角。双击复位。齿轮可选正交投影和三轴等比例。",
            "三维隐式曲面可输入 x^2+y^2+z^2=16。超出取样范围时请用齿轮设置 Z 轴范围。",
            "三维坐标支持 (1,2,3) 和 (cos(t),sin(t),t)，右键色标可调参数区间。Shift + 单击切换前后层。",
            "空白行输入表达式，按 Enter 添加下一行。点击色标隐藏，右键色标修改颜色、线宽和线型。",
            "可输入 y=2x+1、x=3、x^2+y^2=9、y>=sin(x)、sqrt(x){0<x<4}、(2,3)。",
            "先定义 a=2 或 f(x)=a*sin(x)，再输入 f(3)、f'(x) 或 g(x)=f(x)+1。",
            "极坐标 r=4cos(3θ) 和参数曲线 (3cos(t),2sin(t)) 默认绘制一周。",
            "点击显函数显示特殊点，悬停追踪，单击固定坐标。数值点可拖动，按 Alt 取消吸附。",
            "二维视图中滚轮缩放，Shift / Alt + 滚轮仅缩放横轴 / 纵轴。拖动平移，Shift 拖动拉伸坐标。",
            "右上角设置范围、刻度、角度单位。Ctrl+0 复位。示例替换本页，可撤销。",
            "坐标图与画板保存在同一个工程中。特殊点、导数和隐式曲线为数值近似。"
        },"图形计算器",JOptionPane.PLAIN_MESSAGE);
    }

    GraphBook snapshot(){return book;}
    void load(GraphBook g){
        stop();book=g==null?GraphBook.of():g;past.clear();future.clear();lastEdit=-1;rebuild();
    }
    void stop(){timer.stop();playing=-1;for(Row r:editors)r.play.setText("▶");}
    void remember(){
        past.push(JSON.toJson(book));if(past.size()>80)past.removeLast();
        future.clear();lastEdit=-1;buttons();
    }
    private void buttons(){undo.setEnabled(!past.isEmpty());redo.setEnabled(!future.isEmpty());}
    private void travel(Deque<String> src,Deque<String> dst){
        if(src.isEmpty())return;
        stop();dst.push(JSON.toJson(book));book=JSON.fromJson(src.pop(),GraphBook.class);
        book.compile();lastEdit=-1;rebuild();docs.graphChanged();
    }
    private void replace(GraphBook g){
        stop();remember();book=g;rebuild();docs.graphChanged();plane.requestFocusInWindow();
    }
    private void rebuild(){
        rows.removeAll();editors.clear();
        for(int i=0;i<book.rows.size();i++){
            Row r=new Row(i);rows.add(r);editors.add(r);
        }
        update();buttons();rows.revalidate();rows.repaint();
    }
    private void update(){
        sync=true;
        try {
            for(Row r:editors)r.update();
            spatialBar.setVisible(book.space);
            boolean regions=book.space&&book.rows.stream().anyMatch(e->e.region!=null);
            if(regions&&solidTools.getParent()==null)head.add(solidTools,BorderLayout.SOUTH);
            else if(!regions&&solidTools.getParent()!=null)head.remove(solidTools);
            operation.setSelectedItem(book.combine);
            section.setSelectedIndex(book.cutAxis);cut.setVisible(book.cutAxis>0);
            if(!cut.getValueIsAdjusting())cut.setValue((int)Math.round(book.cutPosition*200));
            head.revalidate();head.repaint();
            intersections.setSelected(book.intersections);
            dimensions.setText(book.space?"2D 曲线":"3D 曲面");
            mode.setText(book.degrees?"角度":"弧度");
        } finally {sync=false;}
        if(playing>=0||editors.stream().anyMatch(row->row.sliding))plane.preview();
        else plane.refresh();
    }
    private void changed(){book.compile();update();docs.graphChanged();}
    void select(int index){
        if(book.active==index&&(book.space||index<0||!book.rows.get(index).spatial())){plane.refresh();return;}
        book.active=index;
        if(index>=0&&book.rows.get(index).spatial())book.space=true;
        update();
        plane.refresh();
    }
    private void pasteRows(int index,String[] lines){
        List<String> input=new ArrayList<>();
        for(String line:lines){
            if(line.isEmpty())continue;
            if(line.length()>4096||book.rows.size()+input.size()>300){
                JOptionPane.showMessageDialog(this,"单行最多 4096 字符，工作表最多 300 行。");return;
            }
            input.add(line);
        }
        if(input.isEmpty())return;
        stop();remember();
        book.rows.get(index).text=input.get(0);
        for(int j=1;j<input.size();j++)book.rows.add(index+j,new Entry(input.get(j),index+j));
        book.compile();
        for(int j=index;j<index+input.size();j++)if(book.rows.get(j).spatial())book.space=true;
        rebuild();docs.graphChanged();focus(index+input.size()-1);
    }
    private void append(String text){
        if(book.rows.size()>=300)return;
        stop();remember();book.rows.add(new Entry(text,book.rows.size()));
        book.compile();rebuild();docs.graphChanged();focus(book.rows.size()-1);
    }
    private void focus(int i){
        if(i<0||i>=editors.size())return;
        select(i);Row r=editors.get(i);
        SwingUtilities.invokeLater(()->{r.scrollRectToVisible(new Rectangle(0,0,r.getWidth(),r.getHeight()));r.field.requestFocusInWindow();});
    }
    private void next(int i){
        if(i+1<editors.size())focus(i+1);
        else if(book.rows.get(i).text.trim().isEmpty() && book.rows.get(i).table==null)focus(i);
        else append("");
    }
    private void deleteRow(int i){
        stop();remember();book.rows.remove(i);
        if(book.rows.isEmpty())book.rows.add(new Entry("",0));
        book.active=-1;book.compile();rebuild();docs.graphChanged();focus(Math.min(i,book.rows.size()-1));
    }
    void setText(int i,String text){
        sync=true;
        try {book.rows.get(i).text=text;editors.get(i).field.setText(text);}
        finally{sync=false;}
        changed();
    }
    private void key(String k){
        int i=book.active<0?book.rows.size()-1:book.active;
        FormulaField f=editors.get(i).field;
        if(book.rows.get(i).table!=null){next(i);return;}
        f.requestFocusInWindow();
        if(k.equals("↵")){next(i);return;}
        switch(k) {
            case "⌫":f.erase();break;
            case "原文":f.toggle();break;
            case "分式":f.input("frac");break;
            case "xⁿ":f.input("^");break;
            case "x₁":f.input("_");break;
            case "→":f.arrow(1,false);break;
            case "←":f.arrow(-1,false);break;
            default:f.input(k);
        }
    }

    private void animate(){
        if(playing<0||playing>=book.rows.size()){stop();return;}
        Entry e=book.rows.get(playing);
        if(e.kind!=Kind.SLIDER){stop();return;}
        double v=e.value+direction*e.step;
        if(v>=e.max||v<=e.min){v=Math.max(e.min,Math.min(e.max,v));direction*=-1;}
        setText(playing,e.parameter+"="+number(v));
    }

    private void organize(){
        if(book.active<0){focus(0);return;}
        int i=book.active;
        Object[] opts={"上移","下移","复制","删除","取消"};
        int choice=JOptionPane.showOptionDialog(this,"第 "+(i+1)+" 行","整理表达式",JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,null,opts,opts[0]);
        if(choice==3){deleteRow(i);return;}
        if(choice<0||choice>2)return;
        stop();remember();
        if(choice==2&&book.rows.size()<300)book.rows.add(i+1,JSON.fromJson(JSON.toJson(book.rows.get(i)),Entry.class));
        else {
            int j=Math.max(0,Math.min(book.rows.size()-1,i+(choice==0?-1:1)));
            Collections.swap(book.rows,i,j);book.active=j;
        }
        book.compile();rebuild();docs.graphChanged();
    }

    private class Row extends JPanel {
        final int i;
        final Entry e;
        final FormulaField field;
        final JButton play=flat("▶",null,this::togglePlay);
        final JButton limits=flat("···",null,this::range);
        final JLabel info=new JLabel();
        final JButton missing=button("",this::addMissing);
        final JLabel low=new JLabel(),high=new JLabel();
        final JPanel slider=new JPanel(new BorderLayout()),gutter=new JPanel(new BorderLayout());
        final JSlider track=new JSlider(0,1000);
        final JButton dot=new JButton();
        boolean sliding,adjustingOpacity;
        final JPanel body;
        JPanel styleBar;
        JSlider opacity;
        JLabel percent;
        JButton appearance;
        private void createStyleBar(JPanel main){
            styleBar=new JPanel(new BorderLayout(6,0));styleBar.setOpaque(false);
            appearance=button("",this::surfaceMenu);
            appearance.setHorizontalTextPosition(SwingConstants.LEFT);
            appearance.setIcon(new Icon(){
                public int getIconWidth(){return 10;}
                public int getIconHeight(){return 6;}
                public void paintIcon(Component c,Graphics src,int x,int y){
                    Graphics2D g=(Graphics2D)src.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setStroke(new BasicStroke(1.5f));g.setColor(c.getForeground());
                    g.drawPolyline(new int[]{x+1,x+5,x+9},new int[]{y+1,y+5,y+1},3);g.dispose();
                }
            });
            appearance.setMargin(new Insets(3,5,3,5));appearance.setFocusable(false);
            appearance.setToolTipText("设置曲面颜色、显示方式或单独查看");
            appearance.getAccessibleContext().setAccessibleName("第 "+(i+1)+" 行颜色和样式");
            styleBar.add(appearance,BorderLayout.WEST);
            JPanel controls=new JPanel(new BorderLayout(4,0));controls.setOpaque(false);
            JLabel caption=new JLabel("不透明度");caption.setForeground(new Color(0x526172));
            caption.setFont(caption.getFont().deriveFont(12f));controls.add(caption,BorderLayout.WEST);
            opacity=new JSlider(0,100,e.opacity);opacity.setOpaque(false);opacity.setFocusable(false);
            opacity.setPreferredSize(new Dimension(80,28));opacity.setMinimumSize(new Dimension(28,24));
            opacity.getAccessibleContext().setAccessibleName("第 "+(i+1)+" 行不透明度");
            percent=new JLabel("",SwingConstants.RIGHT);
            percent.setPreferredSize(new Dimension(40,24));percent.setFont(percent.getFont().deriveFont(13f));
            controls.add(opacity);controls.add(percent,BorderLayout.EAST);styleBar.add(controls);
            opacity.addChangeListener(ev->{
                if(sync||!editors.contains(Row.this))return;
                if(e.opacity==opacity.getValue()){
                    if(!opacity.getValueIsAdjusting())adjustingOpacity=false;
                    return;
                }
                if(!adjustingOpacity){stop();remember();}
                adjustingOpacity=opacity.getValueIsAdjusting();
                boolean membership=(e.opacity==0)!=(opacity.getValue()==0);
                e.opacity=opacity.getValue();percent.setText(e.opacity+"%");
                if(membership&&e.region!=null)GraphPanel.this.update();
                plane.preview();docs.graphChanged();
            });
            Studio.line(main,styleBar,34);
        }
        private void color(int rgb){
            remember();e.rgb=rgb&0xffffff;
            if(e.surfaceStyle==SurfaceStyle.SPECTRUM)e.surfaceStyle=SurfaceStyle.MESH;
            GraphPanel.this.update();docs.graphChanged();
        }
        private void surfaceMenu(){
            stop();
            surfaceOptions(i).show(appearance,0,appearance.getHeight());
        }
        private JPopupMenu options(){
            JPopupMenu menu=new JPopupMenu();
            JPanel palette=new JPanel(new GridLayout(2,5,5,5));
            palette.setBorder(BorderFactory.createEmptyBorder(7,8,7,8));
            for(int rgb:new int[]{0xc74440,0x2d70b3,0x388c46,0x6042a6,0xe17721,0xdf5c96,0x07989c,0x4754be,0xc29a20,0x222633}){
                JButton swatch=button(rgb==e.rgb?"✓":"",()->{menu.setVisible(false);color(rgb);});
                swatch.setToolTipText(String.format("#%06X",rgb));swatch.setMargin(new Insets(0,0,0,0));
                swatch.setFont(new Font("Segoe UI Symbol",Font.BOLD,14));
                swatch.setBackground(new Color(rgb));swatch.setForeground(Color.WHITE);
                swatch.setPreferredSize(new Dimension(34,27));palette.add(swatch);
            }
            menu.add(palette);menu.add("自定义颜色…").addActionListener(a->{
                Color c=JColorChooser.showDialog(GraphPanel.this,"第 "+(i+1)+" 行颜色",new Color(e.rgb));
                if(c!=null)color(c.getRGB());
            });
            menu.addSeparator();
            for(SurfaceStyle style:SurfaceStyle.values()){
                JRadioButtonMenuItem item=new JRadioButtonMenuItem(style.label,e.surfaceStyle==style);
                item.addActionListener(a->{remember();e.surfaceStyle=style;GraphPanel.this.update();docs.graphChanged();});
                menu.add(item);
            }
            menu.addSeparator();
            menu.add("仅显示此项").addActionListener(a->showSpatial(i));
            menu.add("全部显示").addActionListener(a->showSpatial(-1));
            return menu;
        }

        Row(int index){
            super(new BorderLayout());i=index;e=book.rows.get(i);
            setAlignmentX(0);setBackground(Color.WHITE);
            gutter.setPreferredSize(new Dimension(43,60));
            JLabel num=new JLabel(" "+(i+1));num.setFont(new Font("SansSerif",Font.PLAIN,11));num.setForeground(Color.GRAY);
            gutter.add(num,BorderLayout.NORTH);gutter.add(dot);
            dot.setBorder(null);dot.setFocusable(false);dot.setContentAreaFilled(false);
            dot.setVerticalAlignment(SwingConstants.TOP);
            dot.setToolTipText("点击显示或隐藏，右键设置样式和参数区间");
            dot.addActionListener(a->{remember();e.hidden=!e.hidden;select(i);changed();});
            dot.addMouseListener(new MouseAdapter(){
                public void mousePressed(MouseEvent event){if(SwingUtilities.isRightMouseButton(event))style();}
            });
            add(gutter,BorderLayout.WEST);
            JPanel main=Studio.column();main.setBackground(Color.WHITE);
            main.setBorder(BorderFactory.createEmptyBorder(4,9,5,2));add(main);
            this.body=main;
            field=new FormulaField(e.text);
            field.pasteRows=lines->{if(editors.contains(Row.this))GraphPanel.this.pasteRows(i,lines);};
            ((javax.swing.text.AbstractDocument)field.getDocument()).setDocumentFilter(new javax.swing.text.DocumentFilter(){
                public void replace(FilterBypass fb,int at,int len,String text,javax.swing.text.AttributeSet attrs)
                        throws javax.swing.text.BadLocationException {
                    if(fb.getDocument().getLength()-len+(text==null?0:text.length())<=4096)super.replace(fb,at,len,text,attrs);
                    else Toolkit.getDefaultToolkit().beep();
                }
            });
            field.setFont(new Font("Serif",Font.PLAIN,24));
            field.setForeground(Color.BLACK);field.setBackground(Color.WHITE);field.setCaretColor(INK);
            field.setBorder(BorderFactory.createEmptyBorder(2,4,2,0));
            field.setPreferredSize(new Dimension(100,49));field.setMaximumSize(new Dimension(Integer.MAX_VALUE,49));
            field.setAlignmentX(0);
            if(e.table==null) main.add(field);
            else {
                JButton edit=button("数据表  ·  "+e.table.length+" 个点",()->table(i));
                Studio.line(main,edit,40);
            }
            field.addFocusListener(new FocusAdapter(){
                public void focusGained(FocusEvent event){if(editors.contains(Row.this)) select(i);}
            });
            field.addActionListener(a->next(i));
            field.addKeyListener(new KeyAdapter(){
                public void keyPressed(KeyEvent event){
                    if(event.getKeyCode()==KeyEvent.VK_BACK_SPACE&&field.getText().isEmpty()&&editors.size()>1){
                        event.consume();deleteRow(i);
                    } else if(event.getKeyCode()==KeyEvent.VK_UP||event.getKeyCode()==KeyEvent.VK_DOWN){
                        boolean up=event.getKeyCode()==KeyEvent.VK_UP;
                        int to=field.vertical(up);
                        if(to>=0)field.setCaretPosition(to);
                        else if(up)focus(i-1);else next(i);
                        event.consume();
                    }
                }
            });
            field.getDocument().addDocumentListener(new DocumentListener(){
                public void insertUpdate(DocumentEvent e){edit();}
                public void removeUpdate(DocumentEvent e){edit();}
                public void changedUpdate(DocumentEvent e){}
                void edit(){
                    if(sync||!editors.contains(Row.this))return;
                    stop();long now=System.currentTimeMillis();
                    if(i!=lastEdit||now-lastType>750)remember();
                    lastEdit=i;lastType=now;e.text=field.getText();
                    if(e.text.trim().matches("(?i)z\\s*=.*"))book.space=true;
                    changed();
                    if(e.spatial()&&!book.space){book.space=true;update();}
                }
            });
            info.setFont(info.getFont().deriveFont(13f));info.setAlignmentX(0);
            main.add(info);
            if(e.kind==Kind.SURFACE)createStyleBar(main);
            missing.setAlignmentX(0);main.add(missing);
            play.setFont(new Font("Segoe UI Symbol",Font.PLAIN,15));
            play.setForeground(INK);limits.setForeground(INK);
            slider.setBackground(Color.WHITE);slider.add(play,BorderLayout.WEST);JPanel middle=new JPanel(new BorderLayout(6,0));middle.setOpaque(false);
            low.setForeground(Color.GRAY);high.setForeground(Color.GRAY);
            middle.add(low,BorderLayout.WEST);middle.add(high,BorderLayout.EAST);middle.add(track);
            slider.add(middle);slider.add(limits,BorderLayout.EAST);
            track.setOpaque(false);track.setFocusable(false);
            track.addChangeListener(event->{
                if(sync||e.parameter==null)return;
                stop();if(!sliding)remember();sliding=track.getValueIsAdjusting();
                double v=e.min+Math.round((e.max-e.min)*track.getValue()/1000./e.step)*e.step;
                setText(i,e.parameter+"="+number(Math.max(e.min,Math.min(v,e.max))));
            });
            Studio.line(main,slider,36);
            JPanel end=new JPanel(new BorderLayout());end.setOpaque(false);
            JButton close=flat("×",null,()->deleteRow(i));close.setFont(new Font("SansSerif",Font.PLAIN,21));
            close.setForeground(Color.GRAY);close.setToolTipText("移除这一行");
            end.add(close,BorderLayout.NORTH);add(end,BorderLayout.EAST);
            gutter.addMouseListener(new MouseAdapter(){public void mousePressed(MouseEvent ev){focus(i);}});
        }
        void highlight(){
            boolean selected=book.active==i;
            setBorder(selected?BorderFactory.createLineBorder(new Color(0x67A6DA),2):
                    BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDER),
                            BorderFactory.createEmptyBorder(2,2,1,2)));
            gutter.setBackground(selected?new Color(0xD8EBFC):PALE);
        }
        void update(){
            highlight();
            dot.setIcon(e.kind==Kind.EMPTY||e.kind==Kind.NOTE||e.kind==Kind.SLIDER||e.kind==Kind.NUMBER?null:new Dot(e));
            boolean hasSlider=e.kind==Kind.SLIDER;
            slider.setVisible(hasSlider);
            if(hasSlider){
                low.setText(number(e.min));high.setText(number(e.max));
                if(!track.getValueIsAdjusting())track.setValue((int)Math.round((e.value-e.min)/(e.max-e.min)*1000));
                track.setToolTipText(number(e.min)+" … "+number(e.max)+"    步长 "+number(e.step));
                limits.setToolTipText("设置上下限与步长");
            }
            String hint=e.error;
            boolean surface=(e.kind==Kind.SURFACE||book.space&&e.region!=null)&&e.error==null;
            if(surface&&styleBar==null){createStyleBar(body);body.setComponentZOrder(styleBar,2);}
            if(styleBar!=null)styleBar.setVisible(surface);
            if(surface){
                if(e.region!=null){
                    dot.setToolTipText("点击启用或排除此条件，右键设置颜色和样式");
                    opacity.setToolTipText("0% 会排除此条件");
                    if(e.region.open())hint="严格不等式不包含等号边界";
                }
                Color tint=new Color(e.rgb);
                appearance.setText(e.hidden?"已隐藏":e.surfaceStyle.label);
                appearance.setForeground(tint.getRed()+tint.getGreen()*2+tint.getBlue()>710?INK:tint.darker());
                appearance.setBackground(new Color((tint.getRed()+9*255)/10,(tint.getGreen()+9*255)/10,(tint.getBlue()+9*255)/10));
                opacity.setForeground(tint);opacity.setValue(e.opacity);percent.setText(e.opacity+"%");
            }
            if(e.kind==Kind.TABLE&&e.regression)hint=Double.isFinite(e.slope)?
                    String.format(Locale.ROOT,"y ≈ %.4gx %+.4g    R² = %.4g",e.slope,e.intercept,e.rSquared):"横坐标不足以拟合直线";
            if(e.kind==Kind.POINT3D&&book.space){
                double x=e.a.evaluate(0),y=e.b.evaluate(0),z=e.c.evaluate(0);
                Boolean inside=book.inRegion(x,y,z);
                if(!Double.isFinite(x+y+z))hint="坐标未定义";
                else if(inside!=null)hint=inside?"满足区域条件":"不满足区域条件";
            }
            if(e.kind==Kind.NUMBER)hint="=   "+(Double.isFinite(e.value)?number(e.value):"未定义");
            if(e.kind==Kind.PARAMETRIC||e.kind==Kind.PATH3D||e.kind==Kind.POLAR)hint=e.start==null?(book.degrees?"0 ≤ t ≤ 360°":"0 ≤ t ≤ 2π"):parameter(e.start)+" ≤ t ≤ "+parameter(e.end);
            String unknown=book.unknown(e);
            missing.setVisible(!unknown.isEmpty());
            if(!unknown.isEmpty()){missing.setText("添加滑块    "+unknown);hint=null;}
            info.setText(hint);info.setToolTipText(hint);info.setVisible(hint!=null);
            info.setForeground(e.error==null?new Color(0x555555):new Color(0xB34330));
            int height=field.rowHeight();
            field.setPreferredSize(new Dimension(100,height));field.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
            setMaximumSize(new Dimension(Integer.MAX_VALUE,height+15+(surface?36:0)+(hasSlider?36:0)+(hint==null?0:22)+(unknown.isEmpty()?0:32)));
            revalidate();repaint();
        }
        void addMissing(){
            String names=book.unknown(e);
            if(names.isEmpty())return;
            stop();remember();
            for(String name:names.split(", "))if(book.rows.size()<300)book.rows.add(new Entry(name+"=1",book.rows.size()));
            book.compile();rebuild();docs.graphChanged();
        }
        void togglePlay(){
            if(playing==i){stop();return;}
            stop();remember();playing=i;play.setText("Ⅱ");direction=1;timer.start();
        }
        void range(){
            stop();
            JTextField l=new JTextField(number(e.min)),r=new JTextField(number(e.max)),s=new JTextField(number(e.step));
            if(!ask("参数 "+e.parameter,new Object[]{"下限",l,"上限",r,"步长",s}))return;
            try{
                double low=scalar(l.getText()),high=scalar(r.getText()),step=scalar(s.getText());
                if(!(low<high&&step>0&&Double.isFinite(high-low+step)))throw new IllegalArgumentException("检查范围和正步长");
                remember();e.min=low;e.max=high;e.step=step;
                setText(i,e.parameter+"="+number(Math.max(low,Math.min(high,e.value))));
            } catch(Exception ex){error(ex);}
        }
        void style(){
            if(e.kind==Kind.SURFACE||book.space&&e.region!=null){surfaceMenu();return;}
            JSlider size=new JSlider(1,9,e.width);
            JCheckBox dash=new JCheckBox("虚线",e.dashed);
            JPanel colors=new JPanel(new GridLayout(1,6,4,0));
            int[] chosen={e.rgb};
            for(int rgb:COLORS) {
                JButton b=button("",()->{chosen[0]=rgb;size.setForeground(new Color(rgb));});
                b.setBackground(new Color(rgb));b.setPreferredSize(new Dimension(38,30));colors.add(b);
            }
            boolean param=e.kind==Kind.PARAMETRIC||e.kind==Kind.PATH3D||e.kind==Kind.POLAR;
            JTextField l=new JTextField(e.start==null?"0":number(e.start));
            JTextField r=new JTextField(e.end==null?(book.degrees?"360":"2*pi"):number(e.end));
            Object[] body=param?new Object[]{colors,"线宽",size,dash,"参数下限",l,"参数上限",r}
                    :new Object[]{colors,"线宽 / 点大小",size,dash};
            if(ask("图形样式",body)){
                if(param){
                    try{
                        double lo=scalar(l.getText()),hi=scalar(r.getText());
                        if(!(lo<hi&&Double.isFinite(hi-lo)))throw new IllegalArgumentException("参数上下限无效");
                        remember();e.start=lo;e.end=hi;
                    }catch(Exception ex){error(ex);return;}
                } else remember();
                e.width=size.getValue();e.dashed=dash.isSelected();e.rgb=chosen[0];changed();
            }
        }
    }

    private static final class Dot implements Icon {
        final Entry e;
        Dot(Entry e){this.e=e;}
        public int getIconWidth(){return 29;}public int getIconHeight(){return 32;}
        public void paintIcon(Component c,Graphics g,int x,int y){
            Graphics2D a=(Graphics2D)g.create();a.translate(x,y+2);
            a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            a.setColor(new Color(e.rgb));a.setStroke(new BasicStroke(2.2f));
            if(e.hidden)a.drawOval(2,2,24,24);
            else{
                a.fillOval(1,1,27,27);a.setColor(Color.WHITE);
                if(e.region!=null){
                    a.drawOval(7,7,15,15);a.drawOval(7,11,15,7);a.drawOval(11,7,7,15);
                }else if(e.kind==Kind.POINT||e.kind==Kind.POINT3D||e.kind==Kind.TABLE)a.fillOval(10,10,9,9);
                else a.draw(new java.awt.geom.CubicCurve2D.Double(4,16,12,-2,16,32,25,12));
            }
            a.dispose();
        }
    }

    private boolean ask(String title,Object[] body){
        return JOptionPane.showConfirmDialog(this,body,title,JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION;
    }
    private void error(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"检查输入",JOptionPane.WARNING_MESSAGE);}

    private void table(int i){
        Entry e=i<0?new Entry("",book.rows.size()):book.rows.get(i);
        JTextArea data=new JTextArea(11,24);
        if(e.table!=null)for(double[] p:e.table)data.append(number(p[0])+"\t"+number(p[1])+"\n");
        else data.setText("-3, 2\n-1, -2\n1, 1\n3, 4");
        JCheckBox join=new JCheckBox("按顺序连线",e.join),fit=new JCheckBox("适应数据范围",true);
        JCheckBox regression=new JCheckBox("线性回归 · 显示拟合直线和 R²",e.regression);
        while(ask("数据表",new Object[]{"每行一对 x, y，支持粘贴两列数据",new JScrollPane(data),join,regression,fit})){
            try{
                List<double[]> points=new ArrayList<>();
                double xmin=Double.POSITIVE_INFINITY,xmax=-xmin,ymin=xmin,ymax=xmax;
                for(String row:data.getText().trim().split("\\R")){
                    String[] parts=row.trim().split("[,，\\s]+");
                    if(parts.length!=2||points.size()>=10000)throw new IllegalArgumentException("请检查两列数据，最多 10000 行");
                    double x=scalar(parts[0]),y=scalar(parts[1]);
                    points.add(new double[]{x,y});
                    xmin=Math.min(xmin,x);xmax=Math.max(xmax,x);ymin=Math.min(ymin,y);ymax=Math.max(ymax,y);
                }
                if(i<0&&book.rows.size()>=300)return;
                stop();remember();
                if(fit.isSelected()&&!book.locked)bounds(xmin-1,xmax+1,ymin-1,ymax+1);
                e.table=points.toArray(new double[0][]);e.join=join.isSelected();e.regression=regression.isSelected();
                if(i<0)book.rows.add(e);
                
                book.compile();rebuild();docs.graphChanged();return;
            }catch(Exception ex){error(ex);}
        }
    }

    private void bounds(double l,double r,double b,double t){
        double sx=plane.getWidth()/(r-l),sy=plane.getHeight()/(t-b);
        if(!(sx>=1e-5&&sy>=1e-5&&sx<=1e8&&sy<=1e8&&Math.abs((l+r)*sx)<2e14&&Math.abs((t+b)*sy)<2e14))
            throw new IllegalArgumentException("请检查坐标范围，左界和下界应更小");
        book.cx=(l+r)/2;book.cy=(t+b)/2;book.sx=sx;book.sy=sy;
    }
    private void spatialSettings(){
        GraphBook b=book;
        JPanel panel=new JPanel(new GridLayout(0,3,8,8));
        for(String txt:new String[]{"坐标轴","下限","上限"})panel.add(new JLabel(txt));
        double[] bounds={b.left,b.right,b.bottom,b.top,b.zmin,b.zmax};
        JTextField[] fields=new JTextField[6];
        for(int i=0;i<6;i++){
            if(i%2==0)panel.add(new JLabel("XYZ".substring(i/2,i/2+1)));
            fields[i]=new JTextField(number(bounds[i]),9);panel.add(fields[i]);
        }
        JCheckBox auto=new JCheckBox("自动计算 Z 轴范围",b.autoZ);
        Runnable enable=()->{fields[4].setEnabled(!auto.isSelected());fields[5].setEnabled(!auto.isSelected());};
        auto.addActionListener(e->enable.run());enable.run();
        JCheckBox grid=new JCheckBox("主网格",b.grid),minor=new JCheckBox("次网格",b.minor),numbers=new JCheckBox("显示刻度",b.numbers),
            lock=new JCheckBox("锁定视图",b.locked);
        JPanel flags=new JPanel(new GridLayout(2,2));flags.add(grid);flags.add(minor);flags.add(numbers);flags.add(lock);
        JCheckBox angles=new JCheckBox("角度制 °",b.degrees);
        JCheckBox crossing=new JCheckBox("显示曲面交线",b.intersections);
        flags.setLayout(new GridLayout(3,2));flags.add(angles);flags.add(crossing);
        JCheckBox ortho=new JCheckBox("正交投影",b.orthographic);
        JCheckBox equal=new JCheckBox("三轴等比例",b.equalUnits);
        ortho.setToolTipText("远近物体等大，平行线不汇聚");
        equal.setToolTipText("三个轴使用相同的单位长度，避免球体拉伸");
        flags.setLayout(new GridLayout(4,2));flags.add(ortho);flags.add(equal);
        JComboBox<String> view=new JComboBox<>(new String[]{"保留当前视角","默认视角","俯视  XY","正视  XZ","侧视  YZ","等角视图"});
        JSpinner count=new JSpinner(new SpinnerNumberModel(b.mesh,8,GraphBook.MAX_MESH,1));
        count.setToolTipText("提高精度可改善细节，也会增加重新计算的时间");
        JPanel options=new JPanel(new GridLayout(2,2,8,6));
        options.add(new JLabel("相机视角"));options.add(view);
        options.add(new JLabel("网格精度  8 – "+GraphBook.MAX_MESH));options.add(count);
        while(ask("三维坐标系",new Object[]{panel,auto,flags,options})){
            try{
                for(int i=0;i<(auto.isSelected()?4:6);i++)bounds[i]=scalar(fields[i].getText());
                for(int i=0;i<6;i+=2)if(!(bounds[i+1]-bounds[i]>=1e-8&&bounds[i+1]-bounds[i]<=1e9))
                    throw new IllegalArgumentException("请检查上下限");
                remember();b.left=bounds[0];b.right=bounds[1];b.bottom=bounds[2];b.top=bounds[3];
                b.zmin=bounds[4];b.zmax=bounds[5];b.autoZ=auto.isSelected();
                b.grid=grid.isSelected();b.minor=minor.isSelected();b.numbers=numbers.isSelected();b.locked=lock.isSelected();
                b.degrees=angles.isSelected();b.intersections=crossing.isSelected();
                b.orthographic=ortho.isSelected();b.equalUnits=equal.isSelected();
                if(view.getSelectedIndex()>0){
                    b.panX=b.panY=0;b.zoom3=1;
                    switch(view.getSelectedIndex()){
                        case 1:b.yaw=38;b.pitch=29;break;
                        case 2:b.yaw=0;b.pitch=90;break;
                        case 3:b.yaw=0;b.pitch=0;break;
                        case 4:b.yaw=90;b.pitch=0;break;
                        case 5:b.yaw=45;b.pitch=Math.toDegrees(Math.asin(1/Math.sqrt(3)));
                            b.orthographic=true;b.equalUnits=true;break;
                    }
                }
                b.mesh=(Integer)count.getValue();changed();return;
            }catch(IllegalArgumentException ex){error(ex);}
        }
    }

    void settings(){
        if(book.space){spatialSettings();return;}
        GraphRenderer v=new GraphRenderer(book,plane.getWidth(),plane.getHeight(),false);
        JPanel grid=new JPanel(new GridLayout(0,5,8,8));
        for(String text:new String[]{"坐标轴","下限","上限","步长","标签"})grid.add(new JLabel(text));
        JCheckBox x=new JCheckBox("横轴",book.axisX),y=new JCheckBox("纵轴",book.axisY);
        String[] values={number(v.x(0)),number(v.x(v.w)),book.stepX==0?"":GraphRenderer.tick(book.stepX,book.stepX,book.piX),book.labelX,
                number(v.y(v.h)),number(v.y(0)),book.stepY==0?"":GraphRenderer.tick(book.stepY,book.stepY,book.piY),book.labelY};
        JTextField[] f=new JTextField[8];
        for(int j=0;j<8;j++){
            if(j%4==0)grid.add(j==0?x:y);
            f[j]=new JTextField(values[j],8);grid.add(f[j]);
        }
        JPanel toggles=new JPanel(new GridLayout(2,3));
        boolean[] options={book.grid,book.minor,book.numbers,book.polar,book.degrees,book.locked};
        String[] labels={"网格","次网格","刻度数值","极坐标网格","角度制 °","锁定视图"};
        JCheckBox[] c=new JCheckBox[6];
        for(int j=0;j<6;j++){c[j]=new JCheckBox(labels[j],options[j]);toggles.add(c[j]);}
        while(ask("坐标系设置",new Object[]{grid,"步长留空自动调整，可输入 pi/2。角度制关闭时使用弧度。",toggles})){
            try{
                double a=f[2].getText().trim().isEmpty()?0:scalar(f[2].getText());
                double b=f[6].getText().trim().isEmpty()?0:scalar(f[6].getText());
                if(a<0||b<0)throw new IllegalArgumentException("步长应为正数");
                remember();bounds(scalar(f[0].getText()),scalar(f[1].getText()),scalar(f[4].getText()),scalar(f[5].getText()));
                book.stepX=a;book.stepY=b;
                book.piX=f[2].getText().matches(".*(pi|π).*");book.piY=f[6].getText().matches(".*(pi|π).*");
                book.labelX=f[3].getText();book.labelY=f[7].getText();
                book.axisX=x.isSelected();book.axisY=y.isSelected();
                book.grid=c[0].isSelected();book.minor=c[1].isSelected();book.numbers=c[2].isSelected();
                book.polar=c[3].isSelected();book.degrees=c[4].isSelected();book.locked=c[5].isSelected();
                changed();return;
            }catch(Exception ex){error(ex);}
        }
    }
    private void export(){
        stop();
        JFileChooser c=new JFileChooser();
        c.setSelectedFile(new File("坐标图.png"));c.setFileFilter(new FileNameExtensionFilter("PNG","png"));
        JComboBox<String> size=new JComboBox<>(new String[]{"原图","2 ×","4 ×"});
        JPanel p=new JPanel();p.add(size);c.setAccessory(p);
        if(c.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        File f=c.getSelectedFile();
        if(!f.getName().toLowerCase(Locale.ROOT).endsWith(".png"))f=new File(f+".png");
        if(f.exists()&&!ask("覆盖文件",new Object[]{f.getName()+" 已存在，覆盖吗？"}))return;
        try{javax.imageio.ImageIO.write(plane.image(1<<size.getSelectedIndex()),"png",f);}
        catch(Exception ex){error(ex);}
    }
}
