import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class IRGenerator {
    private SymbolTable symbolTable = new SymbolTable();
    private Function currentFunction = null;
    private BasicBlock currentBlock = null;
    private Type currentReturnType = null;
    
    public IRGenerator() {
        // 设置全局符号表
    }
    
    public void generateIR(ParseTree tree) {
        // 创建main函数的入口块
        Function mainFunc = LLVMUtils.module.addFunction("main", 
            LLVMUtils.context.getFunctionType(LLVMUtils.i32, new Type[]{}, false));
        
        BasicBlock entryBlock = LLVMUtils.context.newBasicBlock("mainEntry");
        mainFunc.addBasicBlock(entryBlock);
        LLVMUtils.builder.positionAfter(entryBlock);
        
        // 遍历语法树
        IRVisitor visitor = new IRVisitor(this);
        visitor.visit(tree);
    }
    
    public void dumpModule(String outputPath) {
        LLVMUtils.module.dump(Option.of(new java.io.File(outputPath)));
    }
    
    // 全局变量处理
    public Value createGlobalVariable(String name, Type type, boolean isConst, Value initValue) {
        Option<AddressSpace> addrSpace = Option.empty();
        GlobalVariable gVar = LLVMUtils.module.addGlobalVariable(name, type, addrSpace).unwrap();
        
        if (initValue != null && initValue instanceof Constant) {
            gVar.setInitializer((Constant) initValue);
        } else if (type.equals(LLVMUtils.i32)) {
            gVar.setInitializer(LLVMUtils.zero);
        }
        
        // 注意：不同版本API可能不同
        symbolTable.addSymbol(name, gVar, isConst);
        return gVar;
    }
    
    // 局部变量处理
    public Value createLocalVariable(String name, Type type, boolean isConst) {
        Value alloca = LLVMUtils.builder.buildAlloca(type, Option.of(name));
        symbolTable.addSymbol(name, alloca, isConst);
        return alloca;
    }
    
    public void storeValue(Value ptr, Value value) {
        LLVMUtils.builder.buildStore(value, ptr);
    }
    
    public Value loadValue(Value ptr, Option<String> name) {
        return LLVMUtils.builder.buildLoad(ptr, name);
    }
    
    // 函数定义
    public Function createFunction(String name, Type returnType, List<Type> paramTypes, 
                                   List<String> paramNames, boolean isVoid) {
        FunctionType funcType = LLVMUtils.context.getFunctionType(returnType, 
            paramTypes.toArray(new Type[0]), false);
        Function func = LLVMUtils.module.addFunction(name, funcType);
        
        // 创建入口基本块
        String entryName = name.equals("main") ? "mainEntry" : name + "Entry";
        BasicBlock entryBlock = LLVMUtils.context.newBasicBlock(entryName);
        func.addBasicBlock(entryBlock);
        
        // 保存函数信息
        currentFunction = func;
        currentBlock = entryBlock;
        currentReturnType = returnType;
        
        // 进入函数作用域
        symbolTable.enterScope();
        
        // 为参数创建局部变量
        for (int i = 0; i < paramNames.size(); i++) {
            String paramName = paramNames.get(i);
            Value paramAlloca = createLocalVariable(paramName, paramTypes.get(i), false);
            
            // 从函数参数加载值
            Value paramValue = func.getParameter(i).unwrap();
            storeValue(paramAlloca, paramValue);
        }
        
        LLVMUtils.builder.positionAfter(entryBlock);
        return func;
    }
    
    public void endFunction() {
        if (currentFunction != null && !currentFunction.getName().equals("main")) {
            // 确保有返回语句
            if (currentReturnType.equals(LLVMUtils.voidType)) {
                LLVMUtils.builder.buildReturn(Option.empty());
            } else {
                LLVMUtils.builder.buildReturn(Option.of(LLVMUtils.zero));
            }
        }
        
        symbolTable.exitScope();
        currentFunction = null;
        currentBlock = null;
        currentReturnType = null;
    }
    
    // 表达式运算 - 使用基本API
    public Value createBinaryOp(int opType, Value left, Value right, Option<String> name) {
        // 先进行类型转换，确保是i32
        Value leftVal = left;
        Value rightVal = right;
        
        // 简化实现，只处理基本运算
        switch (opType) {
            // 算术运算
            case 1: // '+'
                return LLVMUtils.builder.buildIntAdd(leftVal, rightVal, 
                    WrapSemantics.Unspecified, name);
            case 2: // '-'
                return LLVMUtils.builder.buildIntSub(leftVal, rightVal, 
                    WrapSemantics.Unspecified, name);
            case 3: // '*'
                return LLVMUtils.builder.buildIntMul(leftVal, rightVal, 
                    WrapSemantics.Unspecified, name);
            case 4: // '/'
                // 使用通用的除法指令
                return LLVMUtils.builder.buildIntDiv(leftVal, rightVal, 
                    WrapSemantics.Unspecified, name);
            case 5: // '%'
                // 使用通用的取模指令
                return LLVMUtils.builder.buildIntRem(leftVal, rightVal, 
                    WrapSemantics.Unspecified, name);
            
            // 关系运算 - 返回i1类型
            case 6: // '=='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.Equal, leftVal, rightVal, name);
            case 7: // '!='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, leftVal, rightVal, name);
            case 8: // '<'
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedLessThan, leftVal, rightVal, name);
            case 9: // '>'
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedGreaterThan, leftVal, rightVal, name);
            case 10: // '<='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedLessThanOrEqual, leftVal, rightVal, name);
            case 11: // '>='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedGreaterThanOrEqual, leftVal, rightVal, name);
            
            // 逻辑运算 - 简化实现
            case 12: // '&&'
                Value leftBool = createBinaryOp(7, leftVal, LLVMUtils.zero, Option.empty()); // != 0
                Value rightBool = createBinaryOp(7, rightVal, LLVMUtils.zero, Option.empty()); // != 0
                return LLVMUtils.builder.buildAnd(leftBool, rightBool, name);
            case 13: // '||'
                leftBool = createBinaryOp(7, leftVal, LLVMUtils.zero, Option.empty()); // != 0
                rightBool = createBinaryOp(7, rightVal, LLVMUtils.zero, Option.empty()); // != 0
                return LLVMUtils.builder.buildOr(leftBool, rightBool, name);
            default:
                return leftVal;
        }
    }
    
    public Value createUnaryOp(int opType, Value operand, Option<String> name) {
        switch (opType) {
            case 1: // '+'
                return operand;
            case 2: // '-'
                // 使用0减去操作数
                return LLVMUtils.builder.buildIntSub(LLVMUtils.zero, operand, 
                    WrapSemantics.Unspecified, name);
            case 3: // '!'
                // 判断是否为0，然后转换为i1
                Value cmp = createBinaryOp(6, operand, LLVMUtils.zero, Option.empty());
                return cmp;
            default:
                return operand;
        }
    }
    
    // 控制流
    public void createIfElse(Value cond, Runnable thenBlock, Runnable elseBlock) {
        // 确保条件是i1类型
        Value condBool = cond;
        if (!cond.getType().equals(LLVMUtils.i1)) {
            condBool = createBinaryOp(7, cond, LLVMUtils.zero, Option.of("cond_bool"));
        }
        
        BasicBlock thenBB = LLVMUtils.context.newBasicBlock("if_true");
        BasicBlock elseBB = LLVMUtils.context.newBasicBlock("if_false");
        BasicBlock mergeBB = LLVMUtils.context.newBasicBlock("if_next");
        
        // 条件跳转
        LLVMUtils.builder.buildConditionalBranch(condBool, thenBB, elseBB);
        
        // then块
        currentFunction.addBasicBlock(thenBB);
        LLVMUtils.builder.positionAfter(thenBB);
        if (thenBlock != null) thenBlock.run();
        LLVMUtils.builder.buildBranch(mergeBB);
        
        // else块
        currentFunction.addBasicBlock(elseBB);
        LLVMUtils.builder.positionAfter(elseBB);
        if (elseBlock != null) elseBlock.run();
        LLVMUtils.builder.buildBranch(mergeBB);
        
        // merge块
        currentFunction.addBasicBlock(mergeBB);
        LLVMUtils.builder.positionAfter(mergeBB);
        currentBlock = mergeBB;
    }
    
    public void createWhileLoop(Runnable condGen, Runnable bodyBlock) {
        BasicBlock condBB = LLVMUtils.context.newBasicBlock("whileCond");
        BasicBlock bodyBB = LLVMUtils.context.newBasicBlock("whileBody");
        BasicBlock endBB = LLVMUtils.context.newBasicBlock("whileNext");
        
        // 进入循环
        symbolTable.enterLoop(condBB, endBB);
        
        // 跳转到条件判断
        LLVMUtils.builder.buildBranch(condBB);
        
        // 条件块
        currentFunction.addBasicBlock(condBB);
        LLVMUtils.builder.positionAfter(condBB);
        currentBlock = condBB;
        
        // 生成条件
        if (condGen != null) condGen.run();
        
        // 条件跳转
        Value condValue = getLastValue();
        if (condValue != null) {
            // 确保条件是i1类型
            Value condBool = condValue;
            if (!condValue.getType().equals(LLVMUtils.i1)) {
                condBool = createBinaryOp(7, condValue, LLVMUtils.zero, Option.of("while_cond_bool"));
            }
            LLVMUtils.builder.buildConditionalBranch(condBool, bodyBB, endBB);
        } else {
            LLVMUtils.builder.buildBranch(bodyBB);
        }
        
        // 循环体
        currentFunction.addBasicBlock(bodyBB);
        LLVMUtils.builder.positionAfter(bodyBB);
        currentBlock = bodyBB;
        
        if (bodyBlock != null) bodyBlock.run();
        
        // 跳回条件判断
        LLVMUtils.builder.buildBranch(condBB);
        
        // 结束块
        currentFunction.addBasicBlock(endBB);
        LLVMUtils.builder.positionAfter(endBB);
        currentBlock = endBB;
        
        // 退出循环
        symbolTable.exitLoop();
    }
    
    public void createBreak() {
        if (symbolTable.inLoop()) {
            BasicBlock endBB = symbolTable.getCurrentLoopEndBlock();
            LLVMUtils.builder.buildBranch(endBB);
        }
    }
    
    public void createContinue() {
        if (symbolTable.inLoop()) {
            BasicBlock condBB = symbolTable.getCurrentLoopCondBlock();
            LLVMUtils.builder.buildBranch(condBB);
        }
    }
    
    // 函数调用
    public Value createCall(Function func, List<Value> args, Option<String> name) {
        return LLVMUtils.builder.buildCall(func, args.toArray(new Value[0]), name);
    }
    
    // 返回值处理
    public void createReturn(Value retValue) {
        if (retValue != null) {
            LLVMUtils.builder.buildReturn(Option.of(retValue));
        } else {
            LLVMUtils.builder.buildReturn(Option.empty());
        }
    }
    
    // 辅助方法
    public Value getLastValue() {
        // 返回最后一个生成的值（简化实现）
        return LLVMUtils.zero;
    }
    
    public SymbolTable getSymbolTable() {
        return symbolTable;
    }
    
    public Function getCurrentFunction() {
        return currentFunction;
    }
    
    public BasicBlock getCurrentBlock() {
        return currentBlock;
    }
}
