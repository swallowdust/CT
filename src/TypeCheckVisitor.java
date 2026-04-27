import org.antlr.v4.runtime.tree.*;
import org.antlr.v4.runtime.Token;
import java.util.*;

public class TypeCheckVisitor extends SysYParserBaseVisitor<Type> {
    private SymbolTable symbolTable = new SymbolTable();
    private ErrorReporter errorReporter = new ErrorReporter();
    private Stack<Type> currentFunctionReturnType = new Stack<>();
    private boolean inLoop = false;
    
    // 错误类型常量
    private static final int UNDEF_VAR = 1;
    private static final int UNDEF_FUNC = 2;
    private static final int REDEF_VAR = 3;
    private static final int REDEF_FUNC = 4;
    private static final int ASSIGN_MISMATCH = 5;
    private static final int OP_MISMATCH = 6;
    private static final int RETURN_MISMATCH = 7;
    private static final int FUNC_PARAMS_MISMATCH = 8;
    private static final int NOT_ARRAY = 9;
    private static final int NOT_FUNCTION = 10;
    private static final int INVALID_LVAL = 11;
    
    public ErrorReporter getErrorReporter() {
        return errorReporter;
    }
    
    // 编译单元
    @Override
    public Type visitCompUnit(SysYParser.CompUnitContext ctx) {
        // 先处理所有声明和函数定义
        for (ParseTree child : ctx.children) {
            if (child instanceof SysYParser.DeclContext ||
                child instanceof SysYParser.FuncDefContext) {
                visit(child);
            }
        }
        return null;
    }
    
    // 函数定义
    @Override
    public Type visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        int line = ctx.IDENT().getSymbol().getLine();
        
        // 获取返回类型
        Type returnType = ctx.funcType().VOID() != null ? 
            new VoidType() : new IntType();
        
        // 检查是否重复定义
        Type existing = symbolTable.lookup(funcName);
        if (existing != null) {
            if (existing.isFunction()) {
                errorReporter.reportError(REDEF_FUNC, line, 
                    "Redefined function: " + funcName);
            } else {
                errorReporter.reportError(REDEF_VAR, line,
                    "Redefined variable: " + funcName);
            }
            return null;
        }
        
        // 处理参数
        List<Type> paramTypes = new ArrayList<>();
        if (ctx.funcFParams() != null) {
            for (SysYParser.FuncFParamContext param : ctx.funcFParams().funcFParam()) {
                Type paramType = processFuncParam(param);
                paramTypes.add(paramType);
            }
        }
        
        // 添加到符号表
        symbolTable.addSymbol(funcName, new FunctionType(returnType, paramTypes));
        
        // 进入函数作用域
        symbolTable.enterScope();
        currentFunctionReturnType.push(returnType);
        
        // 将参数添加到当前作用域
        if (ctx.funcFParams() != null) {
            List<SysYParser.FuncFParamContext> params = ctx.funcFParams().funcFParam();
            for (int i = 0; i < params.size(); i++) {
                SysYParser.FuncFParamContext param = params.get(i);
                String paramName = param.IDENT().getText();
                Type paramType = paramTypes.get(i);
                
                if (!symbolTable.addSymbol(paramName, paramType)) {
                    errorReporter.reportError(REDEF_VAR, 
                        param.IDENT().getSymbol().getLine(),
                        "Redefined parameter: " + paramName);
                }
            }
        }
        
        // 处理函数体
        visit(ctx.block());
        
        // 退出函数作用域
        symbolTable.exitScope();
        currentFunctionReturnType.pop();
        
