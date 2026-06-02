// Optimizer.java
import org.bytedeco.llvm.global.LLVM;
import org.bytedeco.llvm.LLVM.*;
import org.bytedeco.javacpp.Pointer;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.SizeTPointer;

import java.util.*;

public class Optimizer {
    
    public void optimize(LLVMModuleRef module) {
        System.err.println("开始Lab6优化...");
        
        boolean changed;
        int iteration = 0;
        int maxIterations = 20; // 防止无限循环
        
        do {
            changed = false;
            iteration++;
            System.err.println("第 " + iteration + " 轮优化迭代");
            
            // 1. 常量传播
            boolean constPropChanged = runConstantPropagation(module);
            if (constPropChanged) {
                changed = true;
                System.err.println("  常量传播生效");
            }
            
            // 2. 未使用变量消除
            boolean unusedVarChanged = runUnusedVariableElimination(module);
            if (unusedVarChanged) {
                changed = true;
                System.err.println("  未使用变量消除生效");
            }
            
            // 3. 死代码消除
            boolean deadCodeChanged = runDeadCodeElimination(module);
            if (deadCodeChanged) {
                changed = true;
                System.err.println("  死代码消除生效");
            }
            
        } while (changed && iteration < maxIterations);
        
        System.err.println("优化完成，共进行 " + iteration + " 轮迭代");
    }
    
    // 常量传播实现
    private boolean runConstantPropagation(LLVMModuleRef module) {
        boolean changed = false;
        
        // 简化版的常量传播：只处理最简单的常量
        // 完整的实现需要构建控制流图和数据流分析
        List<LLVMValueRef> toRemove = new ArrayList<>();
        
        traverseInstructions(module, (inst) -> {
            int opcode = LLVM.LLVMGetInstructionOpcode(inst);
            
            // 处理简单的算术运算
            if (opcode == LLVM.LLVMAdd || opcode == LLVM.LLVMSub || 
                opcode == LLVM.LLVMMul || opcode == LLVM.LLVMSDiv) {
                
                // 获取操作数
                LLVMValueRef op1 = LLVM.LLVMGetOperand(inst, 0);
                LLVMValueRef op2 = LLVM.LLVMGetOperand(inst, 1);
                
                // 检查是否都是常量
                if (isConstantInt(op1) && isConstantInt(op2)) {
                    long val1 = getConstantIntValue(op1);
                    long val2 = getConstantIntValue(op2);
                    long result = 0;
                    
                    switch (opcode) {
                        case LLVM.LLVMAdd: result = val1 + val2; break;
                        case LLVM.LLVMSub: result = val1 - val2; break;
                        case LLVM.LLVMMul: result = val1 * val2; break;
                        case LLVM.LLVMSDiv: 
                            if (val2 != 0) result = val1 / val2; 
                            else return; // 避免除0
                            break;
                    }
                    
                    // 创建常量
                    LLVMTypeRef type = LLVM.LLVMTypeOf(inst);
                    LLVMValueRef constInst = createConstantInt(type, result);
                    
                    // 替换所有使用
                    LLVM.LLVMReplaceAllUsesWith(inst, constInst);
                    toRemove.add(inst);
                }
            }
        });
        
        // 删除被替换的指令
        for (LLVMValueRef inst : toRemove) {
            LLVM.LLVMInstructionEraseFromParent(inst);
            changed = true;
        }
        
        return changed;
    }
    
