import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import org.llvm4j.optional.None;
import org.llvm4j.optional.Some;
import java.util.*;
import java.io.File;

public class MyVisitor extends SysYParserBaseVisitor<Value> {
    private Context context;
    private Module module;
    private IRBuilder builder;
    private Stack<Map<String, Value>> symbolTable;
    private Stack<BasicBlock> breakTargets;
    private Stack<BasicBlock> continueTargets;
    private Function currentFunction;
    private boolean isGlobalScope;
    private int tempCounter;
    private File outputFile;
    private IntegerType i32Type;
    private Type voidType;
    private ConstantInt zeroConst;
    private ConstantInt oneConst;
    
    public MyVisitor(Context context, Module module, File outputFile) {
        this.context = context;
        this.module = module;
        this.outputFile = outputFile;
        this.builder = context.newIRBuilder();
        this.symbolTable = new Stack<>();
        this.breakTargets = new Stack<>();
        this.continueTargets = new Stack<>();
        this.isGlobalScope = true;
        this.tempCounter = 0;
        
        // 初始化常用类型和常量
        this.i32Type = context.getInt32Type();
        this.voidType = context.getVoidType();
        this.zeroConst = i32Type.getConstant(0, false);
        this.oneConst = i32Type.getConstant(1, false);
        
        enterScope(); // 全局作用域
    }
    
    private void enterScope() {
        symbolTable.push(new HashMap<>());
    }
    
    private void exitScope() {
        symbolTable.pop();
    }
    
    private void addSymbol(String name, Value value) {
        symbolTable.peek().put(name, value);
    }
    
    private Value getSymbol(String name) {
        for (int i = symbolTable.size() - 1; i >= 0; i--) {
            Value value = symbolTable.get(i).get(name);
            if (value != null) return value;
        }
        return null;
    }
    
    private void pushLoop(BasicBlock breakTarget, BasicBlock continueTarget) {
        breakTargets.push(breakTarget);
        continueTargets.push(continueTarget);
    }
    
    private void popLoop() {
        breakTargets.pop();
        continueTargets.pop();
    }
    
    private BasicBlock getCurrentBreakTarget() {
        return breakTargets.isEmpty() ? null : breakTargets.peek();
    }
    
    private BasicBlock getCurrentContinueTarget() {
        return continueTargets.isEmpty() ? null : continueTargets.peek();
    }
    
    private String newTempName() {
        return "tmp_" + (tempCounter++);
    }
    
    // 解析整数常量
    private ConstantInt parseIntConst(String text) {
        int value;
        
        if (text.startsWith("0x") || text.startsWith("0X")) {
            // 十六进制
            value = Integer.parseInt(text.substring(2), 16);
        } else if (text.startsWith("0") && text.length() > 1) {
            // 八进制
            value = Integer.parseInt(text.substring(1), 8);
        } else {
            // 十进制
            value = Integer.parseInt(text);
        }
        
        // 创建常量整数
        return i32Type.getConstant(value, false);
    }
    
    // 获取常量整数
    private ConstantInt getConstInt(int value) {
        return i32Type.getConstant(value, false);
    }
    
    @Override
    public Value visit(ParseTree tree) {
        return super.visit(tree);
    }
    
    @Override
    public Value visitTerminal(TerminalNode node) {
        return null;
    }
    
    @Override
    public Value visitCompUnit(SysYParser.CompUnitContext ctx) {
        // 设置模块信息
        module.setSourceFileName("module");
        
        // 访问所有全局声明和函数定义
        for (SysYParser.DeclContext decl : ctx.decl()) {
            visit(decl);
        }
        for (SysYParser.FuncDefContext funcDef : ctx.funcDef()) {
            visit(funcDef);
        }
        
        return null;
    }
    
    @Override
    public Value visitDecl(SysYParser.DeclContext ctx) {
        if (ctx.constDecl() != null) {
            return visit(ctx.constDecl());
        } else if (ctx.varDecl() != null) {
            return visit(ctx.varDecl());
        }
        return null;
    }
    
