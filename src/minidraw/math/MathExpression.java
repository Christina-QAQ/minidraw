package minidraw.math;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 数学表达式编译器与求值器（纯 JDK 实现，零第三方依赖）。
 *
 * <p>采用词法分析 + 递归下降语法分析（Recursive Descent Parser），将字符串公式
 * 编译为不可变的抽象语法树（AST），在采样数千个二维/三维点时无需重复解析字符串。</p>
 *
 * <p>支持的语法特性：</p>
 * <ul>
 *   <li>变量：{@code x}、{@code y}、{@code t}（以及 {@code theta} 作为 {@code t} 的别名）；</li>
 *   <li>常数：{@code pi}（或 {@code π}）、{@code e}；</li>
 *   <li>运算符：{@code +}、{@code -}、{@code *}、{@code /}、{@code %}、{@code ^}（右结合幂运算）、正负号；</li>
 *   <li>隐式乘法：例如 {@code 2x}、{@code 2pi}、{@code 3sin(x)}、{@code (x+1)(x-1)}、{@code sin(x)cos(y)}；</li>
 *   <li>单参数函数：{@code sin, cos, tan, cot, sec, csc, asin, acos, atan, sinh, cosh, tanh,
 *       exp, ln, log, log10, log2, sqrt, cbrt, abs, sign, sgn, floor, ceil, round, sinc}；</li>
 *   <li>双参数函数：{@code pow(a,b), atan2(y,x), hypot(x,y), min(a,b), max(a,b)}。</li>
 * </ul>
 */
public final class MathExpression {

    private final String source;
    private final Node root;

    private MathExpression(String source, Node root) {
        this.source = source;
        this.root = root;
    }

    /**
     * 编译数学表达式字符串。
     *
     * @param expression 表达式文本，例如 {@code "sin(x) + 0.5*cos(2*x)"}
     * @return 编译后的表达式对象
     * @throws IllegalArgumentException 表达式为空或存在语法错误时抛出
     */
    public static MathExpression compile(String expression) {
        return compile(expression,java.util.Collections.emptyMap(),false);
    }

