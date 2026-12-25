package minidraw.ui;

import minidraw.math.MathExpression;
import java.util.*;
import java.util.regex.*;
import java.math.BigDecimal;

/** Serializable worksheet. Parsed trees are transient and rebuilt on changes. */
public final class GraphBook implements Cloneable {
    static final int[] COLORS={0xc74440,0x2d70b3,0x388c46,0x6042a6,0x111111,0xe17721};
    static final Pattern SLIDER=Pattern.compile("([a-df-qs-w](?:_[a-z0-9]+)?|[xytzre]_[a-z0-9]+)=([^=<>]+)");
    static final Pattern NAMED=Pattern.compile("([fghp])\\(x\\)=([^=<>]+)");
    static final Pattern RELATION=Pattern.compile("([^<>!=]+)(<=|>=|<|>|=)([^=<>]+)");
    static final Pattern WORD=Pattern.compile("[a-z_]+");
    enum SurfaceStyle {
        MESH("网格"), SMOOTH("光滑"), WIRE("线框"), SPECTRUM("渐变");
        final String label;
        SurfaceStyle(String label){this.label=label;}
    }
    enum Combine {
        INTERSECTION("交集"), UNION("并集"), DIFFERENCE("差集"), OVERLAY("叠加");
        final String label;
        Combine(String label){this.label=label;}
        @Override public String toString(){return label;}
    }
    enum Kind { REGION, SURFACE, POINT3D, PATH3D, EMPTY, NUMBER, SLIDER, Y, X, IMPLICIT, POLAR, PARAMETRIC, POINT, TABLE, NOTE }
    double cx,cy,sx=52,sy=52,stepX,stepY;
    boolean grid=true,minor=true,axisX=true,axisY=true,numbers=true,polar,degrees,locked;
    boolean piX,piY;
    String labelX="",labelY="";
    boolean space,autoZ=true,intersections=true;
    transient SolidMesh solidCache;
    transient SurfaceGeometry geometry;
    double zoom3=1,panX,panY;
    boolean orthographic,equalUnits;
    static final int MAX_MESH=96;

    // UI edits replace compiled trees, conditions and region rules as a unit.
    // Keep those immutable objects shared, copy all editable row properties.
    GraphBook snapshot(){
        try{
            GraphBook copy=(GraphBook)super.clone();
            copy.rows=new ArrayList<>(rows.size());
            for(Entry e:rows)copy.rows.add(e.copy());
            copy.solidCache=null;copy.geometry=null;
            return copy;
        }catch(CloneNotSupportedException ex){throw new AssertionError(ex);}
    }
    Combine combine=Combine.INTERSECTION;
    int cutAxis; // 0 off, 1/2/3 clip from positive X/Y/Z.
    double cutPosition=.5;
    double yaw=38,pitch=29,left=-8,right=8,bottom=-8,top=8,zmin=-3,zmax=3;
    int mesh=54;
    String palette; // Legacy 4.2 global palette.
    int active=-1,chosenSurface=-1;
    List<Entry> rows=new ArrayList<>();