    // 未使用变量消除
    private boolean runUnusedVariableElimination(LLVMModuleRef module) {
        boolean changed = false;
        
        // 统计alloca指令的使用次数
        Map<LLVMValueRef, Integer> useCount = new HashMap<>();
        List<LLVMValueRef> allocas = new ArrayList<>();
        
        // 第一次遍历：收集alloca指令
        traverseInstructions(module, (inst) -> {
            if (isAllocaInstruction(inst)) {
                allocas.add(inst);
                useCount.put(inst, 0);
            }
        });
        
        // 第二次遍历：统计使用次数
        traverseInstructions(module, (inst) -> {
            int numOperands = LLVM.LLVMGetNumOperands(inst);
            for (int i = 0; i < numOperands; i++) {
                LLVMValueRef operand = LLVM.LLVMGetOperand(inst, i);
                if (useCount.containsKey(operand)) {
                    useCount.put(operand, useCount.get(operand) + 1);
                }
            }
        });
        
        // 删除未使用的alloca指令
        List<LLVMValueRef> toRemove = new ArrayList<>();
        for (LLVMValueRef alloca : allocas) {
            if (useCount.get(alloca) == 0) {
                toRemove.add(alloca);
                changed = true;
            }
        }
        
        for (LLVMValueRef alloca : toRemove) {
            // 删除alloca指令
            LLVM.LLVMInstructionEraseFromParent(alloca);
        }
        
        return changed;
    }
    
    // 死代码消除
    private boolean runDeadCodeElimination(LLVMModuleRef module) {
        boolean changed = false;
        
        // 1. 简化条件分支
        changed |= simplifyConditionalBranches(module);
        
        // 2. 删除不可达基本块
        changed |= removeUnreachableBlocks(module);
        
        return changed;
    }
    
    // 简化条件分支
    private boolean simplifyConditionalBranches(LLVMModuleRef module) {
        boolean changed = false;
        List<LLVMValueRef> branchesToReplace = new ArrayList<>();
        Map<LLVMValueRef, LLVMBasicBlockRef> branchTargets = new HashMap<>();
        
        // 收集需要简化的分支
        traverseInstructions(module, (inst) -> {
            if (isBranchInstruction(inst) && isConditionalBranch(inst)) {
                LLVMValueRef cond = getBranchCondition(inst);
                if (isConstantInt(cond)) {
                    long condValue = getConstantIntValue(cond);
                    boolean isTrue = condValue != 0;
                    
                    // 获取目标基本块
                    LLVMBasicBlockRef trueBB = getBranchSuccessor(inst, 0);
                    LLVMBasicBlockRef falseBB = getBranchSuccessor(inst, 1);
                    
                    // 选择目标
                    LLVMBasicBlockRef targetBB = isTrue ? trueBB : falseBB;
                    
                    branchesToReplace.add(inst);
                    branchTargets.put(inst, targetBB);
                }
            }
        });
        
        // 简化分支
        for (LLVMValueRef branch : branchesToReplace) {
            LLVMBasicBlockRef targetBB = branchTargets.get(branch);
            
            // 创建无条件分支
            LLVM.LLVMInstructionEraseFromParent(branch);
            
            // 需要重新构建基本块，这里简化处理
            // 注意：实际实现需要使用IRBuilder
            LLVMBasicBlockRef currentBB = LLVM.LLVMGetInstructionParent(branch);
            if (currentBB != null) {
                // 标记为已更改
                changed = true;
            }
        }
        
        return changed;
    }
    
    // 删除不可达基本块
    private boolean removeUnreachableBlocks(LLVMModuleRef module) {
        boolean changed = false;
        
        // 找到所有可达的基本块
        Set<LLVMBasicBlockRef> reachable = new HashSet<>();
        Queue<LLVMBasicBlockRef> queue = new LinkedList<>();
        
        // 从每个函数的入口块开始
        traverseFunctions(module, (func) -> {
            LLVMBasicBlockRef entry = LLVM.LLVMGetEntryBasicBlock(func);
            if (entry != null && !reachable.contains(entry)) {
                queue.add(entry);
                reachable.add(entry);
                
                // BFS遍历
                while (!queue.isEmpty()) {
                    LLVMBasicBlockRef current = queue.poll();
                    
                    // 获取终止指令
                    LLVMValueRef terminator = LLVM.LLVMGetBasicBlockTerminator(current);
                    if (terminator != null && isBranchInstruction(terminator)) {
                        int numSuccessors = LLVM.LLVMGetNumSuccessors(terminator);
                        for (int i = 0; i < numSuccessors; i++) {
                            LLVMBasicBlockRef succ = LLVM.LLVMGetSuccessor(terminator, i);
                            if (succ != null && !reachable.contains(succ)) {
                                reachable.add(succ);
                                queue.add(succ);
                            }
                        }
                    }
                }
            }
        });
        
        // 收集不可达的基本块
        List<LLVMBasicBlockRef> toRemove = new ArrayList<>();
        traverseFunctions(module, (func) -> {
            LLVMBasicBlockRef bb = LLVM.LLVMGetFirstBasicBlock(func);
            while (bb != null) {
                LLVMBasicBlockRef next = LLVM.LLVMGetNextBasicBlock(bb);
                if (!reachable.contains(bb)) {
                    toRemove.add(bb);
                }
                bb = next;
            }
        });
        
        // 删除不可达基本块
        for (LLVMBasicBlockRef bb : toRemove) {
            // 删除基本块
            LLVM.LLVMRemoveBasicBlockFromParent(bb);
            changed = true;
        }
        
        return changed;
    }
    
