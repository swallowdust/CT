// RiscVCodeGenerator.java
package compiler;

import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import org.llvm4j.llvm4j.enums.Opcode;
import org.llvm4j.llvm4j.enums.Predicate;

import java.util.*;
import java.io.*;

public class RiscVCodeGenerator {
    private Module module;
    private StringBuilder code;
    private Map<String, String> globalVars;
    private Map<String, Integer> localVars;
    private int stackOffset;
    private int tempCounter;
    private RegisterAllocator registerAllocator;
    
    public RiscVCodeGenerator(Module module) {
        this.module = module;
        this.code = new StringBuilder();
        this.globalVars = new HashMap<>();
        this.localVars = new HashMap<>();
        this.stackOffset = 0;
        this.tempCounter = 0;
        this.registerAllocator = new LinearScanRegisterAllocator();
    }
    
    public String generate() {
        // 生成.data段（全局变量）
        generateDataSection();
        
        // 生成.text段（代码）
        generateTextSection();
        
        return code.toString();
    }
    
    private void generateDataSection() {
        code.append("  .data\n");
        
        // 遍历所有全局变量
        for (LLVMValueRef value = LLVMGetFirstGlobal(module.getRef()); 
             value != null; value = LLVMGetNextGlobal(value)) {
            String varName = LLVMGetValueName(value).toString();
            
            // 检查是否是常量
            if (LLVMIsConstant(value)) {
                code.append(varName).append(":\n");
                
                if (LLVMIsAConstantInt(value) != null) {
                    long constValue = LLVMConstIntGetSExtValue(value);
                    code.append("  .word ").append(constValue).append("\n");
                } else {
                    // 初始化为0
                    code.append("  .word 0\n");
                }
                
                globalVars.put(varName, varName);
            }
        }
    }
    
    private void generateTextSection() {
        code.append("\n  .text\n");
        
        // 遍历所有函数
        for (LLVMValueRef funcRef = LLVMGetFirstFunction(module.getRef());
             funcRef != null; funcRef = LLVMGetNextFunction(funcRef)) {
            
            String funcName = LLVMGetValueName(funcRef).toString();
            
            if (funcName.equals("main")) {
                generateFunction(funcRef);
            }
        }
    }
    
    private void generateFunction(LLVMValueRef func) {
        String funcName = LLVMGetValueName(func).toString();
        
        // 函数标签
        code.append("  .globl ").append(funcName).append("\n");
        code.append(funcName).append(":\n");
        
        // 重置局部变量表
        localVars.clear();
        stackOffset = 0;
        
        // 为所有变量分配栈空间
        allocateStackSpace(func);
        
        // 函数序言
        int stackSize = registerAllocator.getStackSize();
        code.append("  addi sp, sp, -").append(stackSize).append("  # prologue\n");
        
        // 遍历基本块
        for (LLVMBasicBlockRef bb = LLVMGetFirstBasicBlock(func);
             bb != null; bb = LLVMGetNextBasicBlock(bb)) {
            
            String bbName = LLVMGetBasicBlockName(bb).toString();
            if (!bbName.isEmpty()) {
                code.append(bbName).append(":\n");
            }
            
            // 遍历基本块中的指令
            for (LLVMValueRef inst = LLVMGetFirstInstruction(bb);
                 inst != null; inst = LLVMGetNextInstruction(inst)) {
                
                generateInstruction(inst);
            }
        }
        
        // 函数结尾
        code.append("  addi sp, sp, ").append(stackSize).append("  # epilogue\n");
        code.append("  li a7, 93\n");
        code.append("  ecall\n");
    }
    