    /** Bind previously compiled worksheet definitions without rewriting the formula. */
    public static MathExpression compile(String expression, java.util.Map<String,MathExpression> functions, boolean degrees) {
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException("函数表达式不能为空");
        }
        String trimmed = expression.trim();
        List<Token> tokens = tokenize(trimmed,functions);
        Parser parser = new Parser(tokens,functions,degrees);
        Node root = parser.parseExpression();
        if (parser.hasMore()) {
            throw new IllegalArgumentException("表达式存在多余内容：" + parser.peek().text);
        }
        return new MathExpression(trimmed, root);
    }

    /** 原始表达式字符串。 */
    public String getSource() {
        return source;
    }

    /** 计算单变量函数 f(x) 的值（此时 y=0, t=x）。 */
    public double evaluate(double x) {
        return root.eval(x, 0.0, x);
    }

    /** 计算双变量函数 f(x, y) 的值（此时 t=0）。 */
    public double evaluate(double x, double y) {
        return root.eval(x, y, 0.0);
    }

    /** 计算参数/极坐标函数 f(t) 的值（此时 x=t, y=0）。 */
    public double evaluateT(double t) {
        return root.eval(t, 0.0, t);
    }

    /** 计算完整三变量 f(x, y, t) 的值。 */
    public double evaluate(double x, double y, double t) {
        return root.eval(x, y, t);
    }

    @Override
    public String toString() {
        return source;
    }

    // ------------------------------------------------------------------
    // 词法分析（Lexer）
    // ------------------------------------------------------------------

    private enum TokenType {
        NUMBER,
        VARIABLE,
        FUNCTION,
        PLUS,
        MINUS,
        STAR,
        SLASH,
        PERCENT,
        CARET,
        LPAREN,
        RPAREN,
        COMMA
    }

    private static final class Token {
        final TokenType type;
        final String text;
        final double numberValue;

        Token(TokenType type, String text, double numberValue) {
            this.type = type;
            this.text = text;
            this.numberValue = numberValue;
        }
    }

    private static List<Token> tokenize(String expr,java.util.Map<String,MathExpression> functions) {
        List<Token> raw = new ArrayList<Token>();
        int i = 0;
        int n = expr.length();
        while (i < n) {
            char c = expr.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            // 支持全角括号、逗号、乘号、减号等常见中文输入容错
            if (c == '（') {
                raw.add(new Token(TokenType.LPAREN, "(", 0));
                i++;
                continue;
            }
            if (c == '）') {
                raw.add(new Token(TokenType.RPAREN, ")", 0));
                i++;
                continue;
            }
            if (c == '，') {
                raw.add(new Token(TokenType.COMMA, ",", 0));
                i++;
                continue;
            }
            if (c == '×' || c == '·') {
                raw.add(new Token(TokenType.STAR, "*", 0));
                i++;
                continue;
            }
            if (c == '÷') {
                raw.add(new Token(TokenType.SLASH, "/", 0));
                i++;
                continue;
            }
            if (c == '−' || c == '—') {
                raw.add(new Token(TokenType.MINUS, "-", 0));
                i++;
                continue;
            }
            if (c == 'π') {
                raw.add(new Token(TokenType.NUMBER, "pi", Math.PI));
                i++;
                continue;
            }
            if (c == 'θ') {
                raw.add(new Token(TokenType.VARIABLE, "t", 0));
                i++;
                continue;
            }

            if (Character.isDigit(c) || c == '.') {
                int start = i;
                boolean hasDot = (c == '.');
                i++;
                while (i < n) {
                    char ch = expr.charAt(i);
                    if (Character.isDigit(ch)) {
                        i++;
                    } else if (ch == '.' && !hasDot) {
                        hasDot = true;
                        i++;
                    } else if ((ch == 'e' || ch == 'E') && isScientificExponent(expr, i)) {
                        i++;
                        if (i < n && (expr.charAt(i) == '+' || expr.charAt(i) == '-')) {
                            i++;
                        }
                        while (i < n && Character.isDigit(expr.charAt(i))) {
                            i++;
                        }
                        break;
                    } else {
                        break;
                    }
                }
                String numStr = expr.substring(start, i);
                double val;
                try {
                    val = Double.parseDouble(numStr);
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("非法数字格式：" + numStr);
                }
                raw.add(new Token(TokenType.NUMBER, numStr, val));
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                int start = i;
                i++;
                while (i < n && (Character.isLetterOrDigit(expr.charAt(i)) || expr.charAt(i) == '_')) {
                    i++;
                }
                String ident = expr.substring(start, i).toLowerCase(Locale.ROOT);
                if ("pi".equals(ident)) {
                    raw.add(new Token(TokenType.NUMBER, ident, Math.PI));
                } else if ("e".equals(ident)) {
                    raw.add(new Token(TokenType.NUMBER, ident, Math.E));
                } else if ("x".equals(ident) || "y".equals(ident) || "t".equals(ident)) {
                    raw.add(new Token(TokenType.VARIABLE, ident, 0));
                } else if ("theta".equals(ident)) {
                    raw.add(new Token(TokenType.VARIABLE, "t", 0));
                } else if (isKnownFunction(ident) || functions.containsKey(ident)) {
                    raw.add(new Token(TokenType.FUNCTION, ident, 0));
                } else {
                    throw new IllegalArgumentException("未知的变量或函数名：" + ident);
                }
                continue;
            }

            switch (c) {
                case '+':
                    raw.add(new Token(TokenType.PLUS, "+", 0));
                    break;
                case '-':
                    raw.add(new Token(TokenType.MINUS, "-", 0));
                    break;
                case '*':
                    if (i + 1 < n && expr.charAt(i + 1) == '*') {
                        raw.add(new Token(TokenType.CARET, "**", 0));
                        i++;
                    } else {
                        raw.add(new Token(TokenType.STAR, "*", 0));
                    }
                    break;
                case '/':
                    raw.add(new Token(TokenType.SLASH, "/", 0));
                    break;
                case '%':
                    raw.add(new Token(TokenType.PERCENT, "%", 0));
                    break;
                case '^':
                    raw.add(new Token(TokenType.CARET, "^", 0));
                    break;
                case '(':
                    raw.add(new Token(TokenType.LPAREN, "(", 0));
                    break;
                case ')':
                    raw.add(new Token(TokenType.RPAREN, ")", 0));
                    break;
                case ',':
                    raw.add(new Token(TokenType.COMMA, ",", 0));
                    break;
                default:
                    throw new IllegalArgumentException("表达式中包含无法识别的字符：" + c);
            }
            i++;
        }

        if (raw.isEmpty()) {
            throw new IllegalArgumentException("函数表达式不能为空");
        }

        // 插入隐式乘法：例如 2x -> 2*x, (x+1)(x-1) -> (x+1)*(x-1), 2sin(x) -> 2*sin(x)
        List<Token> result = new ArrayList<Token>(raw.size() + 8);
        for (int idx = 0; idx < raw.size(); idx++) {
            Token curr = raw.get(idx);
            if (idx > 0) {
                Token prev = raw.get(idx - 1);
                if (canEndFactor(prev.type) && canStartFactor(curr.type)) {
                    result.add(new Token(TokenType.STAR, "*", 0));
                }
            }
            result.add(curr);
        }
        return result;
    }

    private static boolean isScientificExponent(String expr, int eIndex) {
        int next = eIndex + 1;
        if (next >= expr.length()) {
            return false;
        }
        char c = expr.charAt(next);
        if (Character.isDigit(c)) {
            return true;
        }
        if ((c == '+' || c == '-') && next + 1 < expr.length()
                && Character.isDigit(expr.charAt(next + 1))) {
            return true;
        }
        return false;
    }

    private static boolean canEndFactor(TokenType type) {
        return type == TokenType.NUMBER
                || type == TokenType.VARIABLE
                || type == TokenType.RPAREN;
    }

    private static boolean canStartFactor(TokenType type) {
        return type == TokenType.NUMBER
                || type == TokenType.VARIABLE
                || type == TokenType.FUNCTION
                || type == TokenType.LPAREN;
    }

    private static boolean isKnownFunction(String name) {
        return isUnaryFunction(name) || isBinaryFunction(name);
    }

    private static boolean isUnaryFunction(String name) {
        return "sin".equals(name) || "cos".equals(name) || "tan".equals(name)
                || "cot".equals(name) || "sec".equals(name) || "csc".equals(name)
                || "asin".equals(name) || "acos".equals(name) || "atan".equals(name)
                || "sinh".equals(name) || "cosh".equals(name) || "tanh".equals(name)
                || "exp".equals(name) || "ln".equals(name) || "log".equals(name)
                || "log10".equals(name) || "log2".equals(name)
                || "sqrt".equals(name) || "cbrt".equals(name)
                || "abs".equals(name) || "sign".equals(name) || "sgn".equals(name)
                || "floor".equals(name) || "ceil".equals(name) || "round".equals(name)
                || "sinc".equals(name);
    }

    private static boolean isBinaryFunction(String name) {
        return "root".equals(name) || "pow".equals(name) || "atan2".equals(name) || "hypot".equals(name)
                || "min".equals(name) || "max".equals(name);
    }

    // ------------------------------------------------------------------
    // 抽象语法树（AST）节点与递归下降语法分析
    // ------------------------------------------------------------------

    private interface Node {
        double eval(double x, double y, double t);
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int pos;

        final java.util.Map<String,MathExpression> functions;
        final boolean degrees;
        Parser(List<Token> tokens, java.util.Map<String,MathExpression> functions, boolean degrees) {
            this.functions=functions;
            this.degrees=degrees;
            this.tokens = tokens;
        }

        boolean hasMore() {
            return pos < tokens.size();
        }

        Token peek() {
            return tokens.get(pos);
        }

        Token consume() {
            return tokens.get(pos++);
        }

        boolean match(TokenType type) {
            if (hasMore() && peek().type == type) {
                pos++;
                return true;
            }
            return false;
        }

        Node parseExpression() {
            return parseAdditive();
        }

        private Node parseAdditive() {
            Node left = parseMultiplicative();
            while (hasMore()) {
                TokenType type = peek().type;
                if (type == TokenType.PLUS) {
                    consume();
                    final Node lhs = left;
                    final Node rhs = parseMultiplicative();
                    left = new Node() {
                        @Override
                        public double eval(double x, double y, double t) {
                            return lhs.eval(x, y, t) + rhs.eval(x, y, t);
                        }
                    };
                } else if (type == TokenType.MINUS) {
                    consume();
                    final Node lhs = left;
                    final Node rhs = parseMultiplicative();
                    left = new Node() {
                        @Override
                        public double eval(double x, double y, double t) {
                            return lhs.eval(x, y, t) - rhs.eval(x, y, t);
                        }
                    };
                } else {
                    break;
                }
            }
            return left;
        }

        private Node parseMultiplicative() {
            Node left = parseUnary();
            while (hasMore()) {
                TokenType type = peek().type;
                if (type == TokenType.STAR) {
                    consume();
                    final Node lhs = left;
                    final Node rhs = parseUnary();
                    left = new Node() {
                        @Override
                        public double eval(double x, double y, double t) {
                            return lhs.eval(x, y, t) * rhs.eval(x, y, t);
                        }
                    };
                } else if (type == TokenType.SLASH) {
                    consume();
                    final Node lhs = left;
                    final Node rhs = parseUnary();
                    left = new Node() {
                        @Override
                        public double eval(double x, double y, double t) {
                            double denom = rhs.eval(x, y, t);
                            if (denom == 0.0) {
                                return Double.NaN;
                            }
                            return lhs.eval(x, y, t) / denom;
                        }
                    };
                } else if (type == TokenType.PERCENT) {
                    consume();
                    final Node lhs = left;
                    final Node rhs = parseUnary();
                    left = new Node() {
                        @Override
                        public double eval(double x, double y, double t) {
                            double denom = rhs.eval(x, y, t);
                            if (denom == 0.0) {
                                return Double.NaN;
                            }
                            return lhs.eval(x, y, t) % denom;
                        }
                    };
                } else {
                    break;
                }
            }
            return left;
        }

        private Node parseUnary() {
            if (match(TokenType.PLUS)) {
                return parseUnary();
            }
            if (match(TokenType.MINUS)) {
                final Node operand = parseUnary();
                return new Node() {
                    @Override
                    public double eval(double x, double y, double t) {
                        return -operand.eval(x, y, t);
                    }
                };
            }
            return parsePower();
        }

        private Node parsePower() {
            final Node base = parsePrimary();
            if (match(TokenType.CARET)) {
                // 幂运算右结合，且允许指数带负号（例如 2^-x），同时 -x^2 在外层被解析为 -(x^2)
                final Node exponent = parseUnary();
                return new Node() {
                    @Override
                    public double eval(double x, double y, double t) {
                        return Math.pow(base.eval(x, y, t), exponent.eval(x, y, t));
                    }
                };
            }
            return base;
        }

        private Node parsePrimary() {
            if (!hasMore()) {
                throw new IllegalArgumentException("表达式不完整，缺少操作数");
            }
            Token token = consume();
            switch (token.type) {
                case NUMBER: {
                    final double val = token.numberValue;
                    return new Node() {
                        @Override
                        public double eval(double x, double y, double t) {
                            return val;
                        }
                    };
                }
                case VARIABLE: {
                    final String varName = token.text;
                    if ("x".equals(varName)) {
                        return new Node() {
                            @Override
                            public double eval(double x, double y, double t) {
                                return x;
                            }
                        };
                    } else if ("y".equals(varName)) {
                        return new Node() {
                            @Override
                            public double eval(double x, double y, double t) {
                                return y;
                            }
                        };
                    } else {
                        return new Node() {
                            @Override
                            public double eval(double x, double y, double t) {
                                return t;
                            }
                        };
                    }
                }
                case FUNCTION: {
                    final String func = token.text;
                    if (!match(TokenType.LPAREN)) {
                        throw new IllegalArgumentException("函数 " + func + " 后面缺少左括号 '('");
                    }
                    final Node arg1 = parseExpression();
                    if (match(TokenType.COMMA)) {
                        if (!isBinaryFunction(func)) {
                            throw new IllegalArgumentException("函数 " + func + " 只接受 1 个参数");
                        }
                        final Node arg2 = parseExpression();
                        if (!match(TokenType.RPAREN)) {
                            throw new IllegalArgumentException("函数 " + func + " 缺少右括号 ')'");
                        }
                        return buildBinaryFunction(func, arg1, arg2);
                    } else {
                        if (functions.containsKey(func)) {
                            if(!match(TokenType.RPAREN)) throw new IllegalArgumentException("缺少右括号");
                            MathExpression target=functions.get(func);
                            if(func.endsWith("_prime")) return (x,y,t)->{
                                double a=arg1.eval(x,y,t), h=1e-5*Math.max(1,Math.abs(a));
                                return (target.evaluate(a+h)-target.evaluate(a-h))/(2*h);
                            };
                            return (x,y,t)->target.evaluate(arg1.eval(x,y,t));
                        }
                        if (!isUnaryFunction(func)) {
                            throw new IllegalArgumentException("函数 " + func + " 需要 2 个参数");
                        }
                        if (!match(TokenType.RPAREN)) {
                            throw new IllegalArgumentException("函数 " + func + " 缺少右括号 ')'");
                        }
                        return buildUnaryFunction(func, arg1);
                    }
                }
                case LPAREN: {
                    Node inside = parseExpression();
                    if (!match(TokenType.RPAREN)) {
                        throw new IllegalArgumentException("括号不匹配，缺少右括号 ')'");
                    }
                    return inside;
                }
                default:
                    throw new IllegalArgumentException("意外的符号：" + token.text);
            }
        }

        private Node buildUnaryFunction(final String func, final Node arg) {
            return new Node() {
                @Override
                public double eval(double x, double y, double t) {
                    double v = arg.eval(x, y, t);
                    if (Double.isNaN(v)) {
                        return Double.NaN;
                    }
                    if(degrees && ("sin".equals(func)||"cos".equals(func)||"tan".equals(func)
                            ||"cot".equals(func)||"sec".equals(func)||"csc".equals(func))) v=Math.toRadians(v);
                    if ("sin".equals(func)) {
                        return Math.sin(v);
                    }
                    if ("cos".equals(func)) {
                        return Math.cos(v);
                    }
                    if ("tan".equals(func)) {
                        return Math.tan(v);
                    }
                    if ("cot".equals(func)) {
                        double s = Math.sin(v);
                        return Math.abs(s) < 1e-12 ? Double.NaN : Math.cos(v) / s;
                    }
                    if ("sec".equals(func)) {
                        double c = Math.cos(v);
                        return Math.abs(c) < 1e-12 ? Double.NaN : 1.0 / c;
                    }
                    if ("csc".equals(func)) {
                        double s = Math.sin(v);
                        return Math.abs(s) < 1e-12 ? Double.NaN : 1.0 / s;
                    }
                    if ("asin".equals(func)) {
                        return degrees ? Math.toDegrees(Math.asin(v)) : Math.asin(v);
                    }
                    if ("acos".equals(func)) {
                        return degrees ? Math.toDegrees(Math.acos(v)) : Math.acos(v);
                    }
                    if ("atan".equals(func)) {
                        return degrees ? Math.toDegrees(Math.atan(v)) : Math.atan(v);
                    }
                    if ("sinh".equals(func)) {
                        return Math.sinh(v);
                    }
                    if ("cosh".equals(func)) {
                        return Math.cosh(v);
                    }
                    if ("tanh".equals(func)) {
                        return Math.tanh(v);
                    }
                    if ("exp".equals(func)) {
                        return Math.exp(v);
                    }
                    if ("ln".equals(func) || "log".equals(func)) {
                        return v <= 0.0 ? Double.NaN : Math.log(v);
                    }
                    if ("log10".equals(func)) {
                        return v <= 0.0 ? Double.NaN : Math.log10(v);
                    }
                    if ("log2".equals(func)) {
                        return v <= 0.0 ? Double.NaN : Math.log(v) / Math.log(2.0);
                    }
                    if ("sqrt".equals(func)) {
                        return v < 0.0 ? Double.NaN : Math.sqrt(v);
                    }
                    if ("cbrt".equals(func)) {
                        return Math.cbrt(v);
                    }
                    if ("abs".equals(func)) {
                        return Math.abs(v);
                    }
                    if ("sign".equals(func) || "sgn".equals(func)) {
                        return Math.signum(v);
                    }
                    if ("floor".equals(func)) {
                        return Math.floor(v);
                    }
                    if ("ceil".equals(func)) {
                        return Math.ceil(v);
                    }
                    if ("round".equals(func)) {
                        return Math.rint(v);
                    }
                    if ("sinc".equals(func)) {
                        return Math.abs(v) < 1e-9 ? 1.0 : Math.sin(v) / v;
                    }
                    return Double.NaN;
                }
            };
        }

        private Node buildBinaryFunction(final String func, final Node a, final Node b) {
            return new Node() {
                @Override
                public double eval(double x, double y, double t) {
                    double u = a.eval(x, y, t);
                    double v = b.eval(x, y, t);
                    if (Double.isNaN(u) || Double.isNaN(v)) {
                        return Double.NaN;
                    }
                    if ("root".equals(func)) {
                        if(u==0)return Double.NaN;
                        if(v<0&&Math.abs(u%2)==1)return -Math.pow(-v,1/u);
                        return Math.pow(v,1/u);
                    }
                    if ("pow".equals(func)) {
                        return Math.pow(u, v);
                    }
                    if ("atan2".equals(func)) {
                        return degrees ? Math.toDegrees(Math.atan2(u, v)) : Math.atan2(u, v);
                    }
                    if ("hypot".equals(func)) {
                        return Math.hypot(u, v);
                    }
                    if ("min".equals(func)) {
                        return Math.min(u, v);
                    }
                    if ("max".equals(func)) {
                        return Math.max(u, v);
                    }
                    return Double.NaN;
                }
            };
        }
    }
}