    static class Entry implements Cloneable {
        private Entry copy() throws CloneNotSupportedException {return (Entry)super.clone();}
        String text="";
        int rgb,width=3;
        int opacity=85;
        SurfaceStyle surfaceStyle;
        boolean hidden,dashed,join,regression;
        transient double slope,intercept,rSquared;
        transient List<Condition> branches;
        transient List<MathExpression> pieces;
        double min=-10,max=10,step=.1;
        Double start,end;
        double[][] table;
        transient Kind kind;
        transient RegionRule region;
        transient boolean implicit3D;
        transient MathExpression a,b,c;
        transient String error,relation,parameter,surface;
        transient double value;
        transient List<Condition> limits;
        Entry() {}
        Entry(String text,int index) {this.text=text;rgb=COLORS[index%COLORS.length];}
        double eval(double x,double y,double t) {
            if(branches!=null) {
                for(int i=0;i<branches.size();i++)if(branches.get(i).ok(x,y,t))
                    return pieces.get(i).evaluate(x,y,t);
                return a==null?Double.NaN:a.evaluate(x,y,t);
            }
            if(limits!=null) for(Condition c:limits) if(!c.ok(x,y,t)) return Double.NaN;
            return a.evaluate(x,y,t);
        }
        double y(double x) {return eval(x,0,x);}
        double x(double y) {return eval(0,y,y);}
        boolean inside(double z) {return relation.startsWith("<") ? z<=0 : z>=0;}
        boolean shade() {return relation!=null && !relation.equals("=");}
        boolean spatial(){return kind==Kind.REGION||kind==Kind.SURFACE||kind==Kind.POINT3D||kind==Kind.PATH3D;}
        boolean visible3D(){return (spatial()||region!=null)&&!hidden&&error==null&&opacity>0;}
        boolean curve() {return !hidden && error==null && (kind==Kind.X || kind==Kind.Y || kind==Kind.IMPLICIT
                || kind==Kind.PARAMETRIC || kind==Kind.POLAR || kind==Kind.POINT || kind==Kind.TABLE);}
    }

    private static class Condition {
        MathExpression lhs,rhs;
        String op;
        boolean ok(double x,double y,double t) {
            double l=lhs.evaluate(x,y,t), r=rhs.evaluate(x,y,t);
            switch(op) {case "=":return l==r;case "<":return l<r;case ">":return l>r;case ">=":return l>=r;default:return l<=r;}
        }
    }

    static GraphBook of(String... expressions) {
        GraphBook g=new GraphBook();
        for(String text:expressions) g.rows.add(new Entry(text,g.rows.size()));
        if(g.rows.isEmpty()) g.rows.add(new Entry("",0));
        g.compile(); return g;
    }

    // Test the mathematical conditions before display clipping, including strict boundaries.
    Boolean inRegion(double x,double y,double z){
        Boolean in=null;
        for(Entry e:rows)if(e.region!=null&&e.visible3D()){
            boolean next=e.region.contains(x,y,z);
            if(in==null)in=next;
            else if(combine==Combine.INTERSECTION)in=in&&next;
            else if(combine==Combine.DIFFERENCE)in=in&&!next;
            else in=in||next;
        }
        return in;
    }
    static GraphBook solidExample(int example){
        GraphBook b;
        switch(example){
            case 0:
                b=of("x^2+y^2+z^2≤16","x^2+y^2≤9","z≤a-0.6x","a=2.4");
                b.rows.get(3).min=-4;b.rows.get(3).max=4;
                b.pitch=27;b.yaw=35;break;
            case 1:
                b=of("(x+a)^2+y^2+z^2≤16","(x-a)^2+y^2+z^2≤16","a=1.5");
                b.rows.get(2).min=0;b.rows.get(2).max=5;b.pitch=22;b.yaw=15;break;
            case 2:
                b=of("x^2+y^2≤9","y^2+z^2≤9","x^2+z^2≤9");b.yaw=30;b.pitch=25;break;
            case 3:
                b=of("x^2+y^2+z^2≤16","x^2+y^2≤a^2","a=1.6");
                b.combine=Combine.DIFFERENCE;b.rows.get(2).min=0;b.rows.get(2).max=4;
                b.cutAxis=2;b.cutPosition=.55;b.yaw=145;break;
            default:
                b=of("x^2+y^2≤z","z≤6-x-y","z≥0");b.yaw=46;b.pitch=25;b.autoZ=false;b.zmin=-1;b.zmax=12;break;
        }
        b.space=true;b.right=b.top=example==2?4:example==1?5.5:5;
        b.left=b.bottom=-b.right;b.equalUnits=true;
        int[] colors={0x2977c8,0x0b9b88,0xed8934};
        for(int i=0;i<b.rows.size();i++)if(b.rows.get(i).region!=null){
            b.rows.get(i).rgb=colors[i%3];b.rows.get(i).opacity=88;
        }
        return b;
    }
    static GraphBook sphere(){
        GraphBook g=of("x^2+y^2+z^2=16","z=a*x+1","a=0.5");
        g.space=true;g.left=g.bottom=-5.5;g.right=g.top=5.5;g.mesh=60;g.equalUnits=true;
        g.rows.get(0).rgb=0x2374bd;g.rows.get(0).opacity=66;
        g.rows.get(1).rgb=0xeb7525;g.rows.get(1).opacity=62;
        g.rows.get(2).min=-2;g.rows.get(2).max=2;g.rows.get(2).step=.05;
        return g;
    }
    static GraphBook layers(){
        GraphBook g=of("z=sin(x)+cos(y)","z=a","z=(x^2+y^2)/8-2","a=0.3");
        g.space=true;g.active=0;g.left=g.bottom=-4.5;g.right=g.top=4.5;
        g.rows.get(0).rgb=0x2869c5;g.rows.get(0).opacity=88;
        g.rows.get(1).rgb=0xe9822c;g.rows.get(1).opacity=45;g.rows.get(1).surfaceStyle=SurfaceStyle.SMOOTH;
        g.rows.get(2).rgb=0x139672;g.rows.get(2).opacity=65;
        g.rows.get(3).min=-2;g.rows.get(3).max=2;g.rows.get(3).step=.05;
        return g;
    }
    Entry surfaceEntry(){
        if(active>=0&&active<rows.size()){
            Entry current=rows.get(active);
            if(current.kind==Kind.SURFACE&&current.visible3D()){
                chosenSurface=active;
                return current;
            }
        }
        if(chosenSurface>=0&&chosenSurface<rows.size()){
            Entry previous=rows.get(chosenSurface);
            if(previous.kind==Kind.SURFACE&&previous.visible3D())return previous;
        }
        for(Entry e:rows)if(e.kind==Kind.SURFACE&&e.visible3D())return e;
        return null;
    }
    static GraphBook demo() {
        GraphBook g=of("f(x)=a sin(x)","g(x)=x^2/4-3","a=2");
        g.rows.get(2).min=-5;g.rows.get(2).max=5;
        return g;
    }