    private void allocateStackSpace(LLVMValueRef func) {
        // 收集所有局部变量
        for (LLVMBasicBlockRef bb = LLVMGetFirstBasicBlock(func);
             bb != null; bb = LLVMGetNextBasicBlock(bb)) {
            
            for (LLVMValueRef inst = LLVMGetFirstInstruction(bb);
                 inst != null; inst = LLVMGetNextInstruction(inst)) {
                
                int opcode = LLVMGetInstructionOpcode(inst);
                
                // 处理alloca指令
                if (opcode == Opcode.Alloca.getValue()) {
                    String varName = LLVMGetValueName(inst).toString();
                    if (!varName.isEmpty()) {
                        // 为变量分配栈空间
                        registerAllocator.allocate(varName, true);
                    }
                }
                // 处理其他指令的结果变量
                else if (LLVMGetValueName(inst) != null && 
                         !LLVMGetValueName(inst).toString().isEmpty()) {
                    String varName = LLVMGetValueName(inst).toString();
                    registerAllocator.allocate(varName, false);
                }
            }
        }
    }
    
    private void generateInstruction(LLVMValueRef inst) {
        int opcode = LLVMGetInstructionOpcode(inst);
        
        switch (opcode) {
            case 1: // Ret
                generateRet(inst);
                break;
            case 2: // Br
                generateBr(inst);
                break;
            case 3: // Switch
                // 暂不处理
                break;
            case 4: // IndirectBr
                // 暂不处理
                break;
            case 5: // Invoke
                // 暂不处理
                break;
            case 6: // Resume
                // 暂不处理
                break;
            case 7: // Unreachable
                // 暂不处理
                break;
            case 8: // Add
                generateBinaryOp(inst, "add");
                break;
            case 9: // FAdd
                // 暂不处理
                break;
            case 10: // Sub
                generateBinaryOp(inst, "sub");
                break;
            case 11: // FSub
                // 暂不处理
                break;
            case 12: // Mul
                generateBinaryOp(inst, "mul");
                break;
            case 13: // FMul
                // 暂不处理
                break;
            case 14: // UDiv
            case 15: // SDiv
                generateBinaryOp(inst, "div");
                break;
            case 16: // FDiv
                // 暂不处理
                break;
            case 17: // URem
            case 18: // SRem
                generateBinaryOp(inst, "rem");
                break;
            case 19: // FRem
                // 暂不处理
                break;
            case 20: // Shl
                generateBinaryOp(inst, "sll");
                break;
            case 21: // LShr
                generateBinaryOp(inst, "srl");
                break;
            case 22: // AShr
                generateBinaryOp(inst, "sra");
                break;
            case 23: // And
                generateBinaryOp(inst, "and");
                break;
            case 24: // Or
                generateBinaryOp(inst, "or");
                break;
            case 25: // Xor
                generateBinaryOp(inst, "xor");
                break;
            case 26: // Alloca
                // alloca指令在prologue中处理
                break;
            case 27: // Load
                generateLoad(inst);
                break;
            case 28: // Store
                generateStore(inst);
                break;
            case 29: // GetElementPtr
                // 暂不处理
                break;
            case 30: // Fence
                // 暂不处理
                break;
            case 31: // AtomicCmpXchg
                // 暂不处理
                break;
            case 32: // AtomicRMW
                // 暂不处理
                break;
            case 33: // Trunc
                // 暂不处理
                break;
            case 34: // ZExt
                // 暂不处理
                break;
            case 35: // SExt
                // 暂不处理
                break;
            case 36: // FPToUI
                // 暂不处理
                break;
            case 37: // FPToSI
                // 暂不处理
                break;
            case 38: // UIToFP
                // 暂不处理
                break;
            case 39: // SIToFP
                // 暂不处理
                break;
            case 40: // FPTrunc
                // 暂不处理
                break;
            case 41: // FPExt
                // 暂不处理
                break;
            case 42: // PtrToInt
                // 暂不处理
                break;
            case 43: // IntToPtr
                // 暂不处理
                break;
            case 44: // BitCast
                // 暂不处理
                break;
            case 45: // AddrSpaceCast
                // 暂不处理
                break;
            case 46: // ICmp
                generateICmp(inst);
                break;
            case 47: // FCmp
                // 暂不处理
                break;
            case 48: // PHI
                // 暂不处理
                break;
            case 49: // Call
                generateCall(inst);
                break;
            case 50: // Select
                // 暂不处理
                break;
            case 51: // UserOp1
                // 暂不处理
                break;
            case 52: // UserOp2
                // 暂不处理
                break;
            case 53: // VAArg
                // 暂不处理
                break;
            case 54: // ExtractElement
                // 暂不处理
                break;
            case 55: // InsertElement
                // 暂不处理
                break;
            case 56: // ShuffleVector
                // 暂不处理
                break;
            case 57: // ExtractValue
                // 暂不处理
                break;
            case 58: // InsertValue
                // 暂不处理
                break;
            case 59: // LandingPad
                // 暂不处理
                break;
            default:
                // 未知指令
                break;
        }
    }
    
