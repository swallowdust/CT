import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class UnusedVariableEliminationPass implements Pass {
    
    @Override
    public boolean run(Module module) {
        boolean changed = false;
        
        for (Function function : module.getFunctions()) {
            changed |= eliminateUnusedVariables(function);
        }
        
        return changed;
    }
    
    private boolean eliminateUnusedVariables(Function function) {
        Map<Value, Integer> useCount = new HashMap<>();
        Map<Instruction, Value> storePtrs = new HashMap<>();
        Map<Instruction, Value> loadPtrs = new HashMap<>();
        
        // 第一次遍历：收集使用信息
        for (BasicBlock bb : function.getBasicBlocks()) {
            for (Instruction inst : bb.getInstructions()) {
                switch (inst.getOpcode()) {
                    case Alloca:
                        // 局部变量定义
                        useCount.put(inst, 0);
                        break;
                        
                    case Store:
                        // store value, ptr
                        Value ptr = inst.getOperand(1);
                        storePtrs.put(inst, ptr);
                        useCount.put(ptr, useCount.getOrDefault(ptr, 0) + 1);
                        break;
                        
                    case Load:
                        // result = load ptr
                        Value loadPtr = inst.getOperand(0);
                        loadPtrs.put(inst, loadPtr);
                        useCount.put(loadPtr, useCount.getOrDefault(loadPtr, 0) + 1);
                        break;
                        
                    default:
                        // 其他指令：统计操作数的使用
                        for (int i = 0; i < inst.getNumOperands(); i++) {
                            Value operand = inst.getOperand(i);
                            if (useCount.containsKey(operand)) {
                                useCount.put(operand, useCount.get(operand) + 1);
                            }
                        }
                        break;
                }
            }
        }
        
        // 第二次遍历：删除未使用的变量
        List<Instruction> toRemove = new ArrayList<>();
        
        for (Map.Entry<Value, Integer> entry : useCount.entrySet()) {
            if (entry.getValue() == 0 && entry.getKey() instanceof Instruction) {
                Instruction alloca = (Instruction) entry.getKey();
                
                // 删除对该alloca的所有store指令
                for (Map.Entry<Instruction, Value> storeEntry : storePtrs.entrySet()) {
                    if (storeEntry.getValue() == entry.getKey()) {
                        toRemove.add(storeEntry.getKey());
                    }
                }
                
                // 删除对该alloca的所有load指令
                for (Map.Entry<Instruction, Value> loadEntry : loadPtrs.entrySet()) {
                    if (loadEntry.getValue() == entry.getKey()) {
                        toRemove.add(loadEntry.getKey());
                    }
                }
                
                // 删除alloca指令本身
                toRemove.add(alloca);
            }
        }
        
        // 删除指令
        for (Instruction inst : toRemove) {
            inst.eraseFromParent();
        }
        
        return !toRemove.isEmpty();
    }
}
