import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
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
    
    // 代码格式化访问器（Lab2新增）
    public static class CodeFormatter extends SysYParserBaseVisitor<Void> {
    	private final StringBuilder formattedCode = new StringBuilder();
    	private int indentLevel = 0;
    	private boolean newLinePending = false;
    	private boolean inBlock = false;
	
        public String getFormattedCode() {
            return formattedCode.toString();
            }
        
        private void addIndent() {
            formattedCode.append("    ".repeat(indentLevel));
        }
        
        private void addSpace() {
            formattedCode.append(" ");
        }
        
            private void addNewLine() {
            formattedCode.append("\n");
                newLinePending = true;
            }	
        
        private void handleNewLine() {
                if (newLinePending) {
                    addIndent();
                    newLinePending = false;
                }
            }

        @Override
        public Void visitCompUnit(SysYParser.CompUnitContext ctx) {
            boolean firstFunc = true;
            for (SysYParser.CompUnitItemContext item : ctx.compUnitItem()) {
                if (item.funcDef() != null && !firstFunc) {
                    addNewLine();
                }
                visit(item);
                firstFunc = false;
            }
            return null;
        }

        @Override
        public Void visitFuncDef(SysYParser.FuncDefContext ctx) {
            visit(ctx.funcType());
            addSpace();
            formattedCode.append(ctx.Ident().getText());
            formattedCode.append("(");
            if (ctx.funcFParams() != null) {
                visit(ctx.funcFParams());
            }
            formattedCode.append(") ");
            visit(ctx.block());
            addNewLine();
            return null;
        }

        @Override
        public Void visitBlock(SysYParser.BlockContext ctx) {
            boolean wasInBlock = inBlock;
            inBlock = true;
            
            if (!wasInBlock) {
                formattedCode.append("{");
                addNewLine();
                indentLevel++;
            } else {
                addNewLine();
                addIndent();
                formattedCode.append("{");
                addNewLine();
                indentLevel++;
            }
            
            for (SysYParser.BlockItemContext item : ctx.blockItem()) {
                handleNewLine();
                visit(item);
                addNewLine();
            }
            
            indentLevel--;
            handleNewLine();
            formattedCode.append("}");
            
            inBlock = wasInBlock;
            return null;
        }

        @Override
        public Void visitDecl(SysYParser.DeclContext ctx) {
            if (ctx.constDecl() != null) {
                visit(ctx.constDecl());
            } else {
                visit(ctx.varDecl());
            }
            return null;
        }

        @Override
        public Void visitConstDecl(SysYParser.ConstDeclContext ctx) {
            formattedCode.append("const ");
            visit(ctx.bType());
            addSpace();
            
            boolean first = true;
            for (SysYParser.ConstDefContext def : ctx.constDef()) {
                if (!first) {
                    formattedCode.append(", ");
                }
                visit(def);
                first = false;
            }
            
            formattedCode.append(";");
            return null;
        }

        @Override
        public Void visitVarDecl(SysYParser.VarDeclContext ctx) {
            visit(ctx.bType());
            addSpace();
            
            boolean first = true;
            for (SysYParser.VarDefContext def : ctx.varDef()) {
                if (!first) {
                    formattedCode.append(", ");
                }
                visit(def);
                first = false;
            }
            
            formattedCode.append(";");
            return null;
        }

        @Override
        public Void visitConstDef(SysYParser.ConstDefContext ctx) {
            formattedCode.append(ctx.Ident().getText());
            
            for (SysYParser.ConstExpContext exp : ctx.constExp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
            }
            
            formattedCode.append(" = ");
            visit(ctx.constInitVal());
            return null;
        }

        @Override
        public Void visitVarDef(SysYParser.VarDefContext ctx) {
            formattedCode.append(ctx.Ident().getText());
            
            for (SysYParser.ConstExpContext exp : ctx.constExp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
            }
            
            if (ctx.initVal() != null) {
                formattedCode.append(" = ");
                visit(ctx.initVal());
            }
            return null;
        }

        @Override
        public Void visitConstInitVal(SysYParser.ConstInitValContext ctx) {
            if (ctx.constExp() != null) {
                visit(ctx.constExp());
            } else {
                formattedCode.append("{");
                boolean first = true;
                for (SysYParser.ConstInitValContext val : ctx.constInitVal()) {
                    if (!first) {
                        formattedCode.append(", ");
                    }
                    visit(val);
                    first = false;
                }
                formattedCode.append("}");
            }
            return null;
        }

        @Override
        public Void visitInitVal(SysYParser.InitValContext ctx) {
            if (ctx.exp() != null) {
                visit(ctx.exp());
            } else {
                formattedCode.append("{");
                boolean first = true;
                for (SysYParser.InitValContext val : ctx.initVal()) {
                    if (!first) {
                        formattedCode.append(", ");
                    }
                    visit(val);
                    first = false;
                }
                formattedCode.append("}");
            }
            return null;
        }

        @Override
        public Void visitStmt(SysYParser.StmtContext ctx) {
            if (ctx.assignStmt() != null) {
                visit(ctx.assignStmt());
                formattedCode.append(";");
            } else if (ctx.expStmt() != null) {
                if (ctx.expStmt().exp() != null) {
                    visit(ctx.expStmt().exp());
                }
                formattedCode.append(";");
            } else if (ctx.blockStmt() != null) {
                visit(ctx.blockStmt().block());
            } else if (ctx.ifStmt() != null) {
                formattedCode.append("if (");
                visit(ctx.ifStmt().cond());
                formattedCode.append(") ");
                
                boolean needsIndent = !(ctx.ifStmt().stmt(0).blockStmt() != null);
                if (needsIndent) indentLevel++;
                visit(ctx.ifStmt().stmt(0));
                if (needsIndent) indentLevel--;
                
                if (ctx.ifStmt().ELSE() != null) {
                    addNewLine();
                    handleNewLine();
                    formattedCode.append("else ");
                    
                    needsIndent = !(ctx.ifStmt().stmt(1).blockStmt() != null);
                    if (needsIndent) indentLevel++;
                    visit(ctx.ifStmt().stmt(1));
                    if (needsIndent) indentLevel--;
                }
            } else if (ctx.whileStmt() != null) {
                formattedCode.append("while (");
                visit(ctx.whileStmt().cond());
                formattedCode.append(") ");
                
                boolean needsIndent = !(ctx.whileStmt().stmt().blockStmt() != null);
                if (needsIndent) indentLevel++;
                visit(ctx.whileStmt().stmt());
                if (needsIndent) indentLevel--;
            } else if (ctx.breakStmt() != null) {
                formattedCode.append("break;");
            } else if (ctx.continueStmt() != null) {
                formattedCode.append("continue;");
            } else if (ctx.returnStmt() != null) {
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
        public Void visitLVal(SysYParser.LValContext ctx) {
            formattedCode.append(ctx.Ident().getText());
            for (SysYParser.ExpContext exp : ctx.exp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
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
            } else {
                formattedCode.append(ctx.Number().getText());
            }
            return null;
        }

        @Override
        public Void visitUnaryExp(SysYParser.UnaryExpContext ctx) {
            if (ctx.unaryOp() != null) {
                formattedCode.append(ctx.unaryOp().getText());
                visit(ctx.unaryExp());
            } else if (ctx.Ident() != null) {
                formattedCode.append(ctx.Ident().getText());
                formattedCode.append("(");
                if (ctx.funcRParams() != null) {
                    visit(ctx.funcRParams());
                }
                formattedCode.append(")");
            } else {
                visit(ctx.primaryExp());
            }
            return null;
        }

        @Override
        public Void visitUnaryOp(SysYParser.UnaryOpContext ctx) {
            formattedCode.append(ctx.getText());
            return null;
        }

        @Override
        public Void visitFuncRParams(SysYParser.FuncRParamsContext ctx) {
            boolean first = true;
            for (SysYParser.ExpContext exp : ctx.exp()) {
                if (!first) {
                    formattedCode.append(", ");
                }
                visit(exp);
                first = false;
            }
            return null;
        }

        @Override
        public Void visitMulExp(SysYParser.MulExpContext ctx) {
            if (ctx.mulExp() != null) {
                visit(ctx.mulExp());
                formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
                visit(ctx.unaryExp());
            } else {
                visit(ctx.unaryExp());
            }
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
        public Void visitRelExp(SysYParser.RelExpContext ctx) {
            if (ctx.relExp() != null) {
                visit(ctx.relExp());
                formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
                visit(ctx.addExp());
            } else {
                visit(ctx.addExp());
            }
            return null;
        }

        @Override
        public Void visitEqExp(SysYParser.EqExpContext ctx) {
            if (ctx.eqExp() != null) {
                visit(ctx.eqExp());
                formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
                visit(ctx.relExp());
            } else {
                visit(ctx.relExp());
            }
            return null;
        }

        @Override
        public Void visitLAndExp(SysYParser.LAndExpContext ctx) {
            if (ctx.lAndExp() != null) {
                visit(ctx.lAndExp());
                formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
                visit(ctx.eqExp());
            } else {
                visit(ctx.eqExp());
            }
            return null;
        }

        @Override
        public Void visitLOrExp(SysYParser.LOrExpContext ctx) {
            if (ctx.lOrExp() != null) {
                visit(ctx.lOrExp());
                formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
                visit(ctx.lAndExp());
            } else {
                visit(ctx.lAndExp());
            }
            return null;
        }

        @Override
        public Void visitConstExp(SysYParser.ConstExpContext ctx) {
            visit(ctx.addExp());
            return null;
        }

        @Override
        public Void visitCond(SysYParser.CondContext ctx) {
            visit(ctx.lOrExp());
            return null;
        }

        @Override
        public Void visitExp(SysYParser.ExpContext ctx) {
            visit(ctx.addExp());
            return null;
        }

        @Override
        public Void visitBType(SysYParser.BTypeContext ctx) {
            formattedCode.append("int");
            return null;
        }

        @Override
        public Void visitFuncType(SysYParser.FuncTypeContext ctx) {
            if (ctx.VOID() != null) {
                formattedCode.append("void");
            } else {
                formattedCode.append("int");
            }
            return null;
        }

        @Override
        public Void visitFuncFParams(SysYParser.FuncFParamsContext ctx) {
            boolean first = true;
            for (SysYParser.FuncFParamContext param : ctx.funcFParam()) {
                if (!first) {
                    formattedCode.append(", ");
                }
                visit(param);
                first = false;
            }
            return null;
        }

        @Override
        public Void visitFuncFParam(SysYParser.FuncFParamContext ctx) {
            visit(ctx.bType());
            addSpace();
            formattedCode.append(ctx.Ident().getText());
            
            if (ctx.L_BRACKT() != null) {
                formattedCode.append("[]");
                for (SysYParser.ExpContext exp : ctx.exp()) {
                    formattedCode.append("[");
                    visit(exp);
                    formattedCode.append("]");
                }
            }
            return null;
        }
    }
}
