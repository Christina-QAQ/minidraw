package minidraw.ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/** A layout tree with cursor locations indexed by the original editable source. */
final class MathLayout {
    private final String s;
    private final Component component;
    private final int[] pair;
    private final Box root;
    final Rectangle[] stops;
    final List<int[]> fractions=new ArrayList<>();
    private final List<RunnableInk> ink=new ArrayList<>();
    private interface RunnableInk {void paint(Graphics2D g,int start,int end);}
    private interface Position {void put(int x,int y);}
    private static final class Box {
        final int w,up,down;
        final Position place;
        Box(int w,int up,int down,Position p){this.w=w;this.up=up;this.down=down;this.place=p;}
    }
    MathLayout(Component component,String text) {
        this.component=component;s=text;
        pair=new int[s.length()];stops=new Rectangle[s.length()+1];
        int[] stack=new int[s.length()];int depth=0;
        for(int i=0;i<s.length();i++){
            if(s.charAt(i)=='(')stack[depth++]=i;
            if(s.charAt(i)==')'&&depth>0)pair[stack[--depth]]=i;
        }
        root=sequence(0,s.length(),24,0);
        root.place.put(5,root.up+3);
        if(stops[0]==null)mark(0,5,root.up+3,24);
        if(stops[s.length()]==null)mark(s.length(),root.w+5,root.up+3,24);
    }
    int width(){return root.w+12;}
    int height(){return root.up+root.down+8;}
    void paint(Graphics2D g,int start,int end){for(RunnableInk p:ink)p.paint(g,start,end);}
    private void mark(int index,int x,int y,int size){
        stops[index]=new Rectangle(x,y-size/2-1,1,size+3);
    }
    int nearest(int x,int y,int lo,int hi) {
        double best=Double.POSITIVE_INFINITY;int index=lo;
        for(int i=lo;i<=hi;i++)if(stops[i]!=null){
            Rectangle r=stops[i];double dx=x-r.x,dy=y-r.getCenterY();
            double dist=dx*dx+4*dy*dy;
            if(dist<best){best=dist;index=i;}
        }
        return index;
    }
    int vertical(int at,boolean up){
        for(int[] f:fractions){
            int j=up?2:0,k=up?0:2;
            if(at>=f[j]&&at<=f[j+1])return nearest(caret(at).x,caret(f[k]).y,f[k],f[k+1]);
        }
        return -1;
    }
    Rectangle caret(int i){while(i>0&&stops[i]==null)i--;return stops[i];}
    private Box glyph(int l,int r,String text,int size,boolean italic){
        Font f=new Font(italic?"Times New Roman":"Cambria Math",italic?Font.ITALIC:Font.PLAIN,size);
        if(f.canDisplayUpTo(text)!=-1)f=new Font("Dialog",Font.PLAIN,size);
        final Font font=f;
        int pad="=<>≤≥+-−,".contains(text)?3:0;
        int w=component.getFontMetrics(font).stringWidth(text)+2*pad+(italic?2:0);
        return new Box(w,size*3/5,size*3/5,(x,y)->{
            mark(l,x,y,size);mark(r,x+w,y,size);
            if(text.length()==r-l)for(int i=1;i<text.length();i++)
                mark(l+i,x+pad+component.getFontMetrics(font).stringWidth(text.substring(0,i)),y,size);
            ink.add((g,a,b)->{
                if(a<r&&b>l){g.setColor(new Color(0xC7E1FF));g.fillRect(x,y-size/2-1,w,size+4);}
                g.setColor(new Color(0x131820));g.setFont(font);g.drawString(text,x+pad,y+size*3/10);
            });
        });
    }
    private Box empty(int at,int size){
        int w=size*2/3;
        return new Box(w,size/2,size/2,(x,y)->{
            mark(at,x+w/2,y,size);
            if(!s.isEmpty())ink.add((g,l,r)->{
                g.setColor(new Color(0xE2EEFD));g.fillRoundRect(x,y-size/2+1,w,size-2,4,4);
                g.setColor(new Color(0x92B5E4));g.drawRoundRect(x,y-size/2+1,w,size-2,4,4);
            });
        });
    }
    private Box row(List<Box> parts){
        int w=0,u=0,d=0;for(Box b:parts){w+=b.w;u=Math.max(u,b.up);d=Math.max(d,b.down);}
        return new Box(w,u,d,(x,y)->{for(Box b:parts){b.place.put(x,y);x+=b.w;}});
    }
    private boolean wrapped(int l,int r){return r-l>=2 && s.charAt(l)=='(' && pair[l]==r-1;}
    private int end(int i,int r){return pair[i]>i&&pair[i]<r?pair[i]+1:i+1;}
    private int atom(int i,int r){
        if(i>=r)return r;
        if(s.charAt(i)=='-'||s.charAt(i)=='−')i++;
        if(i>=r)return r;
        if(pair[i]>i)return end(i,r);
        if(Character.isDigit(s.charAt(i))||s.charAt(i)=='.'){
            while(i<r&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.'))i++;
        }else{
            int j=i;
            while(j<r&&Character.isLetter(s.charAt(j)))j++;
            if(j>i&&j<r&&pair[j]>j)i=end(j,r);
            else i=s.startsWith("pi",i)&&i+2<=r?i+2:i+1;
        }
        return i;
    }
    private Box inner(int l,int r,int size,int depth) {
        return wrapped(l,r)?sequence(l+1,r-1,size,depth+1):sequence(l,r,size,depth+1);
    }
    private Box fraction(Box top,int l,int slash,int r,int size,int depth){
        int next=Math.max(14,size-2);
        Box bottom=inner(slash+1,r,next,depth);
        int w=Math.max(top.w,bottom.w)+10;
        boolean a=wrapped(l,slash),b=wrapped(slash+1,r);
        fractions.add(new int[]{l+(a?1:0),slash-(a?1:0),slash+1+(b?1:0),r-(b?1:0)});
        return new Box(w,top.up+top.down+4,bottom.up+bottom.down+4,(x,y)->{
            top.place.put(x+(w-top.w)/2,y-top.down-3);
            bottom.place.put(x+(w-bottom.w)/2,y+bottom.up+3);
            if(a)mark(l,x,y,size);
            if(b)mark(r,x+w,y,size);
            ink.add((g,p,q)->{
                g.setColor(p<=slash&&q>slash?new Color(0x327DCA):Color.BLACK);
                g.setStroke(new BasicStroke(1.4f));g.drawLine(x+2,y,x+w-2,y);
            });
        });
    }
    private Box script(int pos,int r,int size,int depth){
        boolean lower=s.charAt(pos)=='_';
        Box b=inner(pos+1,r,Math.max(13,size*7/10),depth);
        int shift=lower?size/3:-size/2;
        return new Box(b.w+3,Math.max(size/2,b.up-shift),Math.max(size/2,b.down+shift),(x,y)->{
            mark(pos,x,y,size);b.place.put(x+1,y+shift);
            if(wrapped(pos+1,r))mark(r,x+b.w+3,y,size);
        });
    }
    private Box radical(int l,int open,int r,int size,int depth){
        Box b=sequence(open+1,r-1,Math.max(15,size-1),depth+1);
        int left=size*3/4,w=left+b.w+5;
        return new Box(w,b.up+5,b.down+2,(x,y)->{
            mark(l,x,y,size);b.place.put(x+left,y);mark(r,x+w,y,size);
            ink.add((g,a,d)->{
                g.setColor(new Color(0x151D25));g.setStroke(new BasicStroke(1.55f));
                Path2D line=new Path2D.Double();line.moveTo(x+1,y);line.lineTo(x+left*.27,y-2);
                line.lineTo(x+left*.53,y+b.down);line.lineTo(x+left-2,y-b.up-2);
                line.lineTo(x+w-1,y-b.up-2);g.draw(line);
                if(s.startsWith("cbrt",l)){
                    g.setFont(new Font("Serif",Font.PLAIN,12));g.drawString("3",x+2,y-6);
                }
            });
        });
    }
    private Box sequence(int l,int r,int size,int depth){
        if(l==r)return empty(l,size);
        if(depth>24)return glyph(l,r,s.substring(l,r),size,false);
        List<Box> parts=new ArrayList<>();
        int start=l,base=0;
        for(int i=l;i<r;){
            char c=s.charAt(i);
            if((c=='/'||c=='÷')&&i>start&&i+1<r) {
                int j=atom(i+1,r);
                while(j<r&&"^_".indexOf(s.charAt(j))>=0)j=atom(j+1,r);
                boolean strip=wrapped(start,i)&&parts.size()-base==3;
                Box numerator=strip?parts.get(base+1):row(new ArrayList<>(parts.subList(base,parts.size())));
                while(parts.size()>base)parts.remove(parts.size()-1);
                parts.add(fraction(numerator,start,i,j,size,depth));i=j;continue;
            }
            if((c=='^'||c=='_')&&i+1<r) {
                int j=atom(i+1,r);parts.add(script(i,j,size,depth));i=j;continue;
            }
            int open=s.startsWith("sqrt(",i)||s.startsWith("cbrt(",i)?i+4:s.startsWith("√(",i)?i+1:-1;
            if(open>=0&&open<r&&pair[open]>open&&pair[open]<r){
                int j=pair[open]+1;parts.add(radical(i,open,j,size,depth));i=j;continue;
            }
            if(c=='('&&pair[i]>i&&pair[i]<r){
                int j=pair[i];Box b=sequence(i+1,j,size,depth+1);
                int tall=Math.min(size*2,Math.max(size,Math.max(b.up,b.down)*3/2));
                parts.add(glyph(i,i+1,"(",tall,false));parts.add(b);parts.add(glyph(j,j+1,")",tall,false));i=j+1;continue;
            }
            String token=String.valueOf(c);int j=i+1;
            if(Character.isLetter(c)){
                while(j<r&&Character.isLetter(s.charAt(j)))j++;
                token=s.substring(i,j);
                if(token.equals("pi"))token="π";else if(token.equals("theta"))token="θ";
            }else if((c=='<'||c=='>')&&j<r&&s.charAt(j)=='='){token=c=='<'?"≤":"≥";j++;}
            else if(c=='*')token="·";else if(c=='-')token="−";else if(c=='\'')token="′";
            parts.add(glyph(i,j,token,size,token.matches("[a-zθ]")));
            if("+-−=<>≤≥,;:{*×·(".indexOf(c)>=0){base=parts.size();start=j;}
            i=j;
        }
        return row(parts);
    }
}
