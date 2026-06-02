// UnusedVariableEliminationPass.java
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class UnusedVariableEliminationPass implements Pass {
    
    @Override
    public boolean run(Module module) {
        boolean changed = false;
        
        for (Function function : module.getFunctions()) {
            changed |= runOnFunction(function);
        }
        
        return changed;
    }
    
    private boolean runOnFunction(Function function) {
        boolean changed = false;
        
        // 统计局部变量的定义和使用次数
        Map<Value, VariableInfo> varInfo = new HashMap<>();
        
        // 第一遍：收集信息
        for (BasicBlock bb : function.getBasicBlocks()) {
            for (Instruction inst : bb.getInstructions()) {
                // 处理alloca指令（变量定义）
                if (isa<AllocaInst>(inst)) {
                    AllocaInst alloca = cast<AllocaInst>(inst);
                    varInfo.put(alloca, new VariableInfo(alloca));
                }
                
                // 处理使用
                for (int i = 0; i < inst.getNumOperands(); i++) {
                    Value operand = inst.getOperand(i);
                    if (varInfo.containsKey(operand)) {
                        varInfo.get(operand).incrementUse();
                    }
                }
            }
        }
        
        // 第二遍：删除未使用的变量
        for (BasicBlock bb : function.getBasicBlocks()) {
            List<Instruction> toRemove = new ArrayList<>();
            
            for (Instruction inst : bb.getInstructions()) {
                if (isa<AllocaInst>(inst)) {
                    AllocaInst alloca = cast<AllocaInst>(inst);
                    VariableInfo info = varInfo.get(alloca);
                    if (info != null && info.getUseCount() == 0) {
                        // 未使用的变量
                        toRemove.add(inst);
                        changed = true;
                    }
                }
            }
            
            // 删除指令
            for (Instruction inst : toRemove) {
                inst.eraseFromParent();
            }
        }
        
        return changed;
    }
    
    private static class VariableInfo {
        private Value variable;
        private int useCount = 0;
        
        public VariableInfo(Value variable) {
            this.variable = variable;
        }
        
        public void incrementUse() {
            useCount++;
        }
        
        public int getUseCount() {
            return useCount;
        }
    }
}