        return null;
    }
    
    private Type processFuncParam(SysYParser.FuncFParamContext ctx) {
        if (ctx.getChildCount() == 2) { // bType IDENT
            return new IntType();
        } else {
            // 数组参数
            List<Integer> dims = new ArrayList<>();
            // 第一对括号为空
            dims.add(0);
            
            // 处理后续维度（exp列表）
            for (int i = 4; i < ctx.getChildCount(); i += 3) { // 跳过L_BRACKET, R_BRACKET
                if (ctx.getChild(i) instanceof SysYParser.ExpContext) {
                    SysYParser.ExpContext exp = (SysYParser.ExpContext) ctx.getChild(i);
                    // 尝试计算表达式值
                    try {
                        dims.add(evaluateConstExp(exp));
                    } catch (Exception e) {
                        // 报告错误
                        errorReporter.reportError(OP_MISMATCH, exp.getStart().getLine(), 
                            "Constant expression expected");
                        dims.add(0);
                    }
                }
            }
            return new ArrayType(new IntType(), dims);
        }
    }
    
    // 变量声明
    @Override
    public Type visitVarDecl(SysYParser.VarDeclContext ctx) {
        for (SysYParser.VarDefContext varDef : ctx.varDef()) {
            processVarDef(varDef);
        }
        return null;
    }
    
    // 常量声明
    @Override
    public Type visitConstDecl(SysYParser.ConstDeclContext ctx) {
        for (SysYParser.ConstDefContext constDef : ctx.constDef()) {
            processConstDef(constDef);
        }
        return null;
    }
    
    private void processVarDef(SysYParser.VarDefContext ctx) {
        // 获取变量名和行号
        String varName = "";
        int line = 1;
        
        // 根据上下文类型获取IDENT
        if (ctx instanceof SysYParser.VarDefNoInitContext) {
            varName = ((SysYParser.VarDefNoInitContext)ctx).IDENT().getText();
            line = ((SysYParser.VarDefNoInitContext)ctx).IDENT().getSymbol().getLine();
        } else if (ctx instanceof SysYParser.VarDefInitContext) {
            varName = ((SysYParser.VarDefInitContext)ctx).IDENT().getText();
            line = ((SysYParser.VarDefInitContext)ctx).IDENT().getSymbol().getLine();
        }
        
        // 确定变量类型
        Type varType = new IntType();
        List<SysYParser.ConstExpContext> constExps = new ArrayList<>();
        
        // 收集所有constExp
        for (int i = 0; i < ctx.getChildCount(); i++) {
            ParseTree child = ctx.getChild(i);
            if (child instanceof SysYParser.ConstExpContext) {
                constExps.add((SysYParser.ConstExpContext) child);
            }
        }
        
        if (!constExps.isEmpty()) {
            List<Integer> dims = new ArrayList<>();
            for (SysYParser.ConstExpContext exp : constExps) {
                dims.add(evaluateConstExp(exp));
            }
            varType = new ArrayType(new IntType(), dims);
        }
        
        // 检查重复定义
        if (symbolTable.isInCurrentScope(varName)) {
            errorReporter.reportError(REDEF_VAR, line,
                "Redefined variable: " + varName);
            return;
        }
        
        // 添加到符号表
        symbolTable.addSymbol(varName, varType);
        
        // 检查初始化（仅对有初始化的变量）
        if (ctx instanceof SysYParser.VarDefInitContext) {
            SysYParser.VarDefInitContext initCtx = (SysYParser.VarDefInitContext) ctx;
            Type initType = visitInitVal(initCtx.initVal());
            
            if (!typesMatch(varType, initType)) {
                errorReporter.reportError(ASSIGN_MISMATCH, line,
                    "Type mismatched for assignment");
            }
        }
    }
    
    private void processConstDef(SysYParser.ConstDefContext ctx) {
        String varName = ctx.IDENT().getText();
        int line = ctx.IDENT().getSymbol().getLine();
        
        // 确定常量类型
        Type constType = new IntType();
        if (ctx.constExp() != null && !ctx.constExp().isEmpty()) {
            List<Integer> dims = new ArrayList<>();
            for (SysYParser.ConstExpContext exp : ctx.constExp()) {
                dims.add(evaluateConstExp(exp));
            }
            constType = new ArrayType(new IntType(), dims);
        }
        
        // 检查重复定义
        if (symbolTable.isInCurrentScope(varName)) {
            errorReporter.reportError(REDEF_VAR, line,
                "Redefined constant: " + varName);
            return;
        }
        
        // 添加到符号表
        symbolTable.addSymbol(varName, constType);
        
        // 检查初始化
        Type initType = visitConstInitVal(ctx.constInitVal());
        if (!typesMatch(constType, initType)) {
            errorReporter.reportError(ASSIGN_MISMATCH, line,
                "Type mismatched for constant initialization");
        }
    }
    
    // 语句块
    @Override
    public Type visitBlock(SysYParser.BlockContext ctx) {
        symbolTable.enterScope();
        for (SysYParser.BlockItemContext item : ctx.blockItem()) {
            visit(item);
        }
        symbolTable.exitScope();
        return null;
    }
    
    // 左值
    @Override
    public Type visitLVal(SysYParser.LValContext ctx) {
        String ident = ctx.IDENT().getText();
        int line = ctx.IDENT().getSymbol().getLine();
        
        Type type = symbolTable.lookup(ident);
        if (type == null) {
            errorReporter.reportError(UNDEF_VAR, line,
                "Undefined variable: " + ident);
            return new IntType(); // 返回默认类型继续检查
        }
        
        // 检查数组访问
        if (ctx.exp() != null && !ctx.exp().isEmpty()) {
            if (!type.isArray()) {
                errorReporter.reportError(NOT_ARRAY, line,
                    "Not an array: " + ident);
                return new IntType();
            }
            
            ArrayType arrayType = (ArrayType) type;
            int dimensions = ctx.exp().size();
            if (dimensions > arrayType.getDimensions().size()) {
                errorReporter.reportError(NOT_ARRAY, line,
                    "Too many dimensions for array: " + ident);
                return new IntType();
            }
            
            // 检查每个索引表达式是否为int
            for (SysYParser.ExpContext exp : ctx.exp()) {
                Type indexType = visit(exp);
                if (!indexType.isInt()) {
                    errorReporter.reportError(OP_MISMATCH, exp.getStart().getLine(),
                        "Array index must be integer");
                }
            }
            
            return arrayType.getSubArrayType(dimensions);
        }
        
        return type;
    }
    
    // 函数调用
    @Override
    public Type visitFuncCall(SysYParser.FuncCallContext ctx) {
        String funcName = ctx.IDENT().getText();
        int line = ctx.IDENT().getSymbol().getLine();
        
        Type type = symbolTable.lookup(funcName);
        if (type == null) {
            errorReporter.reportError(UNDEF_FUNC, line,
                "Undefined function: " + funcName);
            return new IntType();
        }
        
        if (!type.isFunction()) {
            errorReporter.reportError(NOT_FUNCTION, line,
                "Not a function: " + funcName);
            return new IntType();
        }
        
        FunctionType funcType = (FunctionType) type;
        List<Type> paramTypes = funcType.getParamTypes();
        
        // 检查参数
        List<Type> argTypes = new ArrayList<>();
        if (ctx.funcRParams() != null) {
            for (SysYParser.ExpContext exp : ctx.funcRParams().exp()) {
                argTypes.add(visit(exp));
            }
        }
        
        // 检查参数个数
        if (paramTypes.size() != argTypes.size()) {
            errorReporter.reportError(FUNC_PARAMS_MISMATCH, line,
                "Argument count mismatch for function: " + funcName);
            return funcType.getReturnType();
        }
        
        // 检查参数类型
        for (int i = 0; i < paramTypes.size(); i++) {
            if (!typesMatch(paramTypes.get(i), argTypes.get(i))) {
                errorReporter.reportError(FUNC_PARAMS_MISMATCH, line,
                    "Argument type mismatch for function: " + funcName);
                break;
            }
        }
        
        return funcType.getReturnType();
    }
    
    // 赋值语句
    @Override
    public Type visitAssignStmt(SysYParser.AssignStmtContext ctx) {
        Type lhsType = visitLVal(ctx.lVal());
        Type rhsType = visit(ctx.exp());
        
        // 检查左值有效性
        if (!isValidLVal(ctx.lVal())) {
            errorReporter.reportError(INVALID_LVAL, 
                ctx.ASSIGN().getSymbol().getLine(),
                "The left-hand side of an assignment must be a variable");
        }
        
        // 检查类型匹配
        if (!typesMatch(lhsType, rhsType)) {
            errorReporter.reportError(ASSIGN_MISMATCH,
                ctx.ASSIGN().getSymbol().getLine(),
                "Type mismatched for assignment");
        }
        
        return null;
    }
    
    // 返回语句
    @Override
    public Type visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
        if (currentFunctionReturnType.isEmpty()) {
            return null; // 不在函数中
        }
        
        Type expectedType = currentFunctionReturnType.peek();
        
        if (ctx.exp() != null) {
            Type actualType = visit(ctx.exp());
            if (!typesMatch(expectedType, actualType)) {
                errorReporter.reportError(RETURN_MISMATCH,
                    ctx.RETURN().getSymbol().getLine(),
                    "Return type mismatch");
            }
        } else {
            // 无返回值
            if (!expectedType.isVoid()) {
                errorReporter.reportError(RETURN_MISMATCH,
                    ctx.RETURN().getSymbol().getLine(),
                    "Missing return value");
            }
        }
        
        return null;
    }
    
    // 加法表达式（有两个备选分支：addExpr和mulToAdd）
    @Override
    public Type visitAddExpr(SysYParser.AddExprContext ctx) {
        Type left = visit(ctx.addExp());
        Type right = visit(ctx.mulExp());
        
        if (!left.isInt() || !right.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operands must be integers for addition/subtraction");
            return new IntType();
        }
        
        return new IntType();
    }
    
    @Override
    public Type visitMulToAdd(SysYParser.MulToAddContext ctx) {
        return visit(ctx.mulExp());
    }
    
    // 乘法表达式
    @Override
    public Type visitMulExpr(SysYParser.MulExprContext ctx) {
        Type left = visit(ctx.mulExp());
        Type right = visit(ctx.unaryExp());
        
        if (!left.isInt() || !right.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operands must be integers for multiplication/division/modulo");
            return new IntType();
        }
        
        return new IntType();
    }
    
    @Override
    public Type visitUnaryToMul(SysYParser.UnaryToMulContext ctx) {
        return visit(ctx.unaryExp());
    }
    
    // 关系表达式
    @Override
    public Type visitRelExpr(SysYParser.RelExprContext ctx) {
        Type left = visit(ctx.relExp());
        Type right = visit(ctx.addExp());
        
        if (!left.isInt() || !right.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operands must be integers for relational operators");
            return new IntType();
        }
        
        return new IntType();
    }
    
    @Override
    public Type visitAddToRel(SysYParser.AddToRelContext ctx) {
        return visit(ctx.addExp());
    }
    
    // 相等性表达式
    @Override
    public Type visitEqExpr(SysYParser.EqExprContext ctx) {
        Type left = visit(ctx.eqExp());
        Type right = visit(ctx.relExp());
        
        if (!left.isInt() || !right.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operands must be integers for equality operators");
            return new IntType();
        }
        
        return new IntType();
    }
    
    @Override
    public Type visitRelToEq(SysYParser.RelToEqContext ctx) {
        return visit(ctx.relExp());
    }
    
    // 逻辑与表达式
    @Override
    public Type visitLAndExpr(SysYParser.LAndExprContext ctx) {
        Type left = visit(ctx.lAndExp());
        Type right = visit(ctx.eqExp());
        
        if (!left.isInt() || !right.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operands must be integers for logical AND");
            return new IntType();
        }
        
        return new IntType();
    }
    
    @Override
    public Type visitEqToLAnd(SysYParser.EqToLAndContext ctx) {
        return visit(ctx.eqExp());
    }
    
    // 逻辑或表达式
    @Override
    public Type visitLOrExpr(SysYParser.LOrExprContext ctx) {
        Type left = visit(ctx.lOrExp());
        Type right = visit(ctx.lAndExp());
        
        if (!left.isInt() || !right.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operands must be integers for logical OR");
            return new IntType();
        }
        
        return new IntType();
    }
    
    @Override
    public Type visitLAndToLOr(SysYParser.LAndToLOrContext ctx) {
        return visit(ctx.lAndExp());
    }
    
    // 一元表达式
    @Override
    public Type visitPrimaryExpr(SysYParser.PrimaryExprContext ctx) {
        return visit(ctx.primaryExp());
    }
    
    @Override
    public Type visitUnaryExpr(SysYParser.UnaryExprContext ctx) {
        Type operand = visit(ctx.unaryExp());
        if (!operand.isInt()) {
            errorReporter.reportError(OP_MISMATCH,
                ctx.getStart().getLine(),
                "Operand must be integer for unary operator");
        }
        return new IntType();
    }
    
    // 基本表达式
    @Override
    public Type visitPrimaryExp(SysYParser.PrimaryExpContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        } else if (ctx.lVal() != null) {
            return visit(ctx.lVal());
        } else if (ctx.INT_CONST() != null) {
            return new IntType();
        }
        return null;
    }
    
    // 常量表达式求值（简化版）
    private int evaluateConstExp(SysYParser.ConstExpContext ctx) {
        // 简化实现，返回0
        return 0;
    }
    
    // 辅助方法
    private boolean typesMatch(Type t1, Type t2) {
        if (t1 == null || t2 == null) return false;
        
        if (t1.isInt() && t2.isInt()) return true;
        if (t1.isArray() && t2.isArray()) {
            ArrayType a1 = (ArrayType) t1;
            ArrayType a2 = (ArrayType) t2;
            return a1.getDimensions().size() == a2.getDimensions().size();
        }
        if (t1.isVoid() && t2.isVoid()) return true;
        
        return false;
    }
    
    private boolean isValidLVal(SysYParser.LValContext ctx) {
        Type type = visitLVal(ctx);
        return type != null && (type.isInt() || type.isArray());
    }
    
    // 其他必要的方法
    @Override
    public Type visitInitVal(SysYParser.InitValContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        } else {
            // 数组初始化，返回数组类型
            return new IntType(); // 简化处理
        }
    }
    
    @Override
    public Type visitConstInitVal(SysYParser.ConstInitValContext ctx) {
        if (ctx.constExp() != null) {
            return visit(ctx.constExp());
        } else {
            return new IntType(); // 简化处理
        }
    }
    
    @Override
    public Type visitConstExp(SysYParser.ConstExpContext ctx) {
        return visit(ctx.addExp());
    }
    
    // 条件表达式
    @Override
    public Type visitCond(SysYParser.CondContext ctx) {
        return visit(ctx.lOrExp());
    }
    
    // 表达式
    @Override
    public Type visitExp(SysYParser.ExpContext ctx) {
        return visit(ctx.addExp());
    }
}
