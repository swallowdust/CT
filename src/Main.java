import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.antlr.v4.runtime.misc.Interval;  // 添加Interval导入
import java.io.IOException;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("input path is required");
            return;
        }
        
        String source = args[0];
        CharStream input = CharStreams.fromFileName(source);
        
        // 词法分析
        SysYLexer sysYLexer = new SysYLexer(input);
        MyLexerErrorListener lexerErrorListener = new MyLexerErrorListener();
        sysYLexer.removeErrorListeners();
        sysYLexer.addErrorListener(lexerErrorListener);
        CommonTokenStream tokens = new CommonTokenStream(sysYLexer);
        
        // 语法分析
        SysYParser sysYParser = new SysYParser(tokens);
        MyParserErrorListener parserErrorListener = new MyParserErrorListener();
        sysYParser.removeErrorListeners();
        sysYParser.addErrorListener(parserErrorListener);
        ParseTree tree = sysYParser.compUnit(); // 从编译单元开始解析
        
        // 处理结果
        if (lexerErrorListener.hasError() || parserErrorListener.hasError()) {
            // 输出词法错误
            if (lexerErrorListener.hasError()) {
                lexerErrorListener.printLexerErrorInformation();
            }
            // 输出语法错误
            if (parserErrorListener.hasError()) {
                parserErrorListener.printParserErrorInformation();
            }
        } else {
            // 代码格式化输出
            CodeFormatter formatter = new CodeFormatter();
            formatter.visit(tree);
            System.out.println(formatter.getFormattedCode());
        }
    }
    
    // 词法错误监听器（Lab1已有）
    public static class MyLexerErrorListener extends BaseErrorListener {
        private boolean hasError = false;
        
        @Override
        public void syntaxError(Recognizer<?, ?> recognizer,
                                Object offendingSymbol,
                                int line,
                                int charPositionInLine,
                                String msg,
                                RecognitionException e) {
            hasError = true;
            String errorText = "";
            if (offendingSymbol instanceof Token) {
                errorText = ((Token)offendingSymbol).getText();
            } else if (e != null && e.getOffendingToken() != null) {
                errorText = e.getOffendingToken().getText();
            } else {
                Lexer lexer = (Lexer)recognizer;
                CharStream input = lexer.getInputStream();
                int start = input.index();
                int stop = start;
                errorText = input.getText(Interval.of(start, stop));
            }
            System.err.println("Error type A at Line " + line + ": Mysterious character \"" + errorText + "\".");
        }
        
        public boolean hasError() {
            return hasError;
        }
        
        public void printLexerErrorInformation() {
            // 错误信息已在syntaxError中输出
        }
    }
    
    // 语法错误监听器（Lab2新增）
    public static class MyParserErrorListener extends BaseErrorListener {
        private boolean hasError = false;
        
        @Override
        public void syntaxError(Recognizer<?, ?> recognizer,
                                Object offendingSymbol,
                                int line,
                                int charPositionInLine,
                                String msg,
                                RecognitionException e) {
            hasError = true;
            String errorText = "";
            if (offendingSymbol instanceof Token) {
                errorText = ((Token)offendingSymbol).getText();
            }
            System.out.println("Syntax error at line " + line + ":" + charPositionInLine + 
                              " - " + msg + " near '" + errorText + "'");
        }
        
        public boolean hasError() {
            return hasError;
        }
        
        public void printParserErrorInformation() {
            // 错误信息已在syntaxError中输出
        }
    }
    
    // 代码格式化访问器（Lab2新增） - 简化版本
    public static class CodeFormatter extends SysYParserBaseVisitor<Void> {
        private final StringBuilder formattedCode = new StringBuilder();
        private int indentLevel = 0;
        
        public String getFormattedCode() {
            return formattedCode.toString();
        }
        
        private void addIndent() {
            for (int i = 0; i < indentLevel; i++) {
                formattedCode.append("    ");
            }
        }
        
        private void addNewLine() {
            formattedCode.append("\n");
        }
        
        // 遍历语法树并添加基本格式化
        @Override
        public Void visitCompUnit(SysYParser.CompUnitContext ctx) {
            for (int i = 0; i < ctx.getChildCount() - 1; i++) { // 排除EOF
                ParseTree child = ctx.getChild(i);
                if (child != null) {
                    visit(child);
                    // 在声明/函数定义后添加换行
                    if (child instanceof SysYParser.DeclContext || 
                        child instanceof SysYParser.FuncDefContext) {
                        addNewLine();
                    }
                }
            }
            return null;
        }
        
        @Override
        public Void visitFuncDef(SysYParser.FuncDefContext ctx) {
            addIndent();
            if (ctx.funcType() != null) visit(ctx.funcType());
            formattedCode.append(" ");
            if (ctx.Ident() != null) formattedCode.append(ctx.Ident().getText());
            formattedCode.append("(");
            if (ctx.funcFParams() != null) visit(ctx.funcFParams());
            formattedCode.append(") ");
            if (ctx.block() != null) visit(ctx.block());
            return null;
        }
        
        @Override
        public Void visitBlock(SysYParser.BlockContext ctx) {
            formattedCode.append("{");
            addNewLine();
            indentLevel++;
            
            for (SysYParser.BlockItemContext item : ctx.blockItem()) {
                addIndent();
                visit(item);
                addNewLine();
            }
            
            indentLevel--;
            addIndent();
            formattedCode.append("}");
            return null;
        }
        
        @Override
        public Void visitDecl(SysYParser.DeclContext ctx) {
            if (ctx.constDecl() != null) {
                visit(ctx.constDecl());
            } else if (ctx.varDecl() != null) {
                visit(ctx.varDecl());
            }
            return null;
        }
        
        @Override
        public Void visitStmt(SysYParser.StmtContext ctx) {
            // 处理赋值语句
            if (ctx.getChildCount() >= 3 && 
                ctx.getChild(0) instanceof SysYParser.LValContext &&
                ctx.getChild(1) != null && "=".equals(ctx.getChild(1).getText())) {
                visit(ctx.getChild(0));
                formattedCode.append(" = ");
                visit(ctx.getChild(2));
                formattedCode.append(";");
            }
            // 处理if语句
            else if (ctx.getChildCount() >= 5 && "if".equals(ctx.getChild(0).getText())) {
                formattedCode.append("if (");
                visit(ctx.getChild(2));
                formattedCode.append(") ");
                visit(ctx.getChild(4));
                if (ctx.getChildCount() > 6 && "else".equals(ctx.getChild(5).getText())) {
                    formattedCode.append(" else ");
                    visit(ctx.getChild(6));
                }
            }
            // 处理while语句
            else if (ctx.getChildCount() >= 5 && "while".equals(ctx.getChild(0).getText())) {
                formattedCode.append("while (");
                visit(ctx.getChild(2));
                formattedCode.append(") ");
                visit(ctx.getChild(4));
            }
            // 处理return语句
            else if (ctx.getChildCount() >= 2 && "return".equals(ctx.getChild(0).getText())) {
                formattedCode.append("return");
                if (ctx.getChildCount() > 2) {
                    formattedCode.append(" ");
                    visit(ctx.getChild(1));
                }
                formattedCode.append(";");
            }
            // 其他语句
            else {
                for (int i = 0; i < ctx.getChildCount(); i++) {
                    visit(ctx.getChild(i));
                }
            }
            return null;
        }
        
        // 默认处理：直接输出文本
        @Override
        public Void visitTerminal(TerminalNode node) {
            String text = node.getText();
            if (!text.equals("<EOF>")) {
                formattedCode.append(text);
                // 在特定token后添加空格
                if (text.equals(";") || text.equals(",") || text.equals(")") || 
                    text.equals("]") || text.equals("}")) {
                    formattedCode.append(" ");
                } else if (text.equals("(") || text.equals("[") || text.equals("{")) {
                    // 左括号前已添加空格
                } else if (text.equals("=") || text.equals("+") || text.equals("-") || 
                           text.equals("*") || text.equals("/") || text.equals("%") ||
                           text.equals("<") || text.equals(">") || text.equals("<=") || 
                           text.equals(">=") || text.equals("==") || text.equals("!=") ||
                           text.equals("&&") || text.equals("||")) {
                    formattedCode.append(" ");
                }
            }
            return null;
        }
    }
}