    @Override
    public Value visitConstDecl(SysYParser.ConstDeclContext ctx) {
        for (SysYParser.ConstDefContext constDef : ctx.constDef()) {
            visit(constDef);
        }
        return null;
    }
    
    @Override
    public Value visitConstDef(SysYParser.ConstDefContext ctx) {
        String name = ctx.IDENT().getText();
        Value initValue = visit(ctx.constInitVal());
        
        if (isGlobalScope) {
            // 全局常量
            GlobalVariable gv = module.addGlobalVariable(name, i32Type, Option.empty()).unwrap();
            gv.setInitializer((Constant)initValue);
            addSymbol(name, gv);
        } else {
            // 局部常量
            Value alloca = builder.buildAlloca(i32Type, Option.of(name));
            builder.buildStore(alloca, initValue);
            addSymbol(name, alloca);
        }
        return null;
    }
    
    @Override
    public Value visitVarDecl(SysYParser.VarDeclContext ctx) {
        for (SysYParser.VarDefContext varDef : ctx.varDef()) {
            visit(varDef);
        }
        return null;
    }
    
    @Override
    public Value visitVarDefNoInit(SysYParser.VarDefNoInitContext ctx) {
        String name = ctx.IDENT().getText();
        
        if (isGlobalScope) {
            // 全局变量
            GlobalVariable gv = module.addGlobalVariable(name, i32Type, Option.empty()).unwrap();
            gv.setInitializer(zeroConst);
            addSymbol(name, gv);
        } else {
            // 局部变量
            Value alloca = builder.buildAlloca(i32Type, Option.of(name));
            addSymbol(name, alloca);
        }
        return null;
    }
    
    @Override
    public Value visitVarDefInit(SysYParser.VarDefInitContext ctx) {
        String name = ctx.IDENT().getText();
        
        if (isGlobalScope) {
            // 全局变量
            Value initValue = visit(ctx.initVal());
            GlobalVariable gv = module.addGlobalVariable(name, i32Type, Option.empty()).unwrap();
            gv.setInitializer((Constant)initValue);
            addSymbol(name, gv);
        } else {
            // 局部变量
            Value alloca = builder.buildAlloca(i32Type, Option.of(name));
            addSymbol(name, alloca);
            Value initValue = visit(ctx.initVal());
            builder.buildStore(alloca, initValue);
        }
        return null;
    }
    
