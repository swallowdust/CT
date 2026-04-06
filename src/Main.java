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
	    // 输出函数类型
	    if (ctx.funcType() != null) {
		visit(ctx.funcType());
		formattedCode.append(" ");
	    }
	    // 输出函数名
	    if (ctx.IDENT() != null) {
		formattedCode.append(ctx.IDENT().getText());
	    }
	    formattedCode.append("(");
	    // 处理函数形参
	    if (ctx.funcFParams() != null) {
		visit(ctx.funcFParams());
	    }
	    formattedCode.append(") ");
	    // 访问函数体
	    visit(ctx.block());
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
	public Void visitConstDecl(SysYParser.ConstDeclContext ctx) {
	    formattedCode.append("const ");
	    visit(ctx.bType()); // 输出类型（如"int"）
	    formattedCode.append(" ");
	    
	    boolean first = true;
	    for (SysYParser.ConstDefContext constDef : ctx.constDef()) {
		if (!first) {
		    formattedCode.append(", ");
		}
		visit(constDef); // 处理每个常量定义
		first = false;
	    }
	    formattedCode.append(";");
	    return null;
	}
        @Override
	public Void visitConstDef(SysYParser.ConstDefContext ctx) {
	    formattedCode.append(ctx.IDENT().getText());
	    
	    // 处理数组维度
	    for (SysYParser.ConstExpContext exp : ctx.constExp()) {
		formattedCode.append("[");
		visit(exp);
		formattedCode.append("]");
	    }
	    
	    formattedCode.append(" = ");
	    visit(ctx.constInitVal()); // 处理常量初始值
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
        // 处理无初始化的变量定义
        @Override
        public Void visitVarDefNoInit(SysYParser.VarDefNoInitContext ctx) {
            formattedCode.append(ctx.IDENT().getText());
            for (SysYParser.ConstExpContext exp : ctx.constExp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
            }
            return null;
        }
        
        // 处理有初始化的变量定义
        @Override
        public Void visitVarDefInit(SysYParser.VarDefInitContext ctx) {
            formattedCode.append(ctx.IDENT().getText());
            for (SysYParser.ConstExpContext exp : ctx.constExp()) {
                formattedCode.append("[");
                visit(exp);
                formattedCode.append("]");
            }
            formattedCode.append(" = ");
            visit(ctx.initVal());
            return null;
        }
        
        // 处理赋值语句
        @Override
        public Void visitAssignStmt(SysYParser.AssignStmtContext ctx) {
            visit(ctx.lVal());
            formattedCode.append(" = ");
            visit(ctx.exp());
            formattedCode.append(";");
            return null;
        }
        
        // 处理表达式语句
        @Override
        public Void visitExpStmt(SysYParser.ExpStmtContext ctx) {
            if (ctx.exp() != null) {
                visit(ctx.exp());
            }
            formattedCode.append(";");
            return null;
        }
        
        // 处理块语句
        @Override
        public Void visitBlockStmt(SysYParser.BlockStmtContext ctx) {
            visit(ctx.block());
            return null;
        }
        
        // 处理if语句
        @Override
        public Void visitIfStmt(SysYParser.IfStmtContext ctx) {
            formattedCode.append("if (");
            visit(ctx.cond());
            formattedCode.append(")");
            
            // 处理if分支
            addNewLine();
            indentLevel++;
            addIndent();
            visit(ctx.stmt(0));
            indentLevel--;
            
            // 处理else分支
            if (ctx.ELSE() != null) {
                addNewLine();
                addIndent();
                formattedCode.append("else");
                addNewLine();
                indentLevel++;
                addIndent();
                visit(ctx.stmt(1));
                indentLevel--;
            }
            return null;
        }
        
        // 处理while语句
        @Override
        public Void visitWhileStmt(SysYParser.WhileStmtContext ctx) {
            formattedCode.append("while (");
            visit(ctx.cond());
            formattedCode.append(")");
            
            // 处理循环体
            addNewLine();
            indentLevel++;
            addIndent();
            visit(ctx.stmt());
            indentLevel--;
            return null;
        }
        
        // 处理break语句
        @Override
        public Void visitBreakStmt(SysYParser.BreakStmtContext ctx) {
            formattedCode.append("break;");
            return null;
        }
        
        // 处理continue语句
        @Override
        public Void visitContinueStmt(SysYParser.ContinueStmtContext ctx) {
            formattedCode.append("continue;");
            return null;
        }
        
        // 处理return语句
        @Override
        public Void visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
            formattedCode.append("return");
            if (ctx.exp() != null) {
                formattedCode.append(" ");
                visit(ctx.exp());
            }
            formattedCode.append(";");
            return null;
        }
        
        @Override
        public Void visitExp(SysYParser.ExpContext ctx) {
            visit(ctx.addExp());
            return null;
        }
        
        // 处理加法表达式
        @Override
        public Void visitAddExpr(SysYParser.AddExprContext ctx) {
            visit(ctx.addExp());
            formattedCode.append(" ").append(ctx.getChild(1).getText()).append(" ");
            visit(ctx.mulExp());
            return null;
        }
        
        // 处理乘法到加法的转换
        @Override
        public Void visitMulToAdd(SysYParser.MulToAddContext ctx) {
            visit(ctx.mulExp());
            return null;
        }
        
        @Override
        public Void visitMulExpr(SysYParser.MulExprContext ctx) {
            visit(ctx.mulExp());
            if (ctx.MUL() != null) {
                formattedCode.append(" * ");
            } else if (ctx.DIV() != null) {
                formattedCode.append(" / ");
            } else if (ctx.MOD() != null) {
                formattedCode.append(" % ");
            }
            visit(ctx.unaryExp());
            return null;
        }
        
        @Override
        public Void visitLAndExpr(SysYParser.LAndExprContext ctx) {
            visit(ctx.lAndExp());
            formattedCode.append(" && ");
            visit(ctx.eqExp());
            return null;
        }
        
        @Override
        public Void visitLOrExpr(SysYParser.LOrExprContext ctx) {
            visit(ctx.lOrExp());
            formattedCode.append(" || ");
            visit(ctx.lAndExp());
            return null;
        }
        
        @Override
        public Void visitRelExpr(SysYParser.RelExprContext ctx) {
            visit(ctx.relExp());
            if (ctx.LT() != null) {
                formattedCode.append(" < ");
            } else if (ctx.GT() != null) {
                formattedCode.append(" > ");
            } else if (ctx.LE() != null) {
                formattedCode.append(" <= ");
            } else if (ctx.GE() != null) {
                formattedCode.append(" >= ");
            }
            visit(ctx.addExp());
            return null;
        }
        
        @Override
        public Void visitEqExpr(SysYParser.EqExprContext ctx) {
            visit(ctx.eqExp());
            if (ctx.EQ() != null) {
                formattedCode.append(" == ");
            } else if (ctx.NEQ() != null) {
                formattedCode.append(" != ");
            }
            visit(ctx.relExp());
            return null;
        }
        
        @Override
        public Void visitUnaryExpr(SysYParser.UnaryExprContext ctx) {
            if (ctx.unaryOp() != null) {
                formattedCode.append(ctx.unaryOp().getText());
            }
            visit(ctx.unaryExp());
            return null;
        }
        
        
        // 处理函数调用
	@Override
	public Void visitFuncCall(SysYParser.FuncCallContext ctx) {
	    formattedCode.append(ctx.IDENT().getText());
	    formattedCode.append("(");
	    if (ctx.funcRParams() != null) {
		visit(ctx.funcRParams());
	    }
	    formattedCode.append(")");
	    return null;
	}
        // 处理基本表达式
        @Override
        public Void visitPrimaryExpr(SysYParser.PrimaryExprContext ctx) {
            visit(ctx.primaryExp());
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
        
        @Override
	public Void visitBType(SysYParser.BTypeContext ctx) {
	    // 直接输出"int"关键字
	    formattedCode.append("int");
	    return null;
	}
	
	@Override
	public Void visitFuncFParam(SysYParser.FuncFParamContext ctx) {
	    // 输出类型
	    visit(ctx.bType());
	    formattedCode.append(" ");
	    // 输出参数名
	    formattedCode.append(ctx.IDENT().getText());
	    
	    // 检查是否是数组参数
	    if (ctx.getChildCount() > 2) {
		// 处理数组维度
		// 第一维是空维度（[]）
		formattedCode.append("[]");
		
		// 处理后续维度（如果有）
		for (SysYParser.ExpContext exp : ctx.exp()) {
		    formattedCode.append("[");
		    visit(exp);
		    formattedCode.append("]");
		}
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
	public Void visitFuncType(SysYParser.FuncTypeContext ctx) {
	    if (ctx.VOID() != null) {
		formattedCode.append("void");
	    } else if (ctx.INT() != null) {
		formattedCode.append("int");
	    }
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
    }
}