    private void generateRet(LLVMValueRef inst) {
        // 获取返回值
        int numOperands = LLVMGetNumOperands(inst);
        if (numOperands > 0) {
            LLVMValueRef retVal = LLVMGetOperand(inst, 0);
            
            // 将返回值加载到a0寄存器
            String reg = loadValueToRegister(retVal, "a0");
            code.append("  mv a0, ").append(reg).append("\n");
            
            // 释放临时寄存器
            if (!reg.equals("a0")) {
                registerAllocator.freeTempRegister(reg);
            }
        }
    }
    
    private void generateBinaryOp(LLVMValueRef inst, String op) {
        String destVar = LLVMGetValueName(inst).toString();
        LLVMValueRef op1 = LLVMGetOperand(inst, 0);
        LLVMValueRef op2 = LLVMGetOperand(inst, 1);
        
        String reg1 = loadValueToRegister(op1, "t0");
        String reg2 = loadValueToRegister(op2, "t1");
        
        String resultReg = registerAllocator.allocateTempRegister();
        
        switch (op) {
            case "add":
                code.append("  add ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case "sub":
                code.append("  sub ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case "mul":
                code.append("  mul ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case "div":
                code.append("  div ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case "rem":
                code.append("  rem ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
        }
        
        // 存储结果
        registerAllocator.storeValue(destVar, resultReg, code);
        
        // 释放临时寄存器
        registerAllocator.freeTempRegister(reg1);
        registerAllocator.freeTempRegister(reg2);
        registerAllocator.freeTempRegister(resultReg);
    }
    
    private void generateLoad(LLVMValueRef inst) {
        String destVar = LLVMGetValueName(inst).toString();
        LLVMValueRef ptr = LLVMGetOperand(inst, 0);
        
        // 获取指针的地址
        String addrReg = getPointerAddress(ptr, "t0");
        
        // 加载值
        String resultReg = registerAllocator.allocateTempRegister();
        code.append("  lw ").append(resultReg).append(", 0(").append(addrReg).append(")\n");
        
        // 存储结果
        registerAllocator.storeValue(destVar, resultReg, code);
        
        // 释放寄存器
        registerAllocator.freeTempRegister(addrReg);
        registerAllocator.freeTempRegister(resultReg);
    }
    
    private void generateStore(LLVMValueRef inst) {
        LLVMValueRef value = LLVMGetOperand(inst, 0);
        LLVMValueRef ptr = LLVMGetOperand(inst, 1);
        
        // 获取值和地址
        String valueReg = loadValueToRegister(value, "t0");
        String addrReg = getPointerAddress(ptr, "t1");
        
        // 存储值
        code.append("  sw ").append(valueReg).append(", 0(").append(addrReg).append(")\n");
        
        // 释放寄存器
        registerAllocator.freeTempRegister(valueReg);
        registerAllocator.freeTempRegister(addrReg);
    }
    
    private void generateICmp(LLVMValueRef inst) {
        String destVar = LLVMGetValueName(inst).toString();
        int predicate = LLVMGetICmpPredicate(inst);
        
        LLVMValueRef op1 = LLVMGetOperand(inst, 0);
        LLVMValueRef op2 = LLVMGetOperand(inst, 1);
        
        String reg1 = loadValueToRegister(op1, "t0");
        String reg2 = loadValueToRegister(op2, "t1");
        String resultReg = registerAllocator.allocateTempRegister();
        
        // 根据比较谓词生成代码
        String tempLabel = "temp_label_" + tempCounter++;
        
        switch (predicate) {
            case Predicate.ICMP_EQ.getValue():
                code.append("  xor ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                code.append("  seqz ").append(resultReg).append(", ")
                    .append(resultReg).append("\n");
                break;
            case Predicate.ICMP_NE.getValue():
                code.append("  xor ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                code.append("  snez ").append(resultReg).append(", ")
                    .append(resultReg).append("\n");
                break;
            case Predicate.ICMP_SGT.getValue():
                code.append("  sgt ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case Predicate.ICMP_SGE.getValue():
                code.append("  sge ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case Predicate.ICMP_SLT.getValue():
                code.append("  slt ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
            case Predicate.ICMP_SLE.getValue():
                code.append("  sle ").append(resultReg).append(", ")
                    .append(reg1).append(", ").append(reg2).append("\n");
                break;
        }
        
        // 存储结果
        registerAllocator.storeValue(destVar, resultReg, code);
        
        // 释放寄存器
        registerAllocator.freeTempRegister(reg1);
        registerAllocator.freeTempRegister(reg2);
        registerAllocator.freeTempRegister(resultReg);
    }
    
    private void generateBr(LLVMValueRef inst) {
        int numOperands = LLVMGetNumOperands(inst);
        
        if (numOperands == 1) {
            // 无条件跳转
            LLVMValueRef destBB = LLVMGetOperand(inst, 0);
            String destLabel = LLVMGetBasicBlockName(destBB).toString();
            code.append("  j ").append(destLabel).append("\n");
        } else if (numOperands == 3) {
            // 条件跳转
            LLVMValueRef cond = LLVMGetOperand(inst, 0);
            LLVMValueRef trueBB = LLVMGetOperand(inst, 1);
            LLVMValueRef falseBB = LLVMGetOperand(inst, 2);
            
            String trueLabel = LLVMGetBasicBlockName(trueBB).toString();
            String falseLabel = LLVMGetBasicBlockName(falseBB).toString();
            
            // 加载条件值
            String condReg = loadValueToRegister(cond, "t0");
            
            // 条件跳转
            code.append("  bnez ").append(condReg).append(", ")
                .append(trueLabel).append("\n");
            code.append("  j ").append(falseLabel).append("\n");
            
            // 释放寄存器
            registerAllocator.freeTempRegister(condReg);
        }
    }
    
    private void generateCall(LLVMValueRef inst) {
        // 目前只处理main函数，没有函数调用
        // 可以扩展以支持函数调用
    }
    
    private String loadValueToRegister(LLVMValueRef value, String preferredReg) {
        // 检查是否是常量
        if (LLVMIsAConstantInt(value) != null) {
            long constVal = LLVMConstIntGetSExtValue(value);
            String reg = registerAllocator.allocateTempRegister();
            code.append("  li ").append(reg).append(", ").append(constVal).append("\n");
            return reg;
        }
        
        // 检查是否是变量
        String varName = LLVMGetValueName(value).toString();
        if (!varName.isEmpty()) {
            String reg = registerAllocator.loadValue(varName, preferredReg, code);
            return reg;
        }
        
        // 默认情况
        return preferredReg;
    }
    
    private String getPointerAddress(LLVMValueRef ptr, String preferredReg) {
        String ptrName = LLVMGetValueName(ptr).toString();
        
        if (ptrName.startsWith("@")) {
            // 全局变量
            String reg = registerAllocator.allocateTempRegister();
            code.append("  la ").append(reg).append(", ").append(ptrName.substring(1)).append("\n");
            return reg;
        } else if (!ptrName.isEmpty()) {
            // 局部变量
            String reg = registerAllocator.getVariableAddress(ptrName, preferredReg, code);
            return reg;
        }
        
        return preferredReg;
    }
}
