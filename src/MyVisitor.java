import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import org.llvm4j.optional.None;
import org.llvm4j.optional.Some;
import java.util.*;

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
    
    public MyVisitor(Context context, Module module) {
        this.context = context;
        this.module = module;
        this.builder = context.newIRBuilder();
        this.symbolTable = new Stack<>();
        this.breakTargets = new Stack<>();
        this.continueTargets = new Stack<>();
        this.isGlobalScope = true;
        this.tempCounter = 0;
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
    
    // 创建Option类型的名称
    private Option<String> optName(String name) {
        return name != null ? Option.of(name) : Option.empty();
    }
    
    // 解析整数常量
    private Value parseIntConst(String text) {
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
        return ConstantInt.get(context.getInt32Type(), value);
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
            GlobalVariable gv = module.addGlobalVariable(name, context.getInt32Type(), Option.empty());
            gv.setInitializer((Constant)initValue);
            addSymbol(name, gv);
        } else {
            // 局部常量
            Value alloca = builder.buildAlloca(context.getInt32Type(), Option.of(name)).unwrap();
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
            GlobalVariable gv = module.addGlobalVariable(name, context.getInt32Type(), Option.empty());
            gv.setInitializer(ConstantInt.get(context.getInt32Type(), 0));
            addSymbol(name, gv);
        } else {
            // 局部变量
            Value alloca = builder.buildAlloca(context.getInt32Type(), Option.of(name)).unwrap();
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
            GlobalVariable gv = module.addGlobalVariable(name, context.getInt32Type(), Option.empty());
            gv.setInitializer((Constant)initValue);
            addSymbol(name, gv);
        } else {
            // 局部变量
            Value alloca = builder.buildAlloca(context.getInt32Type(), Option.of(name)).unwrap();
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
        return ConstantInt.get(context.getInt32Type(), 0);
    }
    
    @Override
    public Value visitConstInitVal(SysYParser.ConstInitValContext ctx) {
        if (ctx.constExp() != null) {
            return visit(ctx.constExp());
        }
        // 数组初始化暂不处理
        return ConstantInt.get(context.getInt32Type(), 0);
    }
    
    @Override
    public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        Type returnType = ctx.funcType().VOID() != null ? 
            Type.getVoidTy(context) : context.getInt32Type();
        
        // 处理参数
        List<Type> paramTypes = new ArrayList<>();
        List<String> paramNames = new ArrayList<>();
        
        if (ctx.funcFParams() != null) {
            for (SysYParser.FuncFParamContext param : ctx.funcFParams().funcFParam()) {
                paramTypes.add(context.getInt32Type());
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
        builder.positionAfter(entryBlock);
        
        // 处理参数
        int i = 0;
        for (Argument arg : func.getArguments()) {
            arg.setName(paramNames.get(i));
            Value alloca = builder.buildAlloca(context.getInt32Type(), Option.of(paramNames.get(i))).unwrap();
            builder.buildStore(alloca, arg);
            addSymbol(paramNames.get(i), alloca);
            i++;
        }
        
        // 访问函数体
        visit(ctx.block());
        
        // 如果函数没有返回语句，添加默认返回
        BasicBlock currentBlock = builder.getInsertionBlock().unwrap();
        if (!currentBlock.isTerminated()) {
            if (returnType.isVoidTy()) {
                builder.buildRetVoid();
            } else {
                builder.buildRet(ConstantInt.get(context.getInt32Type(), 0));
            }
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
        Value lvalAddr = getSymbol(ctx.lVal().IDENT().getText());
        if (lvalAddr == null) {
            throw new RuntimeException("Variable not found: " + ctx.lVal().IDENT().getText());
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
        Value zero = ConstantInt.get(context.getInt32Type(), 0);
        Value condBool = builder.buildIntCompare(IntPredicate.NotEqual, cond, zero, Option.empty());
        
        // 条件跳转
        if (elseBlock != null) {
            builder.buildConditionalBranch(condBool, thenBlock, elseBlock);
        } else {
            builder.buildConditionalBranch(condBool, thenBlock, mergeBlock);
        }
        
        // then块
        builder.positionAfter(thenBlock);
        visit(ctx.stmt(0));
        if (!builder.getInsertionBlock().unwrap().isTerminated()) {
            builder.buildBranch(mergeBlock);
        }
        
        // else块
        if (elseBlock != null) {
            builder.positionAfter(elseBlock);
            visit(ctx.stmt(1));
            if (!builder.getInsertionBlock().unwrap().isTerminated()) {
                builder.buildBranch(mergeBlock);
            }
        }
        
        // merge块
        if (!builder.getInsertionBlock().unwrap().isTerminated()) {
            builder.positionAfter(mergeBlock);
        }
        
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
        builder.positionAfter(condBlock);
        Value cond = visit(ctx.cond());
        Value zero = ConstantInt.get(context.getInt32Type(), 0);
        Value condBool = builder.buildIntCompare(IntPredicate.NotEqual, cond, zero, Option.empty());
        builder.buildConditionalBranch(condBool, bodyBlock, afterBlock);
        
        // 保存循环信息
        pushLoop(afterBlock, condBlock);
        
        // 循环体
        builder.positionAfter(bodyBlock);
        visit(ctx.stmt());
        if (!builder.getInsertionBlock().unwrap().isTerminated()) {
            builder.buildBranch(condBlock); // 循环回到条件判断
        }
        
        // 循环后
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
            builder.buildRet(retValue);
        } else {
            builder.buildRetVoid();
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
        if (symbol instanceof GlobalVariable || symbol instanceof AllocaInst) {
            return builder.buildLoad(symbol, Option.of(name + "_load")).unwrap();
        }
        
        return symbol;
    }
    
    @Override
    public Value visitPrimaryExpr(SysYParser.PrimaryExprContext ctx) {
        if (ctx.L_PAREN() != null) {
            return visit(ctx.exp());
        } else if (ctx.lVal() != null) {
            return visit(ctx.lVal());
        } else if (ctx.INT_CONST() != null) {
            return parseIntConst(ctx.INT_CONST().getText());
        }
        return null;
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
        return builder.buildCall(func, argsArray, Option.of("call_")).unwrap();
    }
    
    @Override
    public Value visitUnaryExpr(SysYParser.UnaryExprContext ctx) {
        Value operand = visit(ctx.unaryExp());
        
        if (ctx.unaryOp().PLUS() != null) {
            return operand; // +x = x
        } else if (ctx.unaryOp().MINUS() != null) {
            Value zero = ConstantInt.get(context.getInt32Type(), 0);
            return builder.buildIntSub(zero, operand, WrapSemantics.Unspecified, Option.of("tmp_")).unwrap();
        } else if (ctx.unaryOp().NOT() != null) {
            // 逻辑非：!x = (x == 0 ? 1 : 0)
            Value zero = ConstantInt.get(context.getInt32Type(), 0);
            Value cmp = builder.buildIntCompare(IntPredicate.Equal, operand, zero, Option.empty()).unwrap();
            Value one = ConstantInt.get(context.getInt32Type(), 1);
            Value zero2 = ConstantInt.get(context.getInt32Type(), 0);
            return builder.buildSelect(cmp, one, zero2, Option.of("not_")).unwrap();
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
            return builder.buildIntMul(left, right, WrapSemantics.Unspecified, Option.of(newTempName())).unwrap();
        } else if (ctx.DIV() != null) {
            return builder.buildSignedDiv(left, right, false, Option.of(newTempName())).unwrap();
        } else {
            return builder.buildSignedRem(left, right, Option.of(newTempName())).unwrap();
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
            return builder.buildIntAdd(left, right, WrapSemantics.Unspecified, Option.of(newTempName())).unwrap();
        } else {
            return builder.buildIntSub(left, right, WrapSemantics.Unspecified, Option.of(newTempName())).unwrap();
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
        
        IntPredicate predicate;
        if (ctx.LT() != null) {
            predicate = IntPredicate.SignedLessThan;
        } else if (ctx.GT() != null) {
            predicate = IntPredicate.SignedGreaterThan;
        } else if (ctx.LE() != null) {
            predicate = IntPredicate.SignedLessThanOrEqual;
        } else {
            predicate = IntPredicate.SignedGreaterThanOrEqual;
        }
        
        Value cmp = builder.buildIntCompare(predicate, left, right, Option.empty()).unwrap();
        // 将i1转换为i32
        return builder.buildZeroExt(cmp, context.getInt32Type(), Option.of("bool_")).unwrap();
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
        
        Value cmp = builder.buildIntCompare(predicate, left, right, Option.empty()).unwrap();
        return builder.buildZeroExt(cmp, context.getInt32Type(), Option.of("bool_")).unwrap();
    }
    
    // 注意：短路求值需要更复杂的控制流，这里简化处理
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
        Value zero = ConstantInt.get(context.getInt32Type(), 0);
        Value leftBool = builder.buildIntCompare(IntPredicate.NotEqual, left, zero, Option.empty()).unwrap();
        Value rightBool = builder.buildIntCompare(IntPredicate.NotEqual, right, zero, Option.empty()).unwrap();
        
        // 逻辑与：left && right = (left != 0 && right != 0)
        return builder.buildLogicalAnd(leftBool, rightBool, Option.of("and_")).unwrap();
    }
    
    @Override
    public Value visitLOrExpr(SysYParser.LOrExprContext ctx) {
        // 简化处理：先计算两个表达式，然后进行逻辑或
        Value left = visit(ctx.lOrExp());
        Value right = visit(ctx.lAndExp());
        
        // 转换为布尔值
        Value zero = ConstantInt.get(context.getInt32Type(), 0);
        Value leftBool = builder.buildIntCompare(IntPredicate.NotEqual, left, zero, Option.empty()).unwrap();
        Value rightBool = builder.buildIntCompare(IntPredicate.NotEqual, right, zero, Option.empty()).unwrap();
        
        // 逻辑或：left || right = (left != 0 || right != 0)
        return builder.buildLogicalOr(leftBool, rightBool, Option.of("or_")).unwrap();
    }
}
