// 修改后的 LLVMVisitor.java
import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class LLVMVisitor extends SysYParserBaseVisitor<Value> {
    
    private final Context context;
    private final Module module;
    private final IRBuilder builder;
    private final Map<String, Value> symbolTable = new HashMap<>();  // 符号表
    private final Map<String, Value> variables = new HashMap<>();    // 变量存储映射
    private Function currentFunction;
    
    public LLVMVisitor(Context context, Module module, IRBuilder builder) {
        this.context = context;
        this.module = module;
        this.builder = builder;
    }
    
    @Override
    public Value visitCompUnit(SysYParser.CompUnitContext ctx) {
        for (Object child : ctx.children) {
            if (child instanceof SysYParser.FuncDefContext) {
                visitFuncDef((SysYParser.FuncDefContext) child);
            } else if (child instanceof SysYParser.DeclContext) {
                visitDecl((SysYParser.DeclContext) child);
            }
        }
        return null;
    }
    
    @Override
    public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        Type returnType = context.getInt32Type();
        
        Type[] paramTypes = new Type[0];
        boolean isVariadic = false;
        FunctionType funcType = context.getFunctionType(returnType, paramTypes, isVariadic);
        
        Function function = module.addFunction(funcName, funcType);
        currentFunction = function;  // 设置当前函数
        
        BasicBlock entryBlock = context.newBasicBlock("entry");
        function.addBasicBlock(entryBlock);
        
        builder.positionAfter(entryBlock);
        
        // 清除之前函数的局部变量
        variables.clear();
        
        visitBlock(ctx.block());
        
        currentFunction = null;  // 清理当前函数引用
        return function;
    }
    
    @Override
    public Value visitBlock(SysYParser.BlockContext ctx) {
        for (SysYParser.BlockItemContext blockItem : ctx.blockItem()) {
            visit(blockItem);
        }
        return null;
    }
    
    @Override
    public Value visitDecl(SysYParser.DeclContext ctx) {
        if (ctx.varDecl() != null) {
            return visitVarDecl(ctx.varDecl());
        }
        return null;
    }
    
    @Override
    public Value visitVarDecl(SysYParser.VarDeclContext ctx) {
        for (SysYParser.VarDefContext varDef : ctx.varDef()) {
            visitVarDef(varDef);
        }
        return null;
    }
    
    @Override
    public Value visitVarDef(SysYParser.VarDefContext ctx) {
        String varName = ctx.IDENT().getText();
        System.err.println("定义变量: " + varName);
        
        // 为变量分配内存
        Value alloca = builder.buildAlloca(context.getInt32Type(), Option.of(varName));
        variables.put(varName, alloca);  // 存储变量地址
        
        // 如果有初始值
        if (ctx.initVal() != null) {
            Value initValue = visit(ctx.initVal());
            builder.buildStore(alloca, initValue);
        }
        
        return alloca;
    }
    
    @Override
    public Value visitInitVal(SysYParser.InitValContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        }
        return null;
    }
    
    @Override
    public Value visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
        if (ctx.exp() != null) {
            Value retValue = visit(ctx.exp());
            builder.buildReturn(Option.of(retValue));
            return retValue;
        } else {
            builder.buildReturn(Option.empty());
            return null;
        }
    }
    
    @Override
    public Value visitParenExp(SysYParser.ParenExpContext ctx) {
        return visit(ctx.exp());
    }
    
    @Override
    public Value visitNum(SysYParser.NumContext ctx) {
        return visit(ctx.number());
    }
    
    @Override
    public Value visitNumber(SysYParser.NumberContext ctx) {
        String intStr = ctx.INTEGR_CONST().getText();
        int value = toDecimal(intStr);
        return context.getInt32Type().getConstant(value, false);
    }
    
    @Override
    public Value visitAddSub(SysYParser.AddSubContext ctx) {
        Value left = visit(ctx.exp(0));
        Value right = visit(ctx.exp(1));
        String operator = ctx.getChild(1).getText();
        
        if (left == null || right == null) {
            System.err.println("错误: 加法/减法操作数为null");
            return context.getInt32Type().getConstant(0, false);
        }
        
        if (operator.equals("+")) {
            return builder.buildIntAdd(left, right, WrapSemantics.Unspecified, Option.empty());
        } else if (operator.equals("-")) {
            return builder.buildIntSub(left, right, WrapSemantics.Unspecified, Option.empty());
        }
        return left;
    }
    
    @Override
    public Value visitMulDivMod(SysYParser.MulDivModContext ctx) {
        Value left = visit(ctx.exp(0));
        Value right = visit(ctx.exp(1));
        String operator = ctx.getChild(1).getText();
        
        if (left == null || right == null) {
            System.err.println("错误: 乘法/除法/取余操作数为null");
            return context.getInt32Type().getConstant(0, false);
        }
        
        if (operator.equals("*")) {
            return builder.buildIntMul(left, right, WrapSemantics.Unspecified, Option.empty());
        } else if (operator.equals("/")) {
            return builder.buildSignedDiv(left, right, false, Option.empty());
        } else if (operator.equals("%")) {
            return builder.buildSignedRem(left, right, Option.empty());
        }
        return left;
    }
    
    @Override
    public Value visitPlusMinusNot(SysYParser.PlusMinusNotContext ctx) {
        Value child = visit(ctx.exp());
        String operator = ctx.unaryOp().getText();
        
        if (child == null) {
            System.err.println("错误: 一元操作数为null");
            return context.getInt32Type().getConstant(0, false);
        }
        
        if (operator.equals("-")) {
            Value zero = context.getInt32Type().getConstant(0, false);
            return builder.buildIntSub(zero, child, WrapSemantics.Unspecified, Option.empty());
        } else if (operator.equals("!")) {
            Value zero = context.getInt32Type().getConstant(0, false);
            Value isZero = builder.buildIntCompare(IntPredicate.Equal, child, zero, Option.empty());
            return builder.buildZeroExt(isZero, context.getInt32Type(), Option.empty());
        } else if (operator.equals("+")) {
            return child;
        }
        return child;
    }
    
    @Override
    public Value visitLval(SysYParser.LvalContext ctx) {
        String varName = ctx.lVal().IDENT().getText();
        System.err.println("访问变量: " + varName);
        
        // 查找变量地址
        Value alloca = variables.get(varName);
        if (alloca == null) {
            // 如果变量未定义，返回0
            System.err.println("警告: 变量 " + varName + " 未定义，返回0");
            return context.getInt32Type().getConstant(0, false);
        }
        
        // 加载变量的值
        return builder.buildLoad(alloca, Option.of(varName + "1"));
    }
    
    @Override
    public Value visitFunctionCall(SysYParser.FunctionCallContext ctx) {
        System.err.println("函数调用: " + ctx.IDENT().getText());
        return context.getInt32Type().getConstant(0, false);
    }
    
    @Override
    public Value visitTerminal(TerminalNode node) {
        if (node.getSymbol().getType() == SysYLexer.INTEGR_CONST) {
            int value = toDecimal(node.getText());
            return context.getInt32Type().getConstant(value, false);
        }
        return null;
    }
    
    private int toDecimal(String s) {
        if (s.startsWith("0x") || s.startsWith("0X")) {
            return Integer.parseInt(s.substring(2), 16);
        } else if (s.length() > 1 && s.charAt(0) == '0') {
            return Integer.parseInt(s.substring(1), 8);
        }
        return Integer.parseInt(s);
    }
    @Override
    public Value visitAssignStmt(SysYParser.AssignStmtContext ctx) {
        // 获取左值（变量名）
        String varName = ctx.lVal().IDENT().getText();
    
        // 查找变量地址
        Value alloca = variables.get(varName);
        if (alloca == null) {
            throw new RuntimeException("未定义的变量: " + varName);
        }
    
        // 计算右值表达式
        Value rightValue = visit(ctx.exp());
    
        // 生成store指令
        builder.buildStore(alloca, rightValue);
    
        return rightValue;
    }
    
    
    @Override
    public Value visitIfStmt(SysYParser.IfStmtContext ctx) {
        if (currentFunction == null) {
            throw new RuntimeException("if语句不在函数内部");
        }
        
        SysYParser.StmtContext thenStmt = ctx.stmt(0);
        boolean hasElse = ctx.stmt().size() > 1;
        SysYParser.StmtContext elseStmt = hasElse ? ctx.stmt(1) : null;
        
        BasicBlock thenBlock = context.newBasicBlock("if.then");
        BasicBlock elseBlock = hasElse ? context.newBasicBlock("if.else") : null;
        BasicBlock mergeBlock = context.newBasicBlock("if.merge");
        
        currentFunction.addBasicBlock(thenBlock);
        if (hasElse) {
            currentFunction.addBasicBlock(elseBlock);
        }
        currentFunction.addBasicBlock(mergeBlock);
        
        Value condValue = visit(ctx.cond());
        
        if (hasElse) {
            builder.buildConditionalBranch(condValue, thenBlock, elseBlock);
        } else {
            builder.buildConditionalBranch(condValue, thenBlock, mergeBlock);
        }
        
        builder.positionAfter(thenBlock);
        visit(thenStmt);
        builder.buildBranch(mergeBlock);
        
        if (hasElse) {
            builder.positionAfter(elseBlock);
            visit(elseStmt);
            builder.buildBranch(mergeBlock);
        }
        
        builder.positionAfter(mergeBlock);
        return null;
    }
    
    @Override
    public Value visitWhileStmt(SysYParser.WhileStmtContext ctx) {
        if (currentFunction == null) {
            throw new RuntimeException("while语句不在函数内部");
        }
        
        BasicBlock condBlock = context.newBasicBlock("while.cond");
        BasicBlock bodyBlock = context.newBasicBlock("while.body");
        BasicBlock mergeBlock = context.newBasicBlock("while.merge");
        
        currentFunction.addBasicBlock(condBlock);
        currentFunction.addBasicBlock(bodyBlock);
        currentFunction.addBasicBlock(mergeBlock);
        
        loopStack.push(new LoopInfo(condBlock, mergeBlock));
        
        builder.buildBranch(condBlock);
        
        builder.positionAfter(condBlock);
        Value condValue = visit(ctx.cond());
        builder.buildConditionalBranch(condValue, bodyBlock, mergeBlock);
        
        builder.positionAfter(bodyBlock);
        visit(ctx.stmt());
        builder.buildBranch(condBlock);
        
        builder.positionAfter(mergeBlock);
        
        loopStack.pop();
        return null;
    }
    
    @Override
    public Value visitBreakStmt(SysYParser.BreakStmtContext ctx) {
        if (loopStack.isEmpty()) {
            throw new RuntimeException("break语句不在循环内");
        }
        builder.buildBranch(loopStack.peek().mergeBlock);
        return null;
    }
    
    @Override
    public Value visitContinueStmt(SysYParser.ContinueStmtContext ctx) {
        if (loopStack.isEmpty()) {
            throw new RuntimeException("continue语句不在循环内");
        }
        builder.buildBranch(loopStack.peek().condBlock);
        return null;
    }
    
    @Override
    public Value visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
        hasReturnStatement = true;
        if (ctx.exp() != null) {
            Value retValue = visit(ctx.exp());
            builder.buildReturn(Option.of(retValue));
            return retValue;
        } else {
            builder.buildReturn(Option.empty());
            return null;
        }
    }
    
    private Stack<LoopInfo> loopStack = new Stack<>();

    private static class LoopInfo {
        BasicBlock condBlock;
        BasicBlock mergeBlock;
        
        LoopInfo(BasicBlock condBlock, BasicBlock mergeBlock) {
            this.condBlock = condBlock;
            this.mergeBlock = mergeBlock;
        }
    }

    
    @Override
    public Value visitLtGtLeGe(SysYParser.LtGtLeGeContext ctx) {
        Value left = visit(ctx.cond(0));
        Value right = visit(ctx.cond(1));
        String operator = ctx.getChild(1).getText();
        
        switch (operator) {
            case "<": 
                return builder.buildIntCompare(IntPredicate.SignedLessThan, left, right, Option.empty());
            case ">": 
                return builder.buildIntCompare(IntPredicate.SignedGreaterThan, left, right, Option.empty());
            case "<=": 
                return builder.buildIntCompare(IntPredicate.SignedLessEqual, left, right, Option.empty());
            case ">=": 
                return builder.buildIntCompare(IntPredicate.SignedGreaterEqual, left, right, Option.empty());
        }
        
        throw new RuntimeException("未知的关系运算符: " + operator);
    }
    // 处理相等性表达式：x == y, x != y
    public Value visitEqNeq(SysYParser.EqNeqContext ctx) {
        Value left = visit(ctx.cond(0));
        Value right = visit(ctx.cond(1));
        String operator = ctx.getChild(1).getText();
        
        if (operator.equals("==")) {
            return builder.buildIntCompare(IntPredicate.Equal, left, right, Option.empty());
        } else if (operator.equals("!=")) {
            return builder.buildIntCompare(IntPredicate.NotEqual, left, right, Option.empty());
        }
        
        throw new RuntimeException("未知的相等运算符: " + operator);
    }

    // 处理逻辑与：&&
    @Override
    public Value visitAnd(SysYParser.AndContext ctx) {
        Value left = visit(ctx.cond(0));
        Value right = visit(ctx.cond(1));
        
        // 转换为布尔值
        Value zero = context.getInt32Type().getConstant(0, false);
        Value leftBool = builder.buildIntCompare(IntPredicate.NotEqual, left, zero, Option.empty());
        Value rightBool = builder.buildIntCompare(IntPredicate.NotEqual, right, zero, Option.empty());
        
        return builder.buildLogicalAnd(leftBool, rightBool, Option.empty());
    }
    
    // 处理逻辑或：||
    @Override
    public Value visitOr(SysYParser.OrContext ctx) {
        Value left = visit(ctx.cond(0));
        Value right = visit(ctx.cond(1));
        
        // 转换为布尔值
        Value zero = context.getInt32Type().getConstant(0, false);
        Value leftBool = builder.buildIntCompare(IntPredicate.NotEqual, left, zero, Option.empty());
        Value rightBool = builder.buildIntCompare(IntPredicate.NotEqual, right, zero, Option.empty());
        
        return builder.buildLogicalOr(leftBool, rightBool, Option.empty());
    }
    
    // 处理括号中的条件表达式
    @Override
    public Value visitParenCond(SysYParser.ParenCondContext ctx) {
        return visit(ctx.cond());
    }
}
