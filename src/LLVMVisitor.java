import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class LLVMVisitor extends SysYParserBaseVisitor<Value> {
    
    private final Context context;
    private final Module module;
    private final IRBuilder builder;
    private final Map<String, Value> symbolTable = new HashMap<>();
    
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
        Type returnType = context.getInt32Type(); // 假设返回int
        
        // 创建函数类型
        Type[] paramTypes = new Type[0];
        boolean isVariadic = false;
        FunctionType funcType = context.getFunctionType(returnType, paramTypes, isVariadic);
        
        // 添加函数到模块
        Function function = module.addFunction(funcName, funcType);
        
        // 创建入口基本块
        BasicBlock entryBlock = context.newBasicBlock("entry");
        function.addBasicBlock(entryBlock);
        
        // 设置builder位置
        builder.positionAfter(entryBlock);
        
        // 处理函数体
        visitBlock(ctx.block());
        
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
    
        // 1. 为变量分配内存
        Value alloca = builder.buildAlloca(context.getInt32Type(), Option.empty());
    
        // 2. 保存变量地址
        variables.put(varName, alloca);
    
        // 3. 如果有初始值
        if (ctx.initVal() != null) {
            Value initValue = visit(ctx.initVal());
            builder.buildStore(initValue, alloca);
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
    
    // 以下是表达式相关的访问方法
    @Override
    public Value visitParenExp(SysYParser.ParenExpContext ctx) {
        // 括号表达式：访问括号内的表达式
        return visit(ctx.exp());
    }
    
    @Override
    public Value visitNum(SysYParser.NumContext ctx) {
        // 数字常量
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
    
        if (left == null || right == null) {
            throw new RuntimeException("表达式操作数为null");
        }
    
        String op = ctx.getChild(1).getText();
        if (op.equals("+")) {
            return builder.buildIntAdd(left, right, WrapSemantics.Unspecified, Option.empty());
        } else {
            return builder.buildIntSub(left, right, WrapSemantics.Unspecified, Option.empty());
        }
    }
    
    @Override
    public Value visitMulDivMod(SysYParser.MulDivModContext ctx) {
        Value left = visit(ctx.exp(0));
        Value right = visit(ctx.exp(1));
        String operator = ctx.getChild(1).getText();
        
        // 检查操作数是否为null
        if (left == null || right == null) {
            System.err.println("错误: 乘法/除法/取余操作数为null");
            return context.getInt32Type().getConstant(0, false);
        }
        
        if (operator.equals("*")) {
            return builder.buildIntMul(left, right, WrapSemantics.Unspecified, Option.empty());
        } else if (operator.equals("/")) {
            // 有符号除法，第三个参数exact设为false
            return builder.buildSignedDiv(left, right, false, Option.empty());
        } else if (operator.equals("%")) {
            // 有符号取余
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
            // 负数：0 - child
            Value zero = context.getInt32Type().getConstant(0, false);
            return builder.buildIntSub(zero, child, WrapSemantics.Unspecified, Option.empty());
        } else if (operator.equals("!")) {
            // 逻辑非: !a -> a == 0
            Value zero = context.getInt32Type().getConstant(0, false);
            Value isZero = builder.buildIntCompare(IntPredicate.Equal, child, zero, Option.empty());
            return builder.buildZeroExt(isZero, context.getInt32Type(), Option.empty());
        } else if (operator.equals("+")) {
            return child; // 正号，直接返回
        }
        return child;
    }
    
    @Override
    public Value visitLval(SysYParser.LvalContext ctx) {
        String varName = ctx.lVal().IDENT().getText();
        Value alloca = variables.get(varName);
    
        if (alloca == null) {
            // 如果是全局变量，需要特殊处理
            throw new RuntimeException("未定义的变量: " + varName);
        }
    
        // 加载变量的值
        return builder.buildLoad(alloca, Option.empty());
    }
    
    @Override
    public Value visitFunctionCall(SysYParser.FunctionCallContext ctx) {
        // 暂时简化处理，返回0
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
}
