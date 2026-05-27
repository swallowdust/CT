import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class IRGenerator {
    private SymbolTable symbolTable = new SymbolTable();
    private Function currentFunction = null;
    private BasicBlock currentBlock = null;
    private Type currentReturnType = null;
    private Value lastGeneratedValue = null;
    
    public IRGenerator() {
        // 设置全局符号表
    }
    
    public void generateIR(ParseTree tree) {
        // 不再预先创建main函数，让IRVisitor根据语法树创建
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
        
        // 设置全局变量是否为常量
        gVar.setImmutable(isConst);
        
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
        LLVMUtils.builder.buildStore(ptr, value);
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
        if (currentFunction != null) {
            // 检查是否是主函数（包括重命名的情况）
            String funcName = currentFunction.getName();
            boolean isMainFunction = funcName.equals("main") || funcName.startsWith("main.");
            
            if (!isMainFunction) {
                // 确保有返回语句
                if (currentReturnType.equals(LLVMUtils.voidType)) {
                    LLVMUtils.builder.buildReturn(Option.empty());
                } else {
                    LLVMUtils.builder.buildReturn(Option.of(LLVMUtils.zero));
                }
            }
        }
        
        symbolTable.exitScope();
        currentFunction = null;
        currentBlock = null;
        currentReturnType = null;
    }
    
    // 表达式运算 - 完全修正版本
    public Value createBinaryOp(int opType, Value left, Value right, Option<String> name) {
        switch (opType) {
            // 算术运算
            case 1: // '+'
                return LLVMUtils.builder.buildIntAdd(left, right, 
                    WrapSemantics.Unspecified, name);
            case 2: // '-'
                return LLVMUtils.builder.buildIntSub(left, right, 
                    WrapSemantics.Unspecified, name);
            case 3: // '*'
                return LLVMUtils.builder.buildIntMul(left, right, 
                    WrapSemantics.Unspecified, name);
            case 4: // '/'
                return LLVMUtils.builder.buildSignedDiv(left, right, false, name);
            case 5: // '%'
                return LLVMUtils.builder.buildSignedRem(left, right, name);
            
            // 关系运算
            case 6: // '=='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.Equal, left, right, name);
            case 7: // '!='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, left, right, name);
            case 8: // '<'
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedLessThan, left, right, name);
            case 9: // '>'
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedGreaterThan, left, right, name);
            case 10: // '<='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedLessEqual, left, right, name);
            case 11: // '>='
                return LLVMUtils.builder.buildIntCompare(IntPredicate.SignedGreaterEqual, left, right, name);
            
            // 逻辑运算
            case 12: // '&&'
                Value leftBool = LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, left, 
                    LLVMUtils.zero, Option.empty());
                Value rightBool = LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, right, 
                    LLVMUtils.zero, Option.empty());
                return LLVMUtils.builder.buildLogicalAnd(leftBool, rightBool, name);
            case 13: // '||'
                leftBool = LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, left, 
                    LLVMUtils.zero, Option.empty());
                rightBool = LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, right, 
                    LLVMUtils.zero, Option.empty());
                return LLVMUtils.builder.buildLogicalOr(leftBool, rightBool, name);
            default:
                return left;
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
                // 判断是否为0
                Value cmp = LLVMUtils.builder.buildIntCompare(IntPredicate.Equal, operand, 
                    LLVMUtils.zero, Option.empty());
                return LLVMUtils.builder.buildZeroExt(cmp, LLVMUtils.i32, name);
            default:
                return operand;
        }
    }
    
    // 控制流
    public void createIfElse(Value cond, Runnable thenBlock, Runnable elseBlock) {
        // 确保条件是i1类型
        Value condBool = cond;
        if (!cond.getType().equals(LLVMUtils.i1)) {
            condBool = LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, cond, 
                LLVMUtils.zero, Option.of("cond_bool"));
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
                condBool = LLVMUtils.builder.buildIntCompare(IntPredicate.NotEqual, 
                    condValue, LLVMUtils.zero, Option.of("while_cond_bool"));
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
        return lastGeneratedValue != null ? lastGeneratedValue : LLVMUtils.zero;
    }
    
    public void setLastValue(Value value) {
        this.lastGeneratedValue = value;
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
    public String getModuleIR() {
    // 将Module转换为字符串
    StringWriter writer = new StringWriter();
    LLVMUtils.module.print(writer);
    return writer.toString();
}
}
