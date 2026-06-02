import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.llvm4j.enums.IntPredicate;
import org.llvm4j.llvm4j.enums.WrapSemantics;
import org.llvm4j.optional.Option;
import org.llvm4j.llvm4j.Value;
import org.llvm4j.llvm4j.Type;
import org.llvm4j.llvm4j.BasicBlock;
import org.llvm4j.llvm4j.Function;
import org.llvm4j.llvm4j.FunctionType;
import org.llvm4j.llvm4j.IntegerType;
import org.llvm4j.llvm4j.PointerType;
import org.llvm4j.llvm4j.VoidType;

import java.util.HashMap;
import java.util.Map;
import java.util.Stack;

public class LLVMVisitor4j extends SysYParserBaseVisitor<Value> {
    
    private final Context context;
    private final Module module;
    private final IRBuilder builder;
    private final Map<String, Value> symbolTable = new HashMap<>();
    private final Stack<Map<String, Value>> scopeStack = new Stack<>();
    
    public LLVMVisitor4j(Context context, Module module, IRBuilder builder) {
        this.context = context;
        this.module = module;
        this.builder = builder;
        enterScope(); // 进入全局作用域
    }
    
    private void enterScope() {
        scopeStack.push(new HashMap<>());
    }
    
    private void exitScope() {
        scopeStack.pop();
    }
    
    private void defineSymbol(String name, Value value) {
        if (!scopeStack.isEmpty()) {
            scopeStack.peek().put(name, value);
        }
    }
    
    private Value lookupSymbol(String name) {
        for (int i = scopeStack.size() - 1; i >= 0; i--) {
            Map<String, Value> scope = scopeStack.get(i);
            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }
        return null;
    }
    
    @Override
    public Value visitCompUnit(SysYParser.CompUnitContext ctx) {
        for (var child : ctx.children) {
            if (child instanceof SysYParser.FuncDefContext) {
                visit(child);
            } else if (child instanceof SysYParser.DeclContext) {
                visit(child);
            }
        }
        return null;
    }
    
    @Override
    public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        Type returnType = getReturnType(ctx.funcType());
        
        // 创建函数类型
        Type[] paramTypes = new Type[0];
        boolean isVariadic = false;
        FunctionType funcType = context.getFunctionType(returnType, paramTypes, isVariadic);
        
        // 在模块中添加函数
        Function function = module.addFunction(funcName, funcType);
        
        // 创建基本块
        BasicBlock entryBlock = context.newBasicBlock("entry");
        function.addBasicBlock(entryBlock);
        
        // 将构建器定位到基本块
        builder.positionAfter(entryBlock);
        
        // 处理函数体
        enterScope(); // 进入函数作用域
        Value result = visit(ctx.block());
        exitScope(); // 退出函数作用域
        
        // 如果函数有返回值，创建返回指令
        if (!(returnType instanceof VoidType) && result != null) {
            builder.buildRet(result);
        } else if (returnType instanceof VoidType) {
            builder.buildRetVoid();
        }
        