    public void validate() {
        if(rows==null||rows.size()>300||rows.isEmpty()||!Double.isFinite(cx+cy+sx+sy+stepX+stepY)
                ||sx<.00001||sx>1e8||sy<.00001||sy>1e8||stepX<0||stepY<0||labelX==null||labelY==null
                ||Math.abs(cx*sx)>1e14||Math.abs(cy*sy)>1e14) throw new IllegalArgumentException("无效坐标系");
        for(Entry e:rows) {
            if(e==null||e.text==null||e.text.length()>4096||e.width<1||e.width>12||e.opacity<0||e.opacity>100
                    ||!(e.max>e.min&&e.step>0&&Double.isFinite(e.max-e.min+e.step)))
                throw new IllegalArgumentException("无效表达式行");
            if(e.start!=null && (e.end==null||!Double.isFinite(e.end-e.start)||e.end<=e.start))
                throw new IllegalArgumentException("参数区间无效");
            if(e.table!=null) for(double[] p:e.table) if(p==null||p.length!=2||!Double.isFinite(p[0]+p[1]))
                throw new IllegalArgumentException("无效数据表");
        }
        if(!(right>left && top>bottom && zmax>zmin && Double.isFinite(right-left+top-bottom+zmax-zmin)
                && Double.isFinite(yaw+pitch) && mesh>=8 && mesh<=MAX_MESH
                && zoom3>=.15 && zoom3<=20 && Math.abs(panX)<=32 && Math.abs(panY)<=32))throw new IllegalArgumentException("三维坐标范围无效");
        if(combine==null||cutAxis<0||cutAxis>3||!(cutPosition>=0&&cutPosition<=1))
            throw new IllegalArgumentException("区域设置无效");
        if(palette!=null)minidraw.shape.Function3DConfig.ColorMode.valueOf(palette);
        if(active>=rows.size()||active<0) active=-1;
        compile();
    }