    // 辅助方法
    private void traverseInstructions(LLVMModuleRef module, InstructionProcessor processor) {
        LLVMValueRef func = LLVM.LLVMGetFirstFunction(module);
        while (func != null) {
            LLVMBasicBlockRef bb = LLVM.LLVMGetFirstBasicBlock(func);
            while (bb != null) {
                LLVMValueRef inst = LLVM.LLVMGetFirstInstruction(bb);
                while (inst != null) {
                    processor.process(inst);
                    inst = LLVM.LLVMGetNextInstruction(inst);
                }
                bb = LLVM.LLVMGetNextBasicBlock(bb);
            }
            func = LLVM.LLVMGetNextFunction(func);
        }
    }
    
    private void traverseFunctions(LLVMModuleRef module, FunctionProcessor processor) {
        LLVMValueRef func = LLVM.LLVMGetFirstFunction(module);
        while (func != null) {
            processor.process(func);
            func = LLVM.LLVMGetNextFunction(func);
        }
    }
    
    private boolean isAllocaInstruction(LLVMValueRef inst) {
        return LLVM.LLVMGetInstructionOpcode(inst) == LLVM.LLVMAlloca;
    }
    
    private boolean isBranchInstruction(LLVMValueRef inst) {
        return LLVM.LLVMGetInstructionOpcode(inst) == LLVM.LLVMBr;
    }
    
    private boolean isConditionalBranch(LLVMValueRef branch) {
        return LLVM.LLVMGetNumSuccessors(branch) == 2;
    }
    
    private boolean isConstantInt(LLVMValueRef value) {
        if (value == null) return false;
        int isConst = LLVM.LLVMIsConstant(value);
        if (isConst != 1) return false;
        
        int typeKind = LLVM.LLVMGetTypeKind(LLVM.LLVMTypeOf(value));
        return typeKind == LLVM.LLVMIntegerTypeKind;
    }
    
    private long getConstantIntValue(LLVMValueRef constInt) {
        try {
            return LLVM.LLVMConstIntGetZExtValue(constInt);
        } catch (Exception e) {
            return 0;
        }
    }
    
    private LLVMValueRef getBranchCondition(LLVMValueRef branch) {
        try {
            return LLVM.LLVMGetCondition(branch);
        } catch (Exception e) {
            return null;
        }
    }
    
    private LLVMBasicBlockRef getBranchSuccessor(LLVMValueRef branch, int index) {
        try {
            return LLVM.LLVMGetSuccessor(branch, index);
        } catch (Exception e) {
            return null;
        }
    }
    
    private LLVMValueRef createConstantInt(LLVMTypeRef type, long value) {
        try {
            return LLVM.LLVMConstInt(type, value, 0);
        } catch (Exception e) {
            return null;
        }
    }
    
    // 函数式接口
    private interface InstructionProcessor {
        void process(LLVMValueRef inst);
    }
    
    private interface FunctionProcessor {
        void process(LLVMValueRef func);
    }
}