        return function;
    }
    
    private Type getReturnType(SysYParser.FuncTypeContext ctx) {
        if (ctx.VOID() != null) {
            return context.getVoidType();
        } else if (ctx.INT() != null) {
            return context.getInt32Type();
        }
        return context.getInt32Type(); // 默认为int
    }
    
    @Override
    public Value visitBlock(SysYParser.BlockContext ctx) {
        enterScope(); // 进入块作用域
        for (var blockItem : ctx.blockItem()) {
            visit(blockItem);
        }
        exitScope(); // 退出块作用域
        return null;
    }
    
    @Override
    public Value visitDecl(SysYParser.DeclContext ctx) {
        if (ctx.varDecl() != null) {
            return visit(ctx.varDecl());
        } else if (ctx.constDecl() != null) {
            return visit(ctx.constDecl());
        }
        return null;
    }
    
    @Override
    public Value visitVarDecl(SysYParser.VarDeclContext ctx) {
        for (var varDef : ctx.varDef()) {
            visit(varDef);
        }
        return null;
    }
    
    @Override
    public Value visitVarDef(SysYParser.VarDefContext ctx) {
        String varName = ctx.IDENT().getText();
        Type varType = context.getInt32Type();
        
        // 处理数组维度
        if (ctx.L_BRACKT().size() > 0) {
            for (int i = ctx.L_BRACKT().size() - 1; i >= 0; i--) {
                var exp = ctx.constExp(i);
                Value size = visit(exp);
                if (size instanceof IntegerType.Constant) {
                    int arraySize = (int) ((IntegerType.Constant) size).getValue();
                    varType = context.getArrayType(varType, arraySize);
                }
            }
        }
        
        // 为变量分配内存
        PointerType ptrType = context.getPointerType(varType);
        Value alloca = builder.buildAlloca(varType, varName);
        
        // 如果有初始值，存储它
        if (ctx.initVal() != null) {
            Value initValue = visit(ctx.initVal());
            builder.buildStore(alloca, initValue);
        }
        
        // 将变量添加到符号表
        defineSymbol(varName, alloca);
        return alloca;
    }
    
    @Override
    public Value visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        }
        return null;
    }
    
    @Override
    public Value visitExp(SysYParser.ExpContext ctx) {
        if (ctx instanceof SysYParser.ParenExpContext) {
            return visit(((SysYParser.ParenExpContext) ctx).exp());
        } else if (ctx instanceof SysYParser.NumContext) {
            return visit(((SysYParser.NumContext) ctx).number());
        } else if (ctx instanceof SysYParser.PlusMinusNotContext) {
            return visitPlusMinusNot((SysYParser.PlusMinusNotContext) ctx);
        } else if (ctx instanceof SysYParser.MulDivModContext) {
            return visitMulDivMod((SysYParser.MulDivModContext) ctx);
        } else if (ctx instanceof SysYParser.AddSubContext) {
            return visitAddSub((SysYParser.AddSubContext) ctx);
        } else if (ctx instanceof SysYParser.LvalContext) {
            return visitLval((SysYParser.LvalContext) ctx);
        }
        return null;
    }
    
    @Override
    public Value visitNumber(SysYParser.NumberContext ctx) {
        String intStr = ctx.INTEGR_CONST().getText();
        int value = toDecimal(intStr);
        return builder.buildConstantInt(context.getInt32Type(), value);
    }
    
    @Override
    public Value visitLval(SysYParser.LvalContext ctx) {
        String varName = ctx.IDENT().getText();
        Value ptr = lookupSymbol(varName);
        
        if (ptr == null) {
            // 查找全局变量
            for (var global : module.getGlobals()) {
                if (global.getName().equals(varName)) {
                    ptr = global;
                    break;
                }
            }
        }
        
        if (ptr == null) {
            throw new RuntimeException("未定义的变量: " + varName);
        }
        
        // 如果是数组访问，需要处理索引
        if (ctx.exp().size() > 0) {
            Value index = visit(ctx.exp(0));
            Value elementPtr = builder.buildGEP(ptr, new Value[]{index}, "elem_ptr");
            return builder.buildLoad(elementPtr, "load_elem");
        }
        
        // 普通变量加载
        return builder.buildLoad(ptr, "load_" + varName);
    }
    
    @Override
    public Value visitPlusMinusNot(SysYParser.PlusMinusNotContext ctx) {
        Value child = visit(ctx.exp());
        String op = ctx.unaryOp().getText();
        
        switch (op) {
            case "+":
                return child; // 正号，直接返回值
            case "-":
                return builder.buildNeg(child, "neg");
            case "!":
                Value zero = builder.buildConstantInt(context.getInt32Type(), 0);
                Value isZero = builder.buildIntCompare(
                    IntPredicate.Equal, 
                    child, 
                    zero, 
                    "is_zero"
                );
                return builder.buildZExt(isZero, context.getInt32Type(), "not_result");
            default:
                return child;
        }
    }
    
    @Override
    public Value visitMulDivMod(SysYParser.MulDivModContext ctx) {
        Value left = visit(ctx.exp(0));
        Value right = visit(ctx.exp(1));
        String op = ctx.getChild(1).getText();
        
        switch (op) {
            case "*":
                return builder.buildMul(left, right, "mul");
            case "/":
                return builder.buildSDiv(left, right, "div");
            case "%":
                return builder.buildSRem(left, right, "mod");
            default:
                return left;
        }
    }
    
    @Override
    public Value visitAddSub(SysYParser.AddSubContext ctx) {
        Value left = visit(ctx.exp(0));
        Value right = visit(ctx.exp(1));
        String op = ctx.getChild(1).getText();
        
        switch (op) {
            case "+":
                return builder.buildAdd(left, right, WrapSemantics.Unspecified, "add");
            case "-":
                return builder.buildSub(left, right, WrapSemantics.Unspecified, "sub");
            default:
                return left;
        }
    }
    
    @Override
    public Value visitTerminal(TerminalNode node) {
        // 处理常量整数
        String text = node.getText();
        if (node.getSymbol().getType() == SysYLexer.INTEGR_CONST) {
            int value = toDecimal(text);
            return builder.buildConstantInt(context.getInt32Type(), value);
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
