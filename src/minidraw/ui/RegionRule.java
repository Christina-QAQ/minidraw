package minidraw.ui;

import minidraw.math.MathExpression;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The conjunction in one expression row. Negative residuals are inside. */
final class RegionRule {
    private static final Pattern COMPARE=Pattern.compile("<=|>=|<|>");
    boolean multi;
    final List<Bound> bounds=new ArrayList<>();
    static final class Bound {
        final MathExpression a,b;
        final boolean strict;
        Bound(MathExpression left,String op,MathExpression right){
            boolean less=op.startsWith("<");
            a=less?left:right;b=less?right:left;strict=op.length()==1;
        }
        double value(double x,double y,double z){return a.evaluate(x,y,z)-b.evaluate(x,y,z);}
    }
    boolean contains(double x,double y,double z){
        for(Bound bound:bounds){
            double value=bound.value(x,y,z);
            if(!Double.isFinite(value)||(bound.strict?value>=0:value>0))return false;
        }
        return true;
    }
    boolean open(){
        for(Bound bound:bounds)if(bound.strict)return true;
        return false;
    }
    static boolean candidate(String s){
        int brace=s.indexOf('{');
        return COMPARE.matcher(brace<0?s:s.substring(0,brace)).find();
    }
    RegionRule(String text,Function<String,MathExpression> expr){
        if(GraphBook.has(text,'t'))throw new IllegalArgumentException("立体区域请用 x、y、z");
        // Three-variable evaluation uses the third argument for z.
        String s=text.replace("z","(t)").replace("&&","∧").replace(";","∧");
        if(s.contains("{")){
            int brace=s.indexOf('{');
            if(!s.endsWith("}"))throw new IllegalArgumentException("范围缺少 }");
            s=s.substring(0,brace)+"∧"+s.substring(brace+1,s.length()-1).replace("}{","∧");
        }
        int from=0,depth=0;
        for(int i=0;i<=s.length();i++){
            char c=i==s.length()?'∧':s.charAt(i);
            if(c=='(')depth++;else if(c==')')depth--;
            if(c=='∧'||c==','&&depth==0){
                if(from>0&&text.indexOf('{')<0)multi=true;
                String part=s.substring(from,i);
                while(part.startsWith("(")&&part.endsWith(")")){
                    int nesting=0,j=0;
                    for(;j<part.length()-1;j++){
                        char symbol=part.charAt(j);
                        if(symbol=='(')nesting++;
                        else if(symbol==')'&&--nesting==0)break;
                    }
                    if(j!=part.length()-1)break;
                    part=part.substring(1,part.length()-1);multi=true;
                }
                Matcher m=COMPARE.matcher(part);
                int last=0;String op=null;MathExpression prev=null;
                while(m.find()){
                    MathExpression next=expr.apply(part.substring(last,m.start()));
                    if(prev!=null)bounds.add(new Bound(prev,op,next));
                    prev=next;last=m.end();op=m.group();
                }
                if(prev==null||last==part.length())throw new IllegalArgumentException("不等式示例 0 ≤ z ≤ 3");
                bounds.add(new Bound(prev,op,expr.apply(part.substring(last))));
                from=i+1;
            }
        }
    }
}
