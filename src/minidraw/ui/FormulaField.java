package minidraw.ui;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.text.DefaultEditorKit;
import java.util.regex.*;

/** The Swing document remains a copyable expression. Structured actions insert balanced syntax. */
final class FormulaField extends JTextField {
    private String source;
    java.util.function.Consumer<String[]> pasteRows;
    private MathLayout layout;
    private boolean plain,dragging;
    private int offset,justOpened=-1,explicit=-1;
    FormulaField(String text) {
        super(text);
        addCaretListener(e->repaint());
        addFocusListener(new FocusAdapter(){
            public void focusLost(FocusEvent e){repaint();}
            public void focusGained(FocusEvent e){repaint();}
        });
        setToolTipText("分式 /    根号 sqrt    上标 ^    下标 _    右箭头退出    Ctrl+M 原文");
        getActionMap().put(DefaultEditorKit.defaultKeyTypedAction,new AbstractAction(){
            public void actionPerformed(ActionEvent e){input(e.getActionCommand());}
        });
        setFocusTraversalKeysEnabled(false);
        addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){
                int k=e.getKeyCode();
                if(k==KeyEvent.VK_M&&e.isControlDown()){toggle();e.consume();return;}
                if(k==KeyEvent.VK_TAB){
                    if(visual()&&jump(e.isShiftDown())){e.consume();return;}
                    if(e.isShiftDown())transferFocusBackward();else transferFocus();
                    e.consume();return;
                }
                if(!visual()||e.isControlDown()||e.isAltDown())return;
                if(k==KeyEvent.VK_LEFT||k==KeyEvent.VK_RIGHT){
                    arrow(k==KeyEvent.VK_LEFT?-1:1,e.isShiftDown());e.consume();
                }else if(k==KeyEvent.VK_BACK_SPACE&&getSelectionStart()==getSelectionEnd()&&getCaretPosition()>0){
                    erase();e.consume();
                }
            }
        });
    }
    @Override protected void processKeyEvent(KeyEvent e) {
        char c=e.getKeyChar();
        if(visual()&&e.getID()==KeyEvent.KEY_TYPED&&!e.isControlDown()&&!e.isAltDown()
                &&c>=32&&c!=127&&c!=KeyEvent.CHAR_UNDEFINED){
            input(String.valueOf(c));e.consume();return;
        }
        super.processKeyEvent(e);
    }
    private boolean visual(){return !plain&&!getText().startsWith("#")&&getText().length()<=512;}
    void toggle(){plain=!plain;offset=0;repaint();}
    private MathLayout math(){
        if(!getText().equals(source)){
            source=getText();layout=new MathLayout(this,source);
        }
        return layout;
    }
    int rowHeight(){return !visual()?49:Math.max(49,math().height()+4);}
    int vertical(boolean up){return visual()?math().vertical(getCaretPosition(),up):-1;}
    void arrow(int d,boolean selecting){
        justOpened=-1;
        int at=getCaretPosition();
        if(!selecting&&getSelectionStart()!=getSelectionEnd())at=d<0?getSelectionStart():getSelectionEnd();
        else {
            Rectangle[] stops=math().stops;
            do at+=d;while(at>=0&&at<stops.length&&stops[at]==null);
            at=Math.max(0,Math.min(at,stops.length-1));
        }
        if(selecting)moveCaretPosition(at);else setCaretPosition(at);
    }
    private boolean jump(boolean back){
        String s=getText();int pos=getCaretPosition();
        if(back){int i=s.lastIndexOf('(',pos-2);if(i>=0){setCaretPosition(i+1);return true;}return false;}
        int next=s.indexOf(')',pos);
        if(next<0)return false;
        setCaretPosition(s.startsWith(")/(",next)?next+3:next+1);return true;
    }

    private void put(int from,int to,String value,int caret){
        if(getText().length()-to+from+value.length()>4096){Toolkit.getDefaultToolkit().beep();return;}
        select(from,to);super.replaceSelection(value);
        setCaretPosition(Math.min(getText().length(),from+caret));
    }
    private static int operandStart(String s,int pos){
        int level=0;
        for(int i=pos-1;i>=0;i--){
            char c=s.charAt(i);
            if(c==')')level++;
            else if(c=='('){if(level==0)return i+1;level--;}
            else if(level==0&&"+-=−,;:<>≤≥{*/×·÷".indexOf(c)>=0)return i+1;
        }
        return 0;
    }
    void input(String key){
        if(key==null||key.isEmpty())return;
        if(plain&&key.equals("frac")){replaceSelection("/");return;}
        if(!visual()||key.length()>1&& !key.matches("sqrt|cbrt|sin|cos|tan|ln|abs|log|frac|root|sum|prod|integral")){
            replaceSelection(key);return;
        }
        String s=getText();int a=getSelectionStart(),b=getSelectionEnd();
        String selected=s.substring(a,b);
        int opened=justOpened;justOpened=-1;
        if(key.equals("(")&&a==opened&&a==b&&s.startsWith(")",a)){explicit=a;return;}
        if(a==b&&s.startsWith(")",a)){
            int p=s.lastIndexOf('(',a-1);
            if(p>0&&p+1!=explicit&&p+1<a){
                char prefix=s.charAt(p-1);
                boolean script=prefix=='_'||prefix=='^'&&s.substring(p+1,a).matches("-?[0-9.]+");
                if(script&&("=+-*/<>×÷,≤≥∧{&;".contains(key)||prefix=='_'&&key.equals("^")
                        ||key.equals("frac")||key.equals(")")&&s.startsWith("))",a)))a=b=a+1;
            }
            if(key.equals(")")){setCaretPosition(a+1);return;}
        }
        if(key.equals("/")||key.equals("÷")||key.equals("frac")){
            if(a==b)a=operandStart(s,b);
            String top=s.substring(a,b);
            boolean group=top.startsWith("(")&&top.endsWith(")");
            int depth=0;
            for(int i=0;group&&i<top.length()-1;i++){
                char c=top.charAt(i);
                if(c=='(')depth++;
                if(c==')'&&--depth==0)group=false;
            }
            group=group&&depth==1;
            String fraction=group?top+"/()":"("+top+")/()";
            put(a,b,fraction,top.isEmpty()?1:fraction.length()-1);
            justOpened=getCaretPosition();explicit=-1;return;
        }
        if(key.equals("^")||key.equals("_")){
            String token=key+"("+selected+")";
            put(a,b,token,selected.isEmpty()?2:token.length());
            justOpened=getCaretPosition();explicit=-1;return;
        }
        if(key.equals("√"))key="sqrt";
        if(key.equals("∛"))key="cbrt";
        if(key.length()==1&&a==b) {
            for(String name:new String[]{"sqrt","cbrt"})if((s.substring(0,a)+key).endsWith(name)){
                a-=name.length()-1;key=name;break;
            }
        }
        if(key.matches("sqrt|cbrt|sin|cos|tan|ln|abs|log|root|sum|prod|integral")){
            String t=key+"("+selected+")";
            put(a,b,t,selected.isEmpty()?t.length()-1:t.length());
            justOpened=getCaretPosition();explicit=-1;return;
        }
        if(key.equals("(")){
            put(a,b,"("+selected+")",selected.isEmpty()?1:selected.length()+2);return;
        }
        put(a,b,key,key.length());
    }
    void erase(){
        int a=getSelectionStart(),b=getSelectionEnd();String s=getText();
        if(a!=b){put(a,b,"",0);return;}
        if(a==0)return;
        if(visual()){
            if(s.startsWith("()",a-1)){
                int from=a-1;
                if(s.startsWith("()/()",from)){put(from,from+5,"",0);return;}
                if(from>=2&&s.startsWith(")/()",from-2)){
                    int l=from-2,d=1;
                    while(l>0&&d>0){char c=s.charAt(--l);if(c==')')d++;if(c=='(')d--;}
                    if(d==0){String top=s.substring(l+1,from-2);put(l,a+1,top,top.length());return;}
                }
                for(String name:new String[]{"sqrt","cbrt","sin","cos","tan","ln","log","abs","^","_"})
                    if(s.substring(0,from).endsWith(name)){from-=name.length();break;}
                put(from,a+1,"",0);return;
            }
            if(s.charAt(a-1)==')'){arrow(-1,false);return;}
            if(s.charAt(a-1)=='('&&a>1){arrow(-1,false);return;}
        }
        put(a-1,b,"",0);
    }

    @Override public void replaceSelection(String content){
        if(content!=null&&pasteRows!=null&&getSelectionStart()==0&&getSelectionEnd()==getText().length()
                &&(content.indexOf('\n')>=0||content.indexOf('\r')>=0)){
            String[] lines=content.trim().split("[\\r\\n]+");
            if(lines.length>1){
                for(int i=0;i<lines.length;i++){
                    lines[i]=lines[i].trim();
                    if(!plain&&lines[i].contains("\\")&&lines[i].length()<=2048)lines[i]=latex(lines[i]);
                }
                pasteRows.accept(lines);return;
            }
            content=content.trim();
        }
        if(content!=null&&content.contains("\\")&&!plain&&content.length()<=2048)content=latex(content);
        super.replaceSelection(content);
    }
    static String latex(String text){
        String s=text.replace("$","").replace("\\left","").replace("\\right","")
                .replace("\\cdot","*").replace("\\times","*").replace("\\pi","π")
                .replace("\\theta","θ").replace("\\leq","<=").replace("\\geq",">=")
                .replace("\\le","<=").replace("\\ge",">=").replace("\\land","∧").replace("\\cap","∧")
                .replaceAll("\\\\(sin|cos|tan|ln|log)\\b","$1").replace("\\,"," ");
        for(int i=0;i<32;i++){
            String next=s.replaceAll("\\\\(?:d|t)?frac\\s*\\{([^{}]*)\\}\\s*\\{([^{}]*)\\}","(($1)/($2))")
                    .replaceAll("\\\\sqrt\\{([^{}]*)\\}","sqrt($1)")
                    .replaceAll("([_^])\\{([^{}]*)\\}","$1($2)");
            if(next.equals(s))break;s=next;
        }
        return s;
    }
    private int y0(){return (getHeight()-math().height())/2;}
    private int index(MouseEvent e){
        return math().nearest(e.getX()+offset,e.getY()-y0(),0,getText().length());
    }
    protected void processMouseEvent(MouseEvent e){
        if(visual()&&SwingUtilities.isLeftMouseButton(e)){
            if(e.getID()==MouseEvent.MOUSE_PRESSED){
                requestFocusInWindow();dragging=true;justOpened=-1;
                if(e.getClickCount()>1)selectAll();
                else if(e.isShiftDown())moveCaretPosition(index(e));else setCaretPosition(index(e));
            }
            if(e.getID()==MouseEvent.MOUSE_RELEASED)dragging=false;
            return;
        }
        super.processMouseEvent(e);
    }
    protected void processMouseMotionEvent(MouseEvent e){
        if(visual()&&dragging&&e.getID()==MouseEvent.MOUSE_DRAGGED){moveCaretPosition(index(e));return;}
        super.processMouseMotionEvent(e);
    }
    protected void paintComponent(Graphics graphics){
        if(!visual()){super.paintComponent(graphics);return;}
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            g.setColor(getBackground());g.fillRect(0,0,getWidth(),getHeight());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            MathLayout m=math();Rectangle c=m.caret(getCaretPosition());
            if(!hasFocus())offset=0;
            else offset=Math.max(0,Math.min(c.x-4,Math.max(c.x-getWidth()+9,offset)));
            g.translate(-offset,y0());m.paint(g,getSelectionStart(),getSelectionEnd());
            if(hasFocus()&&getSelectionStart()==getSelectionEnd()){
                g.setColor(new Color(0x1970C8));g.fillRect(c.x,c.y,2,c.height);
            }
        }finally{g.dispose();}
    }
}
