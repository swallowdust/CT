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
        
        // 构建控制流图
        ControlFlowGraph cfg = buildControlFlowGraph(module);
        
        // 常量传播工作流
        ConstantPropagator propagator = new ConstantPropagator(cfg);
        Map<LLVMValueRef, ConstantValue> constantValues = propagator.analyze();
        
        // 应用常量替换
        List<LLVMValueRef> toRemove = new ArrayList<>();
        
        traverseInstructions(module, (inst) -> {
            if (constantValues.containsKey(inst)) {
                ConstantValue constVal = constantValues.get(inst);
                if (constVal.isConstant()) {
                    // 创建常量
                    LLVMTypeRef type = LLVM.LLVMTypeOf(inst);
                    LLVMValueRef constInst = createConstantInt(type, constVal.getValue());
                    
                    // 替换所有使用
                    LLVM.LLVMReplaceAllUsesWith(inst, constInst);
                    toRemove.add(inst);
                    changed = true;
                }
            }
        });
        
        // 删除被替换的指令
        for (LLVMValueRef inst : toRemove) {
            LLVM.LLVMInstructionEraseFromParent(inst);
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
            // 删除store指令（如果有）
            deleteStoreInstructionsForAlloca(alloca, module);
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
        
        // 3. 删除冗余跳转
        changed |= removeRedundantBranches(module);
        
        return changed;
    }
    
    // 简化条件分支
    private boolean simplifyConditionalBranches(LLVMModuleRef module) {
        boolean changed = false;
        List<LLVMValueRef> branchesToReplace = new ArrayList<>();
        
        traverseInstructions(module, (inst) -> {
            if (isBranchInstruction(inst) && isConditionalBranch(inst)) {
                LLVMValueRef cond = getBranchCondition(inst);
                if (isConstantInt(cond)) {
                    long condValue = getConstantIntValue(cond);
                    boolean isTrue = condValue != 0;
                    
                    // 记录需要简化的分支
                    branchesToReplace.add(inst);
                }
            }
        });
        
        // 简化分支
        for (LLVMValueRef branch : branchesToReplace) {
            LLVMValueRef cond = getBranchCondition(branch);
            long condValue = getConstantIntValue(cond);
            boolean isTrue = condValue != 0;
            
            // 获取目标基本块
            LLVMBasicBlockRef trueBB = getBranchSuccessor(branch, 0);
            LLVMBasicBlockRef falseBB = getBranchSuccessor(branch, 1);
            
            // 选择目标
            LLVMBasicBlockRef targetBB = isTrue ? trueBB : falseBB;
            
            // 创建无条件分支
            LLVMValueRef newBranch = createUnconditionalBranch(targetBB);
            
            // 替换指令
            replaceInstruction(branch, newBranch);
            
            changed = true;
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
            if (entry != null) {
                queue.add(entry);
                reachable.add(entry);
            }
        });
        
        // BFS遍历
        while (!queue.isEmpty()) {
            LLVMBasicBlockRef current = queue.poll();
            
            // 获取终止指令
            LLVMValueRef terminator = LLVM.LLVMGetBasicBlockTerminator(current);
            if (terminator != null && isBranchInstruction(terminator)) {
                int numSuccessors = LLVM.LLVMGetNumSuccessors(terminator);
                for (int i = 0; i < numSuccessors; i++) {
                    LLVMBasicBlockRef succ = LLVM.LLVMGetSuccessor(terminator, i);
                    if (!reachable.contains(succ)) {
                        reachable.add(succ);
                        queue.add(succ);
                    }
                }
            }
        }
        
        // 收集不可达的基本块
        List<LLVMBasicBlockRef> toRemove = new ArrayList<>();
        traverseFunctions(module, (func) -> {
            LLVMBasicBlockRef bb = LLVM.LLVMGetFirstBasicBlock(func);
            while (bb != null) {
                if (!reachable.contains(bb)) {
                    toRemove.add(bb);
                }
                bb = LLVM.LLVMGetNextBasicBlock(bb);
            }
        });
        
        // 删除不可达基本块
        for (LLVMBasicBlockRef bb : toRemove) {
            // 先删除基本块中的指令
            LLVMValueRef inst = LLVM.LLVMGetFirstInstruction(bb);
            while (inst != null) {
                LLVMValueRef next = LLVM.LLVMGetNextInstruction(inst);
                LLVM.LLVMInstructionEraseFromParent(inst);
                inst = next;
            }
            
            // 删除基本块
            LLVM.LLVMRemoveBasicBlockFromParent(bb);
            changed = true;
        }
        
        return changed;
    }
    
    // 删除冗余跳转
    private boolean removeRedundantBranches(LLVMModuleRef module) {
        boolean changed = false;
        
        traverseFunctions(module, (func) -> {
            LLVMBasicBlockRef bb = LLVM.LLVMGetFirstBasicBlock(func);
            while (bb != null) {
                LLVMValueRef terminator = LLVM.LLVMGetBasicBlockTerminator(bb);
                if (terminator != null && isBranchInstruction(terminator)) {
                    // 如果是无条件分支
                    if (!isConditionalBranch(terminator)) {
                        LLVMBasicBlockRef target = getBranchSuccessor(terminator, 0);
                        
                        // 如果目标块只有这一个前驱，可以合并
                        if (getPredecessorCount(target) == 1) {
                            // 合并基本块
                            mergeBlocks(bb, target);
                            changed = true;
                        }
                    }
                }
                bb = LLVM.LLVMGetNextBasicBlock(bb);
            }
        });
        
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
        return LLVM.LLVMIsConstant(value) == 1 && 
               LLVM.LLVMGetTypeKind(LLVM.LLVMTypeOf(value)) == LLVM.LLVMIntegerTypeKind;
    }
    
    private long getConstantIntValue(LLVMValueRef constInt) {
        return LLVM.LLVMConstIntGetZExtValue(constInt);
    }
    
    private LLVMValueRef getBranchCondition(LLVMValueRef branch) {
        return LLVM.LLVMGetCondition(branch);
    }
    
    private LLVMBasicBlockRef getBranchSuccessor(LLVMValueRef branch, int index) {
        return LLVM.LLVMGetSuccessor(branch, index);
    }
    
    private LLVMValueRef createConstantInt(LLVMTypeRef type, long value) {
        return LLVM.LLVMConstInt(type, value, 0);
    }
    
    private LLVMValueRef createUnconditionalBranch(LLVMBasicBlockRef target) {
        return LLVM.LLVMBuildBr(null, target); // 需要builder上下文
    }
    
    private int getPredecessorCount(LLVMBasicBlockRef bb) {
        int count = 0;
        LLVMValueRef pred = LLVM.LLVMGetFirstBasicBlock(LLVM.LLVMGetBasicBlockParent(bb));
        while (pred != null) {
            LLVMValueRef terminator = LLVM.LLVMGetBasicBlockTerminator(pred);
            if (terminator != null && isBranchInstruction(terminator)) {
                int numSuccessors = LLVM.LLVMGetNumSuccessors(terminator);
                for (int i = 0; i < numSuccessors; i++) {
                    if (LLVM.LLVMGetSuccessor(terminator, i) == bb) {
                        count++;
                    }
                }
            }
            pred = LLVM.LLVMGetNextBasicBlock(pred);
        }
        return count;
    }
    
    // 控制流图构建
    private ControlFlowGraph buildControlFlowGraph(LLVMModuleRef module) {
        ControlFlowGraph cfg = new ControlFlowGraph();
        
        traverseFunctions(module, (func) -> {
            LLVMBasicBlockRef bb = LLVM.LLVMGetFirstBasicBlock(func);
            while (bb != null) {
                // 获取基本块中的指令
                LLVMValueRef inst = LLVM.LLVMGetFirstInstruction(bb);
                while (inst != null) {
                    // 记录指令和基本块的映射
                    cfg.addInstruction(bb, inst);
                    
                    // 对于分支指令，添加边
                    if (isBranchInstruction(inst)) {
                        int numSuccessors = LLVM.LLVMGetNumSuccessors(inst);
                        for (int i = 0; i < numSuccessors; i++) {
                            LLVMBasicBlockRef succ = LLVM.LLVMGetSuccessor(inst, i);
                            cfg.addEdge(bb, succ);
                        }
                    }
                    
                    inst = LLVM.LLVMGetNextInstruction(inst);
                }
                bb = LLVM.LLVMGetNextBasicBlock(bb);
            }
        });
        
        return cfg;
    }
    
    // 常量传播分析
    private static class ConstantPropagator {
        private final ControlFlowGraph cfg;
        private final Map<LLVMValueRef, ConstantValue> values = new HashMap<>();
        
        public ConstantPropagator(ControlFlowGraph cfg) {
            this.cfg = cfg;
        }
        
        public Map<LLVMValueRef, ConstantValue> analyze() {
            // Worklist算法
            Set<LLVMBasicBlockRef> worklist = new HashSet<>(cfg.getBasicBlocks());
            
            while (!worklist.isEmpty()) {
                LLVMBasicBlockRef bb = worklist.iterator().next();
                worklist.remove(bb);
                
                // 计算in值
                ConstantValue inVal = ConstantValue.UNDEF;
                for (LLVMBasicBlockRef pred : cfg.getPredecessors(bb)) {
                    inVal = meet(inVal, getOutValue(pred));
                }
                
                // transfer函数
                ConstantValue outVal = transfer(bb, inVal);
                setOutValue(bb, outVal);
                
                // 如果out值变化，将后继加入worklist
                if (!outVal.equals(getOutValue(bb))) {
                    worklist.addAll(cfg.getSuccessors(bb));
                }
            }
            
            return values;
        }
        
        private ConstantValue transfer(LLVMBasicBlockRef bb, ConstantValue inVal) {
            ConstantValue current = inVal;
            
            for (LLVMValueRef inst : cfg.getInstructions(bb)) {
                // 处理不同类型的指令
                int opcode = LLVM.LLVMGetInstructionOpcode(inst);
                
                switch (opcode) {
                    case LLVM.LLVMStore:
                        // 存储指令
                        break;
                    case LLVM.LLVMLoad:
                        // 加载指令
                        break;
                    case LLVM.LLVMAdd:
                    case LLVM.LLVMSub:
                    case LLVM.LLVMMul:
                        // 二元运算
                        break;
                }
            }
            
            return current;
        }
        
        private ConstantValue meet(ConstantValue x, ConstantValue y) {
            if (x.equals(y)) return x;
            if (x.isUndef()) return y;
            if (y.isUndef()) return x;
            return ConstantValue.NAC;
        }
    }
    
    // 常量值表示
    private static class ConstantValue {
        public static final ConstantValue UNDEF = new ConstantValue(0, false, true, false);
        public static final ConstantValue NAC = new ConstantValue(0, false, false, true);
        
        private final long value;
        private final boolean isConstant;
        private final boolean isUndef;
        private final boolean isNAC;
        
        public ConstantValue(long value, boolean isConstant, boolean isUndef, boolean isNAC) {
            this.value = value;
            this.isConstant = isConstant;
            this.isUndef = isUndef;
            this.isNAC = isNAC;
        }
        
        public boolean isConstant() { return isConstant; }
        public boolean isUndef() { return isUndef; }
        public boolean isNAC() { return isNAC; }
        public long getValue() { return value; }
    }
    
    // 控制流图
    private static class ControlFlowGraph {
        private final Map<LLVMBasicBlockRef, List<LLVMValueRef>> instructions = new HashMap<>();
        private final Map<LLVMBasicBlockRef, Set<LLVMBasicBlockRef>> successors = new HashMap<>();
        private final Map<LLVMBasicBlockRef, Set<LLVMBasicBlockRef>> predecessors = new HashMap<>();
        
        public void addInstruction(LLVMBasicBlockRef bb, LLVMValueRef inst) {
            instructions.computeIfAbsent(bb, k -> new ArrayList<>()).add(inst);
        }
        
        public void addEdge(LLVMBasicBlockRef from, LLVMBasicBlockRef to) {
            successors.computeIfAbsent(from, k -> new HashSet<>()).add(to);
            predecessors.computeIfAbsent(to, k -> new HashSet<>()).add(from);
        }
        
        public Set<LLVMBasicBlockRef> getBasicBlocks() {
            return instructions.keySet();
        }
        
        public Set<LLVMBasicBlockRef> getSuccessors(LLVMBasicBlockRef bb) {
            return successors.getOrDefault(bb, Collections.emptySet());
        }
        
        public Set<LLVMBasicBlockRef> getPredecessors(LLVMBasicBlockRef bb) {
            return predecessors.getOrDefault(bb, Collections.emptySet());
        }
        
        public List<LLVMValueRef> getInstructions(LLVMBasicBlockRef bb) {
            return instructions.getOrDefault(bb, Collections.emptyList());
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
