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
            System.err.println("Error type B at Line " + line + ":Mysterious character \"" + 		errorText + "\".");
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
            System.err.println("Error type B at Line " + line + ":Mysterious character \"" + 		errorText + "\".");
        }
        
        public boolean hasError() {
            return hasError;
        }
        
        public void printParserErrorInformation() {
            // 错误信息已在syntaxError中输出
        }
    }
    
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
            // 直接输出函数类型文本
            if (ctx.funcType() != null) {
                formattedCode.append(ctx.funcType().getText()).append(" ");
            }
            if (ctx.IDENT() != null) {
                formattedCode.append(ctx.IDENT().getText());
            }
            formattedCode.append("(");
            if (ctx.funcFParams() != null) {
                visit(ctx.funcFParams());
            }
            formattedCode.append(") ");
            visit(ctx.block()); // 访问函数体
            return null;
        }
        
        @Override
        public Void visitBlock(SysYParser.BlockContext ctx) {
            formattedCode.append("{");
            addNewLine();
            indentLevel++;
            
            for (SysYParser.BlockItemContext item : ctx.blockItem()) {
                addIndent();
                visit(item); // 递归访问块内项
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
        public Void visitVarDecl(SysYParser.VarDeclContext ctx) {
            visit(ctx.bType());
            formattedCode.append(" ");
            
            boolean first = true;
            for (SysYParser.VarDefContext varDef : ctx.varDef()) {
                if (!first) {
                    formattedCode.append(", ");
                }
                visit(varDef);
                first = false;
            }
            formattedCode.append(";");
            return null;
        }
        
        @Override
        public Void visitVarDef(SysYParser.VarDefContext ctx) {
            formattedCode.append(ctx.IDENT().getText());
            
            // 处理数组维度
            for (SysYParser.ConstExpContext exp : ctx.constExp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
            }
            
            // 处理初始化
            if (ctx.ASSIGN() != null) {
                formattedCode.append(" = ");
                visit(ctx.initVal());
            }
            return null;
        }
        
        @Override
        public Void visitStmt(SysYParser.StmtContext ctx) {
            // 处理赋值语句
            if (ctx.assignStmt() != null) {
                visit(ctx.assignStmt());
                formattedCode.append(";");
            }
            // 处理表达式语句
            else if (ctx.expStmt() != null) {
                if (ctx.expStmt().exp() != null) {
                    visit(ctx.expStmt().exp());
                }
                formattedCode.append(";");
            }
            // 处理块语句
            else if (ctx.blockStmt() != null) {
                visit(ctx.blockStmt().block());
            }
            // 处理if语句
            else if (ctx.ifStmt() != null) {
                formattedCode.append("if (");
                visit(ctx.ifStmt().cond());
                formattedCode.append(") ");
                visit(ctx.ifStmt().stmt(0));
                if (ctx.ifStmt().ELSE() != null) {
                    formattedCode.append(" else ");
                    visit(ctx.ifStmt().stmt(1));
                }
            }
            // 处理while语句
            else if (ctx.whileStmt() != null) {
                formattedCode.append("while (");
                visit(ctx.whileStmt().cond());
                formattedCode.append(") ");
                visit(ctx.whileStmt().stmt());
            }
            // 处理break语句
            else if (ctx.breakStmt() != null) {
                formattedCode.append("break;");
            }
            // 处理continue语句
            else if (ctx.continueStmt() != null) {
                formattedCode.append("continue;");
            }
            // 处理return语句
            else if (ctx.returnStmt() != null) {
                formattedCode.append("return");
                if (ctx.returnStmt().exp() != null) {
                    formattedCode.append(" ");
                    visit(ctx.returnStmt().exp());
                }
                formattedCode.append(";");
            }
            return null;
        }
        
        @Override
        public Void visitExp(SysYParser.ExpContext ctx) {
            visit(ctx.addExp());
            return null;
        }
        
        @Override
        public Void visitAddExp(SysYParser.AddExpContext ctx) {
            if (ctx.addExp() != null) {
                visit(ctx.addExp());
                formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
                visit(ctx.mulExp());
            } else {
                visit(ctx.mulExp());
            }
            return null;
        }
        
        @Override
        public Void visitUnaryExp(SysYParser.UnaryExpContext ctx) {
            if (ctx.unaryOp() != null) {
                formattedCode.append(ctx.unaryOp().getText());
                visit(ctx.unaryExp());
            } else {
                visit(ctx.primaryExp());
            }
            return null;
        }
        
        @Override
        public Void visitPrimaryExp(SysYParser.PrimaryExpContext ctx) {
            if (ctx.exp() != null) {
                formattedCode.append("(");
                visit(ctx.exp());
                formattedCode.append(")");
            } else if (ctx.lVal() != null) {
                visit(ctx.lVal());
            } else if (ctx.INT_CONST() != null) {
                formattedCode.append(ctx.INT_CONST().getText());
            }
            return null;
        }
        
        @Override
        public Void visitLVal(SysYParser.LValContext ctx) {
            formattedCode.append(ctx.IDENT().getText());
            for (SysYParser.ExpContext exp : ctx.exp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
            }
            return null;
        }
    }
}
