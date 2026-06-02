import org.llvm4j.llvm4j.*;
import org.llvm4j.llvm4j.enums.IntPredicate;
import org.llvm4j.llvm4j.enums.WrapSemantics;
import org.llvm4j.optional.Option;
import java.util.*;

public class ConstantPropagationPass implements Pass {
    
    enum LatticeValue {
        UNDEF, CONST, NAC
    }
    
    static class ValueInfo {
        LatticeValue type;
        long constValue;
        
        ValueInfo() {
            this.type = LatticeValue.UNDEF;
        }
        
        ValueInfo(LatticeValue type) {
            this.type = type;
        }
        
        ValueInfo(long constValue) {
            this.type = LatticeValue.CONST;
            this.constValue = constValue;
        }
        
        boolean isConst() { return type == LatticeValue.CONST; }
        boolean isNAC() { return type == LatticeValue.NAC; }
        boolean isUndef() { return type == LatticeValue.UNDEF; }
    }
    
    @Override
    public boolean run(Module module) {
        boolean changed = false;
        
        for (Function function : module.getFunctions()) {
            changed |= runOnFunction(function);
        }
        
        return changed;
    }
    
    private boolean runOnFunction(Function function) {
        // 构建控制流图
        Map<Instruction, Set<Instruction>> successors = new HashMap<>();
        Map<Instruction, Set<Instruction>> predecessors = new HashMap<>();
        Map<Instruction, Map<Value, ValueInfo>> in = new HashMap<>();
        Map<Instruction, Map<Value, ValueInfo>> out = new HashMap<>();
        
        // 收集所有指令
        List<Instruction> allInstructions = new ArrayList<>();
        for (BasicBlock bb : function.getBasicBlocks()) {
            for (Instruction inst : bb.getInstructions()) {
                allInstructions.add(inst);
                successors.put(inst, new HashSet<>());
                predecessors.put(inst, new HashSet<>());
                in.put(inst, new HashMap<>());
                out.put(inst, new HashMap<>());
            }
        }
        
        // 构建控制流边
        buildCFG(function, successors, predecessors);
        
        // 初始化全局变量
        Map<Value, ValueInfo> globalInit = new HashMap<>();
        for (GlobalVariable global : module.getGlobals()) {
            if (global.hasInitializer()) {
                Constant initValue = global.getInitializer();
                if (initValue instanceof ConstantInt) {
                    long val = ((ConstantInt) initValue).getValue();
                    globalInit.put(global, new ValueInfo(val));
                }
            }
        }
        
        // Worklist 算法
        Queue<Instruction> worklist = new LinkedList<>(allInstructions);
        
        while (!worklist.isEmpty()) {
            Instruction inst = worklist.poll();
            Map<Value, ValueInfo> oldOut = new HashMap<>(out.get(inst));
            
            // meet 操作：in[inst] = meet{ out[p] | p ∈ predecessors[inst] }
            Map<Value, ValueInfo> inVals = in.get(inst);
            inVals.clear();
            
            boolean firstPred = true;
            for (Instruction pred : predecessors.get(inst)) {
                Map<Value, ValueInfo> predOut = out.get(pred);
                if (firstPred) {
                    inVals.putAll(predOut);
                    firstPred = false;
                } else {
                    // 对每个变量进行meet
                    for (Map.Entry<Value, ValueInfo> entry : inVals.entrySet()) {
                        Value var = entry.getKey();
                        ValueInfo valIn = entry.getValue();
                        ValueInfo valPred = predOut.get(var);
                        if (valPred != null) {
                            entry.setValue(meet(valIn, valPred));
                        } else {
                            entry.setValue(meet(valIn, new ValueInfo(LatticeValue.UNDEF)));
                        }
                    }
                    // 处理pred中有而in中没有的变量
                    for (Map.Entry<Value, ValueInfo> entry : predOut.entrySet()) {
                        if (!inVals.containsKey(entry.getKey())) {
                            inVals.put(entry.getKey(), meet(new ValueInfo(LatticeValue.UNDEF), entry.getValue()));
                        }
                    }
                }
            }
            
            if (predecessors.get(inst).isEmpty()) {
                inVals.putAll(globalInit);
            }
            
            // transfer 操作
            Map<Value, ValueInfo> outVals = out.get(inst);
            outVals.clear();
            outVals.putAll(inVals);
            transfer(inst, outVals);
            
            // 如果输出发生变化，将后继加入worklist
            if (!outVals.equals(oldOut)) {
                worklist.addAll(successors.get(inst));
            }
        }
        
        // 应用常量传播优化
        List<Instruction> toRemove = new ArrayList<>();
        for (Instruction inst : allInstructions) {
            Map<Value, ValueInfo> outVals = out.get(inst);
            
            // 检查指令的结果是否为常量
            if (inst.getNumOperands() > 0 && inst.getType() instanceof IntegerType) {
                Value result = inst;
                ValueInfo info = outVals.get(result);
                if (info != null && info.isConst()) {
                    // 创建常量值
                    ConstantInt constVal = inst.getParent().getParent().getContext()
                        .getConstantInt((IntegerType) inst.getType(), info.constValue);
                    
                    // 替换所有使用点
                    for (User user : new ArrayList<>(result.getUsers())) {
                        if (user instanceof Instruction) {
                            Instruction userInst = (Instruction) user;
                            for (int i = 0; i < userInst.getNumOperands(); i++) {
                                if (userInst.getOperand(i) == result) {
                                    userInst.setOperand(i, constVal);
                                }
                            }
                        }
                    }
                    
                    toRemove.add(inst);
                }
            }
        }
        
        // 删除被替换的指令
        for (Instruction inst : toRemove) {
            inst.eraseFromParent();
        }
        
        return !toRemove.isEmpty();
    }
    