    static String number(double v) {
        if(v==0) return "0";
        if(Math.abs(v)>=1e8||Math.abs(v)<1e-5) return String.format(Locale.ROOT,"%.6g",v);
        return BigDecimal.valueOf(v).setScale(9,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("\\band\\b","∧").replace("且","∧").replace("∩","∧").replaceAll("_\\(([a-z0-9]+)\\)","_$1").replaceAll("(?<=[a-z])\\s+(?=[a-z])","*").replaceAll("\\s+","").replace("−","-").replace("≤","<=")
                .replace("≥",">=").replace("²","^2").replace("³","^3").replace("√","sqrt")
                .replace("θ","t").replace("theta","t").replace("，",",").replace("（","(").replace("）",")")
                .replace("′","'").replace("'(","_prime(").replaceAll("\\|([^|]+)\\|","abs($1)");
    }
    static double scalar(String text) {
        String s=normalize(text);
        if(has(s,'x')||has(s,'y')||has(s,'t')) throw new IllegalArgumentException("需要常数");
        double n=MathExpression.compile(s).evaluate(0);
        if(!Double.isFinite(n)) throw new IllegalArgumentException("数值未定义");
        return n;
    }
    static boolean has(String s,char c) {
        Matcher m=WORD.matcher(s);
        while(m.find()) if(m.group().matches("[xyt]+") && m.group().indexOf(c)>=0) return true;
        return false;
    }

    private transient Map<String,String> constants;
    private transient Map<String,MathExpression> functions;

    void compile() {
        solidCache=null;geometry=null;
        constants=new HashMap<>();functions=new HashMap<>();
        for(Entry e:rows) {
            e.error=e.parameter=e.relation=null;e.region=null;e.implicit3D=false;e.a=e.b=e.c=null;e.limits=null;e.branches=null;e.pieces=null;e.kind=Kind.EMPTY;
            if(e.table!=null) {
                e.kind=Kind.TABLE;
                if(e.regression)fitLine(e);
                continue;
            }
            if(e.text.trim().startsWith("#")) {e.kind=Kind.NOTE;continue;}
            if(e.text.length()>512) {e.error="表达式过长";continue;}
            String s=normalize(e.text);
            Matcher m=SLIDER.matcher(s);
            if(m.matches()&&!m.group(1).equals("t")) {
                try {
                    e.value=scalar(m.group(2));
                    if(constants.containsKey(m.group(1))) throw new IllegalArgumentException("参数重复定义");
                    e.parameter=m.group(1); e.kind=Kind.SLIDER;
                    constants.put(e.parameter,"("+number(e.value)+")");
                } catch(IllegalArgumentException | StackOverflowError ex){e.error=message(ex);}
            }
        }
        for(int pass=0;pass<2;pass++) for(Entry e:rows) {
            if(e.kind!=Kind.EMPTY||e.error!=null||e.text.trim().isEmpty()) continue;
            String s=normalize(e.text);
            boolean named=s.matches("[fghp]\\(x\\)=.*");
            if((pass==0)!=named) continue;
            try {parse(e,substitute(s));}
            catch(IllegalArgumentException | StackOverflowError ex) {e.error=message(ex);}
        }
        for(Entry e:rows)if((e.kind==Kind.SURFACE||e.region!=null)&&e.surfaceStyle==null){
            e.surfaceStyle=e.implicit3D||e.region!=null?SurfaceStyle.SMOOTH:SurfaceStyle.MESH;
            if(palette!=null){
                e.opacity=100;
                if("SPECTRUM".equals(palette))e.surfaceStyle=SurfaceStyle.SPECTRUM;
                if("WIREFRAME".equals(palette))e.surfaceStyle=SurfaceStyle.WIRE;
                if("TRANSLUCENT".equals(palette))e.opacity=48;
            }
        }
        palette=null;
    }

    private static void fitLine(Entry e) {
        double mx=0,my=0,xx=0,yy=0,xy=0;
        int n=0;
        for(double[] p:e.table) {
            double dx=p[0]-mx,dy=p[1]-my;
            mx+=dx/++n;my+=dy/n;
            xx+=dx*(p[0]-mx);yy+=dy*(p[1]-my);xy+=dx*(p[1]-my);
        }
        e.slope=xy/xx;e.intercept=my-mx*e.slope;
        e.rSquared=yy==0?Double.NaN:xy/xx*xy/yy;
    }

    private static String message(Throwable ex) { return ex.getMessage()==null?"请简化表达式":ex.getMessage(); }

    String unknown(Entry e) {
        if(e.error==null||!e.error.contains("未知"))return "";
        Matcher sub=Pattern.compile("[a-z]_[a-z0-9]+").matcher(normalize(e.text));
        while(sub.find())if(!sub.group().endsWith("_prime")&&!constants.containsKey(sub.group()))return sub.group();
        Set<String> names=new LinkedHashSet<>();
        Matcher m=WORD.matcher(normalize(e.text));
        while(m.find()){
            String word=m.group();
            if(word.equals("pi")||word.length()>3||word.matches("sin|cos|tan|cot|sec|csc|exp|ln|log|abs|pow|min|max")) continue;
            if(m.end()<m.regionEnd()&&normalize(e.text).charAt(m.end())=='(' && word.matches("[fghp]"))continue;
            for(char c:word.toCharArray())if((""+c).matches("[a-df-qs-w]") && !constants.containsKey(""+c))names.add(""+c);
        }
        return String.join(", ",names);
    }

    private String substitute(String s) {
        Matcher index=Pattern.compile("[a-z]_[a-z0-9]+").matcher(s);
        StringBuffer replaced=new StringBuffer();
        while(index.find())if(constants.containsKey(index.group()))
            index.appendReplacement(replaced,Matcher.quoteReplacement(constants.get(index.group())));
        index.appendTail(replaced);
        s=replaced.toString();
        Matcher m=WORD.matcher(s);
        StringBuffer b=new StringBuffer();
        while(m.find()) {
            String word=m.group();
            if(word.matches("root|sum|prod|mean|median|stdev|integral")||word.equals("pi")||word.equals("e")||word.contains("_")||word.matches("sin|cos|tan|cot|sec|csc|asin|acos|atan|sinh|cosh|tanh|exp|ln|log|sqrt|cbrt|abs|sign|floor|ceil|round|sinc|pow|hypot|min|max")) continue;
            StringBuilder out=new StringBuilder();
            for(int i=0;i<word.length();i++) {
                String k=word.substring(i,i+1);
                if(i==word.length()-1 && m.end()<s.length() && s.charAt(m.end())=='(' && "fghp".contains(k)) out.append(k);
                else if(constants.containsKey(k)) out.append(constants.get(k));
                else if("xyt".contains(k)) out.append("("+k+")");
                else out.append(k);
            }
            m.appendReplacement(b,Matcher.quoteReplacement(out.toString()));
        }
        m.appendTail(b);
        return b.toString().replaceAll("^([fghp])\\(\\(x\\)\\)=","$1(x)=");
    }

    private MathExpression expr(String s) {return MathExpression.compile(s,functions,degrees);}
    private void parse(Entry e,String s) {
        if(s.matches("(sum|prod|mean|median|stdev)\\(.*\\)")){
            int start=s.indexOf('(');
            String op=s.substring(0,start),body=s.substring(start+1,s.length()-1);
            if(op.equals("sum")||op.equals("prod")){
                int r=body.lastIndexOf(','),l=body.lastIndexOf(',',r-1);
                if(l<1)throw new IllegalArgumentException("示例 sum(x^2,1,10)");
                double low=scalar(body.substring(l+1,r)),high=scalar(body.substring(r+1));
                if(low!=Math.rint(low)||high!=Math.rint(high)||high<low||high-low>9999)
                    throw new IllegalArgumentException("需要整数上下限，最多 10000 项");
                MathExpression fn=expr(body.substring(0,l));
                e.value=op.equals("sum")?0:1;
                for(int k=0;k<=high-low;k++){
                    double term=fn.evaluate(low+k);
                    e.value=op.equals("sum")?e.value+term:e.value*term;
                }
            }else{
                String[] values=body.replace("[","").replace("]","").split(",");
                double[] data=new double[values.length];
                double mean=0,m2=0;
                for(int j=0;j<data.length;j++){
                    double value=scalar(values[j]),delta=value-mean;
                    data[j]=value;mean+=delta/(j+1);m2+=delta*(value-mean);
                }
                if(data.length==0)throw new IllegalArgumentException("请提供数值");
                Arrays.sort(data);
                e.value=op.equals("mean")?mean:op.equals("stdev")?Math.sqrt(m2/(data.length-1)):
                        (data[data.length/2]+data[(data.length-1)/2])/2;
            }
            e.kind=Kind.NUMBER;return;
        }
        if(s.startsWith("integral(")&&s.endsWith(")")){
            String body=s.substring(9,s.length()-1);
            int r=body.lastIndexOf(','),l=body.lastIndexOf(',',r-1);
            if(l<1)throw new IllegalArgumentException("示例 integral(sin(x),0,pi)");
            MathExpression integrand=expr(body.substring(0,l));
            double low=scalar(body.substring(l+1,r)),high=scalar(body.substring(r+1));
            double sum=0;
            for(int j=0;j<=2048;j++){
                double v=integrand.evaluate(low+(high-low)*j/2048);
                sum+=v*((j==0||j==2048)?1:j%2==0?2:4);
            }
            e.kind=Kind.NUMBER;e.value=sum*(high-low)/6144;return;
        }
        if(s.startsWith("(y)={")||s.startsWith("z={")||s.startsWith("{")){
            if(!s.endsWith("}"))throw new IllegalArgumentException("请补全分段函数");
            String[] parts=s.substring(s.indexOf('{')+1,s.length()-1).split(",");
            e.branches=new ArrayList<>();e.pieces=new ArrayList<>();
            for(int k=0;k<parts.length;k++){
                String[] pair=parts[k].split(":",-1);
                if(pair.length==1&&k==parts.length-1){e.a=expr(pair[0]);break;}
                Matcher rule=RELATION.matcher(pair[0]);
                if(!rule.matches()||pair.length!=2)throw new IllegalArgumentException("示例 {x<0:-x,x^2}");
                Condition c=new Condition();c.lhs=expr(rule.group(1));c.rhs=expr(rule.group(3));c.op=rule.group(2);
                e.branches.add(c);e.pieces.add(expr(pair[1]));
            }
            e.kind=s.startsWith("z=")?Kind.SURFACE:Kind.Y;return;
        }
        if(RegionRule.candidate(s)&&!has(s,'t')){
            e.region=new RegionRule(s,this::expr);
            if(s.contains("z")||e.region.multi){
                e.kind=Kind.REGION;return;
            }
        }
        int brace=s.indexOf('{');
        String lhs=brace<0?s:s.substring(0,brace);
        // The third evaluation slot is t for paths and z for implicit equations.
        boolean implicit=(lhs.startsWith("z=")?lhs.substring(2):lhs).contains("z")&&lhs.contains("=");
        if(implicit){
            if(has(s,'t'))throw new IllegalArgumentException("隐式曲面请用 x、y、z");
            s=s.replace("z","(t)");brace=s.indexOf('{');
        }
        if(brace>=0) {
            if(!s.endsWith("}")) throw new IllegalArgumentException("范围缺少 }");
            e.limits=new ArrayList<>();
            for(String part:s.substring(brace+1,s.length()-1).split("\\}\\{|,")) {
                Matcher m=Pattern.compile("<=|>=|<|>").matcher(part);
                int last=0; String op=null; MathExpression prev=null;
                while(m.find()) {
                    MathExpression next=expr(part.substring(last,m.start()));
                    if(prev!=null) condition(e,prev,op,next);
                    prev=next;op=m.group();last=m.end();
                }
                if(prev==null) throw new IllegalArgumentException("范围示例 {-3<x<3}");
                condition(e,prev,op,expr(part.substring(last)));
            }
            s=s.substring(0,brace);
        }
        if(implicit){
            Matcher relation=RELATION.matcher(s);
            if(!relation.matches()||!relation.group(2).equals("="))
                throw new IllegalArgumentException("请使用等式，例如 x^2+y^2+z^2=16");
            e.a=expr("("+relation.group(1)+")-("+relation.group(3)+")");
            e.kind=Kind.SURFACE;e.implicit3D=true;return;
        }
        if(s.startsWith("z=")){
            e.surface=s.substring(2);
            e.a=expr(e.surface);e.kind=Kind.SURFACE;return;
        }
        Matcher name=NAMED.matcher(s);
        if(name.matches()) {
            String n=name.group(1);
            if(functions.containsKey(n)) throw new IllegalArgumentException("函数重复定义");
            e.a=expr(name.group(2)); e.kind=Kind.Y;
            functions.put(n,e.a); functions.put(n+"_prime",e.a);return;
        }
        if(s.startsWith("(")&&s.endsWith(")")) {
            int level=0,first=-1,second=-1;
            for(int i=0;i<s.length();i++) {
                char c=s.charAt(i);
                if(c=='(') level++; else if(c==')') level--;
                if(c==','&&level==1) {
                    if(first<0)first=i;else second=i;
                }
            }
            if(first>0){
                e.a=expr(s.substring(1,first));e.b=expr(s.substring(first+1,second<0?s.length()-1:second));
                if(second>0){
                    if(has(s,'x')||has(s,'y'))throw new IllegalArgumentException("空间曲线请使用参数 t");
                    e.c=expr(s.substring(second+1,s.length()-1));
                    e.kind=has(s,'t')?Kind.PATH3D:Kind.POINT3D;
                }else e.kind=has(s,'t')?Kind.PARAMETRIC:Kind.POINT;
                return;
            }
        }
        if(s.startsWith("r=")) {e.a=expr(s.substring(2));e.kind=Kind.POLAR;return;}
        Matcher band=Pattern.compile("([^<>!=]+)(<=|<|>=|>)([^<>!=]+)(<=|<|>=|>)([^<>!=]+)").matcher(s);
        if(band.matches()){
            String l=band.group(1),m=band.group(3),r=band.group(5);
            String a=band.group(2).startsWith("<")?"("+l+")-("+m+")":"("+m+")-("+l+")";
            String b=band.group(4).startsWith("<")?"("+m+")-("+r+")":"("+r+")-("+m+")";
            e.a=expr("max("+a+","+b+")");
            e.kind=Kind.IMPLICIT;e.relation=band.group(2).length()==2&&band.group(4).length()==2?"<=":"<";
            return;
        }
        Matcher rel=RELATION.matcher(s);
        if(rel.matches()) {
            String l=rel.group(1),r=rel.group(3);e.relation=rel.group(2);
            if(l.equals("(y)")&&!has(r,'y')) {e.a=expr(r);e.kind=Kind.Y;}
            else if(l.equals("(x)")&&!has(r,'x')) {e.a=expr(r);e.kind=Kind.X;}
            else {e.a=expr("("+l+")-("+r+")");e.kind=Kind.IMPLICIT;}
            return;
        }
        e.a=expr(s);
        if(!has(s,'x')&&!has(s,'y')&&!has(s,'t')) {e.kind=Kind.NUMBER;e.value=e.a.evaluate(0);}
        else e.kind=Kind.Y;
    }
    private static void condition(Entry e,MathExpression l,String op,MathExpression r) {
        Condition c=new Condition();c.lhs=l;c.rhs=r;c.op=op;e.limits.add(c);
    }
}
