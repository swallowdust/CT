import org.llvm4j.llvm4j.*;
import org.llvm4j.llvm4j.enums.IntPredicate;
import org.llvm4j.optional.Option;
import java.util.*;

public class DeadCodeEliminationPass implements Pass {
    
    @Override
    public boolean run(Module module) {
        boolean changed = false;
        
        for (Function function : module.getFunctions()) {
            changed |= eliminateUnreachableBlocks(function);
            changed |= eliminateRedundantBranches(function);
        }
        
        return changed;
    }
    
    private boolean eliminateUnreachableBlocks(Function function) {
        // 构建基本块级别的CFG
        Map<BasicBlock, Set<BasicBlock>> successors = new HashMap<>();
        Map<BasicBlock, Set<BasicBlock>> predecessors = new HashMap<>();
        
        for (BasicBlock bb : function.getBasicBlocks()) {
            successors.put(bb, new HashSet<>());
            predecessors.put(bb, new HashSet<>());
        }
        
        for (BasicBlock bb : function.getBasicBlocks()) {
            Instruction terminator = bb.getTerminator();
            if (terminator != null) {
                for (BasicBlock succBB : terminator.getSuccessors()) {
                    successors.get(bb).add(succBB);
                    predecessors.get(succBB).add(bb);
                }
            }
        }
        
        // 找到从入口块可达的所有基本块
        BasicBlock entryBlock = function.getEntryBlock();
        Set<BasicBlock> reachable = new HashSet<>();
        Queue<BasicBlock> queue = new LinkedList<>();
        
        if (entryBlock != null) {
            reachable.add(entryBlock);
            queue.add(entryBlock);
        }
        
        while (!queue.isEmpty()) {
            BasicBlock bb = queue.poll();
            for (BasicBlock succ : successors.get(bb)) {
                if (!reachable.contains(succ)) {
                    reachable.add(succ);
                    queue.add(succ);
                }
            }
        }
        
        // 删除不可达的基本块
        List<BasicBlock> toRemove = new ArrayList<>();
        for (BasicBlock bb : function.getBasicBlocks()) {
            if (!reachable.contains(bb)) {
                toRemove.add(bb);
            }
        }
        
        for (BasicBlock bb : toRemove) {
            // 删除基本块中的所有指令
            List<Instruction> instructions = new ArrayList<>();
            for (Instruction inst : bb.getInstructions()) {
                instructions.add(inst);
            }
            for (Instruction inst : instructions) {
                inst.eraseFromParent();
            }
            // 从函数中移除基本块
            bb.eraseFromParent();
        }
        
        return !toRemove.isEmpty();
    }
    
    private boolean eliminateRedundantBranches(Function function) {
        boolean changed = false;
        
        for (BasicBlock bb : function.getBasicBlocks()) {
            Instruction terminator = bb.getTerminator();
            if (terminator != null && terminator.getOpcode() == Instruction.Opcode.Br) {
                // 条件跳转
                if (terminator.getNumOperands() == 3) {
                    Value cond = terminator.getOperand(0);
                    
                    // 检查条件是否为常量
                    if (cond instanceof ConstantInt) {
                        ConstantInt constCond = (ConstantInt) cond;
                        boolean condValue = constCond.getValue() != 0;
                        
                        // 获取目标基本块
                        BasicBlock trueBB = (BasicBlock) terminator.getOperand(1);
                        BasicBlock falseBB = (BasicBlock) terminator.getOperand(2);
                        BasicBlock targetBB = condValue ? trueBB : falseBB;
                        
                        // 创建无条件跳转
                        Context context = function.getContext();
                        IRBuilder builder = context.newIRBuilder();
                        builder.positionAfter(bb);
                        builder.buildBr(targetBB);
                        
                        // 删除原条件跳转
                        terminator.eraseFromParent();
                        changed = true;
                    }
                }
            }
        }
        
        return changed;
    }
}