    private void buildCFG(Function function, 
                         Map<Instruction, Set<Instruction>> successors,
                         Map<Instruction, Set<Instruction>> predecessors) {
        // 构建基本块内的线性控制流
        for (BasicBlock bb : function.getBasicBlocks()) {
            List<Instruction> instructions = new ArrayList<>();
            for (Instruction inst : bb.getInstructions()) {
                instructions.add(inst);
            }
            
            // 基本块内的顺序边
            for (int i = 0; i < instructions.size() - 1; i++) {
                Instruction current = instructions.get(i);
                Instruction next = instructions.get(i + 1);
                successors.get(current).add(next);
                predecessors.get(next).add(current);
            }
        }
        
        // 构建基本块间的控制流
        for (BasicBlock bb : function.getBasicBlocks()) {
            Instruction terminator = bb.getTerminator();
            if (terminator != null) {
                // 获取后继基本块
                for (BasicBlock succBB : terminator.getSuccessors()) {
                    Instruction firstInst = succBB.getFirstInstruction();
                    if (firstInst != null) {
                        successors.get(terminator).add(firstInst);
                        predecessors.get(firstInst).add(terminator);
                    }
                }
            }
        }
    }
    
    private ValueInfo meet(ValueInfo v1, ValueInfo v2) {
        if (v1.type == v2.type) {
            if (v1.type == LatticeValue.CONST && v1.constValue == v2.constValue) {
                return v1;
            } else if (v1.type != LatticeValue.CONST) {
                return v1;
            }
        }
        if (v1.type == LatticeValue.UNDEF) return v2;
        if (v2.type == LatticeValue.UNDEF) return v1;
        return new ValueInfo(LatticeValue.NAC);
    }
    
    private void transfer(Instruction inst, Map<Value, ValueInfo> vals) {
        switch (inst.getOpcode()) {
            case Alloca:
                // alloca 指令，初始值为UNDEF
                vals.put(inst, new ValueInfo(LatticeValue.UNDEF));
                break;
                
            case Store:
                // store value, ptr
                Value value = inst.getOperand(0);
                Value ptr = inst.getOperand(1);
                ValueInfo valueInfo = vals.get(value);
                if (valueInfo != null && valueInfo.isConst()) {
                    vals.put(ptr, new ValueInfo(valueInfo.constValue));
                } else if (valueInfo != null && valueInfo.isNAC()) {
                    vals.put(ptr, new ValueInfo(LatticeValue.NAC));
                } else {
                    vals.put(ptr, new ValueInfo(LatticeValue.UNDEF));
                }
                break;
                
            case Load:
                // result = load ptr
                Value result = inst;
                Value loadPtr = inst.getOperand(0);
                ValueInfo ptrInfo = vals.get(loadPtr);
                vals.put(result, ptrInfo != null ? ptrInfo : new ValueInfo(LatticeValue.UNDEF));
                break;
                
            case Add:
            case Sub:
            case Mul:
            case SDiv:
            case SRem:
                // 二元运算
                Value lhs = inst.getOperand(0);
                Value rhs = inst.getOperand(1);
                ValueInfo lhsInfo = vals.get(lhs);
                ValueInfo rhsInfo = vals.get(rhs);
                
                if (lhsInfo != null && lhsInfo.isConst() && rhsInfo != null && rhsInfo.isConst()) {
                    long resultVal = computeBinaryOp(inst.getOpcode(), lhsInfo.constValue, rhsInfo.constValue);
                    vals.put(inst, new ValueInfo(resultVal));
                } else if ((lhsInfo != null && lhsInfo.isNAC()) || (rhsInfo != null && rhsInfo.isNAC())) {
                    vals.put(inst, new ValueInfo(LatticeValue.NAC));
                } else {
                    vals.put(inst, new ValueInfo(LatticeValue.UNDEF));
                }
                break;
                
            default:
                // 其他指令设为NAC
                if (!(inst.getType() instanceof VoidType)) {
                    vals.put(inst, new ValueInfo(LatticeValue.NAC));
                }
                break;
        }
    }
    
    private long computeBinaryOp(Instruction.Opcode opcode, long lhs, long rhs) {
        switch (opcode) {
            case Add: return lhs + rhs;
            case Sub: return lhs - rhs;
            case Mul: return lhs * rhs;
            case SDiv: return rhs != 0 ? lhs / rhs : 0;
            case SRem: return rhs != 0 ? lhs % rhs : 0;
            default: return 0;
        }
    }
}