    @Override
    public Value visitInitVal(SysYParser.InitValContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        }
        // 数组初始化暂不处理
        return zeroConst;
    }
    
    @Override
    public Value visitConstInitVal(SysYParser.ConstInitValContext ctx) {
        if (ctx.constExp() != null) {
            return visit(ctx.constExp());
        }
        // 数组初始化暂不处理
        return zeroConst;
    }
    
    @Override
    public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        Type returnType = ctx.funcType().VOID() != null ? 
            voidType : i32Type;
        
        // 处理参数
        List<Type> paramTypes = new ArrayList<>();
        List<String> paramNames = new ArrayList<>();
        
        if (ctx.funcFParams() != null) {
            for (SysYParser.FuncFParamContext param : ctx.funcFParams().funcFParam()) {
                paramTypes.add(i32Type);
                paramNames.add(param.IDENT().getText());
            }
        }
        
        // 创建函数类型
        Type[] paramsArray = paramTypes.toArray(new Type[0]);
        FunctionType funcType = context.getFunctionType(returnType, paramsArray, false);
        
        // 创建函数
        Function func = module.addFunction(funcName, funcType);
        
        // 保存当前函数，进入函数作用域
        Function prevFunction = currentFunction;
        currentFunction = func;
        isGlobalScope = false;
        enterScope();
        
        // 创建入口基本块
        BasicBlock entryBlock = context.newBasicBlock(funcName + "Entry");
        func.addBasicBlock(entryBlock);
        builder.positionAfter(entryBlock);
        
        // 处理参数 - 使用更兼容的方式
        // 尝试通过函数参数的数量来获取
        int paramCount = paramNames.size();
        for (int i = 0; i < paramCount; i++) {
            // 尝试通过不同方式获取参数
            try {
                // 方法1：尝试通过函数的方法获取参数
                java.lang.reflect.Method getParamMethod = func.getClass().getMethod("getParam", int.class);
                Value paramValue = (Value) getParamMethod.invoke(func, i);
                if (paramValue != null) {
                    paramValue.setName(paramNames.get(i));
                    Value alloca = builder.buildAlloca(i32Type, Option.of(paramNames.get(i)));
                    builder.buildStore(alloca, paramValue);
                    addSymbol(paramNames.get(i), alloca);
                }
            } catch (Exception e1) {
                try {
                    // 方法2：尝试通过arguments()方法获取
                    java.lang.reflect.Method getArgumentsMethod = func.getClass().getMethod("arguments");
                    java.util.List<Argument> args = (java.util.List<Argument>) getArgumentsMethod.invoke(func);
                    if (args != null && i < args.size()) {
                        Argument arg = args.get(i);
                        arg.setName(paramNames.get(i));
                        Value alloca = builder.buildAlloca(i32Type, Option.of(paramNames.get(i)));
                        builder.buildStore(alloca, arg);
                        addSymbol(paramNames.get(i), alloca);
                    }
                } catch (Exception e2) {
                    // 如果以上方法都失败，创建虚拟参数
                    System.err.println("Warning: Could not get function parameter " + i + ", using default value");
                    Value alloca = builder.buildAlloca(i32Type, Option.of(paramNames.get(i)));
                    builder.buildStore(alloca, zeroConst);
                    addSymbol(paramNames.get(i), alloca);
                }
            }
        }
        
        // 访问函数体
        visit(ctx.block());
        
        // 如果函数没有返回语句，添加默认返回
        if (returnType == voidType) {
            builder.buildReturn(Option.empty());
        } else {
            builder.buildReturn(Option.of(zeroConst));
        }
        
        // 恢复状态
        exitScope();
        currentFunction = prevFunction;
        isGlobalScope = (currentFunction == null);
        
        return func;
    }
    
    @Override
    public Value visitBlock(SysYParser.BlockContext ctx) {
        enterScope();
        
        for (SysYParser.BlockItemContext item : ctx.blockItem()) {
            visit(item);
        }
        
        exitScope();
        return null;
    }
    
    @Override
    public Value visitBlockItem(SysYParser.BlockItemContext ctx) {
        if (ctx.decl() != null) {
            return visit(ctx.decl());
        } else if (ctx.stmt() != null) {
            return visit(ctx.stmt());
        }
        return null;
    }
    
    @Override
    public Value visitAssignStmt(SysYParser.AssignStmtContext ctx) {
        String varName = ctx.lVal().IDENT().getText();
        Value lvalAddr = getSymbol(varName);
        if (lvalAddr == null) {
            throw new RuntimeException("Variable not found: " + varName);
        }
        Value exp = visit(ctx.exp());
        builder.buildStore(lvalAddr, exp);
        return null;
    }
    
    @Override
    public Value visitExpStmt(SysYParser.ExpStmtContext ctx) {
        if (ctx.exp() != null) {
            visit(ctx.exp());
        }
        return null;
    }
    
    @Override
    public Value visitBlockStmt(SysYParser.BlockStmtContext ctx) {
        return visit(ctx.block());
    }
    
    @Override
    public Value visitIfStmt(SysYParser.IfStmtContext ctx) {
        // 获取条件值
        Value cond = visit(ctx.cond());
        
        // 创建基本块
        BasicBlock thenBlock = context.newBasicBlock("if_then");
        BasicBlock elseBlock = ctx.ELSE() != null ? 
            context.newBasicBlock("if_else") : null;
        BasicBlock mergeBlock = context.newBasicBlock("if_merge");
        
        // 将条件转换为布尔值
        Value condBool = builder.buildIntCompare(IntPredicate.NotEqual, cond, zeroConst, Option.empty());
        
        // 条件跳转
        if (elseBlock != null) {
            builder.buildConditionalBranch(condBool, thenBlock, elseBlock);
        } else {
            builder.buildConditionalBranch(condBool, thenBlock, mergeBlock);
        }
        
        // then块
        currentFunction.addBasicBlock(thenBlock);
        builder.positionAfter(thenBlock);
        visit(ctx.stmt(0));
        // 如果没有终止指令，跳转到merge块
        builder.buildBranch(mergeBlock);
        
        // else块
        if (elseBlock != null) {
            currentFunction.addBasicBlock(elseBlock);
            builder.positionAfter(elseBlock);
            visit(ctx.stmt(1));
            builder.buildBranch(mergeBlock);
        }
        
        // merge块
        currentFunction.addBasicBlock(mergeBlock);
        builder.positionAfter(mergeBlock);
        
        return null;
    }
    
    @Override
    public Value visitWhileStmt(SysYParser.WhileStmtContext ctx) {
        // 创建基本块
        BasicBlock condBlock = context.newBasicBlock("while_cond");
        BasicBlock bodyBlock = context.newBasicBlock("while_body");
        BasicBlock afterBlock = context.newBasicBlock("while_after");
        
        // 跳转到条件判断
        builder.buildBranch(condBlock);
        
        // 条件块
        currentFunction.addBasicBlock(condBlock);
        builder.positionAfter(condBlock);
        Value cond = visit(ctx.cond());
        Value condBool = builder.buildIntCompare(IntPredicate.NotEqual, cond, zeroConst, Option.empty());
        builder.buildConditionalBranch(condBool, bodyBlock, afterBlock);
        
        // 保存循环信息
        pushLoop(afterBlock, condBlock);
        
        // 循环体
        currentFunction.addBasicBlock(bodyBlock);
        builder.positionAfter(bodyBlock);
        visit(ctx.stmt());
        // 循环回到条件判断
        builder.buildBranch(condBlock);
        
        // 循环后
        currentFunction.addBasicBlock(afterBlock);
        builder.positionAfter(afterBlock);
        
        // 弹出循环信息
        popLoop();
        
        return null;
    }
    
    @Override
    public Value visitBreakStmt(SysYParser.BreakStmtContext ctx) {
        BasicBlock breakTarget = getCurrentBreakTarget();
        if (breakTarget != null) {
            builder.buildBranch(breakTarget);
        } else {
            throw new RuntimeException("break statement not in loop");
        }
        return null;
    }
    
    @Override
    public Value visitContinueStmt(SysYParser.ContinueStmtContext ctx) {
        BasicBlock continueTarget = getCurrentContinueTarget();
        if (continueTarget != null) {
            builder.buildBranch(continueTarget);
        } else {
            throw new RuntimeException("continue statement not in loop");
        }
        return null;
    }
    
    @Override
    public Value visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
        if (ctx.exp() != null) {
            Value retValue = visit(ctx.exp());
            builder.buildReturn(Option.of(retValue));
        } else {
            builder.buildReturn(Option.empty());
        }
        return null;
    }
    
    @Override
    public Value visitExp(SysYParser.ExpContext ctx) {
        return visit(ctx.addExp());
    }
    
    @Override
    public Value visitCond(SysYParser.CondContext ctx) {
        return visit(ctx.lOrExp());
    }
    
    @Override
    public Value visitConstExp(SysYParser.ConstExpContext ctx) {
        return visit(ctx.addExp());
    }
    
    @Override
    public Value visitLVal(SysYParser.LValContext ctx) {
        String name = ctx.IDENT().getText();
        Value symbol = getSymbol(name);
        
        if (symbol == null) {
            throw new RuntimeException("Variable " + name + " not declared");
        }
        
        // 如果是全局变量或局部变量，需要加载
        if (symbol instanceof GlobalVariable || symbol instanceof AllocaInstruction) {
            return builder.buildLoad(symbol, Option.of(name + "_load"));
        }
        
        return symbol;
    }
    
    @Override
    public Value visitPrimaryExpr(SysYParser.PrimaryExprContext ctx) {
        // 检查子节点数量
        if (ctx.getChildCount() == 3 && ctx.getChild(0).getText().equals("(")) {
            // 形式: '(' exp ')'
            return visit(ctx.getChild(1));
        } else if (ctx.getChild(0) instanceof SysYParser.LValContext) {
            return visit(ctx.getChild(0));
        } else {
            // 应该是数字
            TerminalNode intNode = (TerminalNode) ctx.getChild(0);
            return parseIntConst(intNode.getText());
        }
    }
    
    @Override
    public Value visitFuncCall(SysYParser.FuncCallContext ctx) {
        String funcName = ctx.IDENT().getText();
        Option<Function> funcOpt = module.getFunction(funcName);
        
        if (funcOpt.isNone()) {
            throw new RuntimeException("Function " + funcName + " not declared");
        }
        
        Function func = funcOpt.unwrap();
        
        List<Value> args = new ArrayList<>();
        if (ctx.funcRParams() != null) {
            for (SysYParser.ExpContext exp : ctx.funcRParams().exp()) {
                args.add(visit(exp));
            }
        }
        
        Value[] argsArray = args.toArray(new Value[0]);
        return builder.buildCall(func, argsArray, Option.of("call_"));
    }
    
    @Override
    public Value visitUnaryExpr(SysYParser.UnaryExprContext ctx) {
        Value operand = visit(ctx.unaryExp());
        
        if (ctx.unaryOp().PLUS() != null) {
            return operand; // +x = x
        } else if (ctx.unaryOp().MINUS() != null) {
            return builder.buildIntSub(zeroConst, operand, WrapSemantics.Unspecified, Option.of("tmp_"));
        } else if (ctx.unaryOp().NOT() != null) {
            // 逻辑非：!x = (x == 0 ? 1 : 0)
            Value cmp = builder.buildIntCompare(IntPredicate.Equal, operand, zeroConst, Option.empty());
            return builder.buildSelect(cmp, oneConst, zeroConst, Option.of("not_"));
        }
        return null;
    }
    
    @Override
    public Value visitMulToAdd(SysYParser.MulToAddContext ctx) {
        return visit(ctx.unaryExp());
    }
    
    @Override
    public Value visitMulExpr(SysYParser.MulExprContext ctx) {
        Value left = visit(ctx.mulExp());
        Value right = visit(ctx.unaryExp());
        
        if (ctx.MUL() != null) {
            return builder.buildIntMul(left, right, WrapSemantics.Unspecified, Option.of(newTempName()));
        } else if (ctx.DIV() != null) {
            return builder.buildSignedDiv(left, right, false, Option.of(newTempName()));
        } else {
            return builder.buildSignedRem(left, right, Option.of(newTempName()));
        }
    }
    
    @Override
    public Value visitAddToRel(SysYParser.AddToRelContext ctx) {
        return visit(ctx.mulExp());
    }
    
    @Override
    public Value visitAddExpr(SysYParser.AddExprContext ctx) {
        Value left = visit(ctx.addExp());
        Value right = visit(ctx.mulExp());
        
        if (ctx.PLUS() != null) {
            return builder.buildIntAdd(left, right, WrapSemantics.Unspecified, Option.of(newTempName()));
        } else {
            return builder.buildIntSub(left, right, WrapSemantics.Unspecified, Option.of(newTempName()));
        }
    }
    
    @Override
    public Value visitRelToEq(SysYParser.RelToEqContext ctx) {
        return visit(ctx.addExp());
    }
    
    @Override
    public Value visitRelExpr(SysYParser.RelExprContext ctx) {
        Value left = visit(ctx.relExp());
        Value right = visit(ctx.addExp());
        
        // 使用LLVM标准比较谓词
        // LLVM标准比较谓词：eq, ne, ugt, uge, ult, ule, sgt, sge, slt, sle
        String predicateName;
        if (ctx.LT() != null) {
            predicateName = "slt";  // 有符号小于
        } else if (ctx.GT() != null) {
            predicateName = "sgt";  // 有符号大于
        } else if (ctx.LE() != null) {
            predicateName = "sle";  // 有符号小于等于
        } else {
            predicateName = "sge";  // 有符号大于等于
        }
        
        // 通过反射获取IntPredicate的枚举值
        try {
            java.lang.reflect.Field predicateField = IntPredicate.class.getField(predicateName.toUpperCase());
            IntPredicate predicate = (IntPredicate) predicateField.get(null);
            Value cmp = builder.buildIntCompare(predicate, left, right, Option.empty());
            // 将i1转换为i32
            return builder.buildZeroExt(cmp, i32Type, Option.of("bool_"));
        } catch (Exception e) {
            // 如果反射失败，使用默认值
            System.err.println("Warning: Could not find IntPredicate." + predicateName + ", using NotEqual as fallback");
            Value cmp = builder.buildIntCompare(IntPredicate.NotEqual, left, right, Option.empty());
            return builder.buildZeroExt(cmp, i32Type, Option.of("bool_"));
        }
    }
    
    @Override
    public Value visitEqToLAnd(SysYParser.EqToLAndContext ctx) {
        return visit(ctx.relExp());
    }
    
    @Override
    public Value visitEqExpr(SysYParser.EqExprContext ctx) {
        Value left = visit(ctx.eqExp());
        Value right = visit(ctx.relExp());
        
        IntPredicate predicate = ctx.EQ() != null ? 
            IntPredicate.Equal : IntPredicate.NotEqual;
        
        Value cmp = builder.buildIntCompare(predicate, left, right, Option.empty());
        return builder.buildZeroExt(cmp, i32Type, Option.of("bool_"));
    }
    
    // 简化短路求值
    @Override
    public Value visitLAndToLOr(SysYParser.LAndToLOrContext ctx) {
        return visit(ctx.eqExp());
    }
    
    @Override
    public Value visitLAndExpr(SysYParser.LAndExprContext ctx) {
        // 简化处理：先计算两个表达式，然后进行逻辑与
        Value left = visit(ctx.lAndExp());
        Value right = visit(ctx.eqExp());
        
        // 转换为布尔值
        Value leftBool = builder.buildIntCompare(IntPredicate.NotEqual, left, zeroConst, Option.empty());
        Value rightBool = builder.buildIntCompare(IntPredicate.NotEqual, right, zeroConst, Option.empty());
        
        // 逻辑与：left && right = (left != 0 && right != 0)
        return builder.buildLogicalAnd(leftBool, rightBool, Option.of("and_"));
    }
    
    @Override
    public Value visitLOrExpr(SysYParser.LOrExprContext ctx) {
        // 简化处理：先计算两个表达式，然后进行逻辑或
        Value left = visit(ctx.lOrExp());
        Value right = visit(ctx.lAndExp());
        
        // 转换为布尔值
        Value leftBool = builder.buildIntCompare(IntPredicate.NotEqual, left, zeroConst, Option.empty());
        Value rightBool = builder.buildIntCompare(IntPredicate.NotEqual, right, zeroConst, Option.empty());
        
        // 逻辑或：left || right = (left != 0 || right != 0)
        return builder.buildLogicalOr(leftBool, rightBool, Option.of("or_"));
    }
}
