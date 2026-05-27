import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.llvm4j.Value;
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
        this.builder = IRBuilder.create(context);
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
            GlobalVariable gv = module.addGlobal(Type.getInt32Ty(context), name);
            gv.setInitializer(initValue);
            gv.setConstant(true);
            addSymbol(name, gv);
        } else {
            // 局部常量
            Value alloca = builder.buildAlloca(Type.getInt32Ty(context), name);
            builder.buildStore(initValue, alloca);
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
            GlobalVariable gv = module.addGlobal(Type.getInt32Ty(context), name);
            gv.setInitializer(builder.buildConstantInt(0, 32));
            addSymbol(name, gv);
        } else {
            // 局部变量
            Value alloca = builder.buildAlloca(Type.getInt32Ty(context), name);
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
            GlobalVariable gv = module.addGlobal(Type.getInt32Ty(context), name);
            gv.setInitializer(initValue);
            addSymbol(name, gv);
        } else {
            // 局部变量
            Value alloca = builder.buildAlloca(Type.getInt32Ty(context), name);
            addSymbol(name, alloca);
            Value initValue = visit(ctx.initVal());
            builder.buildStore(initValue, alloca);
        }
        return null;
    }
    
    @Override
    public Value visitInitVal(SysYParser.InitValContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        }
        // 数组初始化暂不处理
        return builder.buildConstantInt(0, 32);
    }
    
    @Override
    public Value visitConstInitVal(SysYParser.ConstInitValContext ctx) {
        if (ctx.constExp() != null) {
            return visit(ctx.constExp());
        }
        // 数组初始化暂不处理
        return builder.buildConstantInt(0, 32);
    }
    
    @Override
    public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        Type returnType = ctx.funcType().VOID() != null ? 
            Type.getVoidTy(context) : Type.getInt32Ty(context);
        
        // 处理参数
        List<Type> paramTypes = new ArrayList<>();
        List<String> paramNames = new ArrayList<>();
        
        if (ctx.funcFParams() != null) {
            for (SysYParser.FuncFParamContext param : ctx.funcFParams().funcFParam()) {
                paramTypes.add(Type.getInt32Ty(context));
                paramNames.add(param.IDENT().getText());
            }
        }
        
        // 创建函数
        FunctionType funcType = FunctionType.create(returnType, 
            paramTypes.toArray(new Type[0]), false);
        Function func = module.addFunction(funcName, funcType);
        
        // 保存当前函数，进入函数作用域
        Function prevFunction = currentFunction;
        currentFunction = func;
        isGlobalScope = false;
        enterScope();
        
        // 创建入口基本块
        BasicBlock entryBlock = func.appendBasicBlock(funcName + "Entry");
        builder.positionAt(entryBlock);
        
        // 处理参数
        int i = 0;
        for (Argument arg : func.getArguments()) {
            arg.setName(paramNames.get(i));
            Value alloca = builder.buildAlloca(Type.getInt32Ty(context), paramNames.get(i));
            builder.buildStore(arg, alloca);
            addSymbol(paramNames.get(i), alloca);
            i++;
        }
        
        // 访问函数体
        visit(ctx.block());
        
        // 如果函数没有返回语句，添加默认返回
        if (returnType.isVoidTy() && !builder.getInsertBlock().isTerminated()) {
            builder.buildRetVoid();
        } else if (!returnType.isVoidTy() && !builder.getInsertBlock().isTerminated()) {
            builder.buildRet(builder.buildConstantInt(0, 32));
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
        Value lval = visit(ctx.lVal());
        Value exp = visit(ctx.exp());
        builder.buildStore(exp, lval);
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
        // 创建基本块
        BasicBlock thenBlock = currentFunction.appendBasicBlock("if_then");
        BasicBlock elseBlock = ctx.ELSE() != null ? 
            currentFunction.appendBasicBlock("if_else") : null;
        BasicBlock mergeBlock = currentFunction.appendBasicBlock("if_merge");
        
        // 条件表达式
        Value cond = visit(ctx.cond());
        Value condBool = builder.buildICmp(IntPredicate.NE, cond, 
            builder.buildConstantInt(0, 32), "cond_");
        
        // 条件跳转
        if (elseBlock != null) {
            builder.buildCondBr(condBool, thenBlock, elseBlock);
        } else {
            builder.buildCondBr(condBool, thenBlock, mergeBlock);
        }
        
        // then块
        builder.positionAt(thenBlock);
        visit(ctx.stmt(0));
        if (!builder.getInsertBlock().isTerminated()) {
            builder.buildBr(mergeBlock);
        }
        
        // else块
        if (elseBlock != null) {
            builder.positionAt(elseBlock);
            visit(ctx.stmt(1));
            if (!builder.getInsertBlock().isTerminated()) {
                builder.buildBr(mergeBlock);
            }
        }
        
        // merge块
        if (!builder.getInsertBlock().isTerminated()) {
            builder.positionAt(mergeBlock);
        }
        
        return null;
    }
    
    @Override
    public Value visitWhileStmt(SysYParser.WhileStmtContext ctx) {
        // 创建基本块
        BasicBlock condBlock = currentFunction.appendBasicBlock("while_cond");
        BasicBlock bodyBlock = currentFunction.appendBasicBlock("while_body");
        BasicBlock afterBlock = currentFunction.appendBasicBlock("while_after");
        
        // 跳转到条件判断
        builder.buildBr(condBlock);
        
        // 条件块
        builder.positionAt(condBlock);
        Value cond = visit(ctx.cond());
        Value condBool = builder.buildICmp(IntPredicate.NE, cond, 
            builder.buildConstantInt(0, 32), "cond_");
        builder.buildCondBr(condBool, bodyBlock, afterBlock);
        
        // 保存循环信息
        pushLoop(afterBlock, condBlock);
        
        // 循环体
        builder.positionAt(bodyBlock);
        visit(ctx.stmt());
        if (!builder.getInsertBlock().isTerminated()) {
            builder.buildBr(condBlock); // 循环回到条件判断
        }
        
        // 循环后
        builder.positionAt(afterBlock);
        
        // 弹出循环信息
        popLoop();
        
        return null;
    }
    
    @Override
    public Value visitBreakStmt(SysYParser.BreakStmtContext ctx) {
        BasicBlock breakTarget = getCurrentBreakTarget();
        if (breakTarget != null) {
            builder.buildBr(breakTarget);
        } else {
            throw new RuntimeException("break statement not in loop");
        }
        return null;
    }
    
    @Override
    public Value visitContinueStmt(SysYParser.ContinueStmtContext ctx) {
        BasicBlock continueTarget = getCurrentContinueTarget();
        if (continueTarget != null) {
            builder.buildBr(continueTarget);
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
            return builder.buildLoad(symbol, name + "_load");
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
        
        return builder.buildConstantInt(value, 32);
    }
    
    @Override
    public Value visitFuncCall(SysYParser.FuncCallContext ctx) {
        String funcName = ctx.IDENT().getText();
        Function func = module.getFunction(funcName);
        
        if (func == null) {
            throw new RuntimeException("Function " + funcName + " not declared");
        }
        
        List<Value> args = new ArrayList<>();
        if (ctx.funcRParams() != null) {
            for (SysYParser.ExpContext exp : ctx.funcRParams().exp()) {
                args.add(visit(exp));
            }
        }
        
        return builder.buildCall(func, args.toArray(new Value[0]), "call_");
    }
    
    @Override
    public Value visitUnaryExpr(SysYParser.UnaryExprContext ctx) {
        Value operand = visit(ctx.unaryExp());
        
        if (ctx.unaryOp().PLUS() != null) {
            return operand; // +x = x
        } else if (ctx.unaryOp().MINUS() != null) {
            return builder.buildSub(builder.buildConstantInt(0, 32), operand, "tmp_");
        } else if (ctx.unaryOp().NOT() != null) {
            // 逻辑非：!x = (x == 0 ? 1 : 0)
            Value zero = builder.buildConstantInt(0, 32);
            Value cmp = builder.buildICmp(IntPredicate.EQ, operand, zero, "cond_");
            return builder.buildSelect(cmp, 
                builder.buildConstantInt(1, 32), 
                builder.buildConstantInt(0, 32), 
                "not_");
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
            return builder.buildMul(left, right, newTempName());
        } else if (ctx.DIV() != null) {
            return builder.buildSDiv(left, right, newTempName());
        } else {
            return builder.buildSRem(left, right, newTempName());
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
            return builder.buildAdd(left, right, newTempName());
        } else {
            return builder.buildSub(left, right, newTempName());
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
            predicate = IntPredicate.SLT;
        } else if (ctx.GT() != null) {
            predicate = IntPredicate.SGT;
        } else if (ctx.LE() != null) {
            predicate = IntPredicate.SLE;
        } else {
            predicate = IntPredicate.SGE;
        }
        
        Value cmp = builder.buildICmp(predicate, left, right, "cmp_");
        // 将i1转换为i32
        return builder.buildZExt(cmp, Type.getInt32Ty(context), "bool_");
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
            IntPredicate.EQ : IntPredicate.NE;
        
        Value cmp = builder.buildICmp(predicate, left, right, "cmp_");
        return builder.buildZExt(cmp, Type.getInt32Ty(context), "bool_");
    }
    
    @Override
    public Value visitLAndToLOr(SysYParser.LAndToLOrContext ctx) {
        return visit(ctx.eqExp());
    }
    
    @Override
    public Value visitLAndExpr(SysYParser.LAndExprContext ctx) {
        // 短路求值：A && B
        Value left = visit(ctx.lAndExp());
        
        // 创建基本块
        BasicBlock rightBlock = currentFunction.appendBasicBlock("and_right");
        BasicBlock falseBlock = currentFunction.appendBasicBlock("and_false");
        BasicBlock mergeBlock = currentFunction.appendBasicBlock("and_merge");
        
        // 判断左表达式
        Value leftBool = builder.buildICmp(IntPredicate.NE, left, 
            builder.buildConstantInt(0, 32), "cond_");
        
        // 左表达式为真，计算右表达式
        builder.buildCondBr(leftBool, rightBlock, falseBlock);
        
        // 计算右表达式
        builder.positionAt(rightBlock);
        Value right = visit(ctx.eqExp());
        Value rightBool = builder.buildICmp(IntPredicate.NE, right, 
            builder.buildConstantInt(0, 32), "cond_");
        builder.buildBr(mergeBlock);
        
        // false块
        builder.positionAt(falseBlock);
        builder.buildBr(mergeBlock);
        
        // merge块
        builder.positionAt(mergeBlock);
        
        // 使用phi节点合并结果
        PHINode phi = builder.buildPhi(Type.getInt32Ty(context), "and_result");
        phi.addIncoming(rightBool, rightBlock);
        phi.addIncoming(builder.buildConstantInt(0, 32), falseBlock);
        
        return phi;
    }
    
    @Override
    public Value visitLOrExpr(SysYParser.LOrExprContext ctx) {
        // 短路求值：A || B
        Value left = visit(ctx.lOrExp());
        
        // 创建基本块
        BasicBlock rightBlock = currentFunction.appendBasicBlock("or_right");
        BasicBlock trueBlock = currentFunction.appendBasicBlock("or_true");
        BasicBlock mergeBlock = currentFunction.appendBasicBlock("or_merge");
        
        // 判断左表达式
        Value leftBool = builder.buildICmp(IntPredicate.NE, left, 
            builder.buildConstantInt(0, 32), "cond_");
        
        // 左表达式为真，直接为真
        builder.buildCondBr(leftBool, trueBlock, rightBlock);
        
        // 计算右表达式
        builder.positionAt(rightBlock);
        Value right = visit(ctx.lAndExp());
        Value rightBool = builder.buildICmp(IntPredicate.NE, right, 
            builder.buildConstantInt(0, 32), "cond_");
        builder.buildBr(mergeBlock);
        
        // true块
        builder.positionAt(trueBlock);
        builder.buildBr(mergeBlock);
        
        // merge块
        builder.positionAt(mergeBlock);
        
        // 使用phi节点合并结果
        PHINode phi = builder.buildPhi(Type.getInt32Ty(context), "or_result");
        phi.addIncoming(rightBool, rightBlock);
        phi.addIncoming(builder.buildConstantInt(1, 32), trueBlock);
        
        return phi;
    }
}
