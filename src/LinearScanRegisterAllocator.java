// LinearScanRegisterAllocator.java
package compiler;

import java.util.*;
import java.io.*;

public class LinearScanRegisterAllocator implements RegisterAllocator {
    // 可用寄存器
    private List<String> availableRegs = Arrays.asList(
        "t0", "t1", "t2", "t3", "t4", "t5", "t6"
    );
    
    // 活跃区间
    static class LiveInterval {
        String varName;
        int start;
        int end;
        boolean isPointer;
        String reg;  // 分配的寄存器
        int stackOffset;  // 栈偏移（如果溢出）
        
        LiveInterval(String varName, int start, int end, boolean isPointer) {
            this.varName = varName;
            this.start = start;
            this.end = end;
            this.isPointer = isPointer;
            this.reg = null;
            this.stackOffset = -1;
        }
    }
    
    private List<LiveInterval> intervals = new ArrayList<>();
    private Map<String, LiveInterval> varToInterval = new HashMap<>();
    private Map<String, String> varToReg = new HashMap<>();
    private Map<String, Integer> varToStackOffset = new HashMap<>();
    private Set<String> spilledVars = new HashSet<>();
    private int currentOffset = 0;
    private int instructionCount = 0;
    
    @Override
    public void allocate(String varName, boolean isPointer) {
        // 记录活跃区间
        if (!varToInterval.containsKey(varName)) {
            LiveInterval interval = new LiveInterval(varName, instructionCount, 
                                                     instructionCount, isPointer);
            intervals.add(interval);
            varToInterval.put(varName, interval);
        } else {
            // 更新结束点
            LiveInterval interval = varToInterval.get(varName);
            interval.end = instructionCount;
        }
        
        instructionCount++;
    }
    
    public void performLinearScan() {
        // 按开始点排序
        intervals.sort(Comparator.comparingInt(i -> i.start));
        
        // 活跃区间列表
        List<LiveInterval> active = new ArrayList<>();
        
        for (LiveInterval current : intervals) {
            // 释放已结束的区间
            expireOldIntervals(current, active);
            
            if (active.size() >= availableRegs.size()) {
                // 寄存器不足，需要溢出
                spillAtInterval(current, active);
            } else {
                // 分配寄存器
                String reg = availableRegs.get(active.size());
                current.reg = reg;
                varToReg.put(current.varName, reg);
                active.add(current);
                active.sort(Comparator.comparingInt(i -> i.end));
            }
        }
        
        // 为溢出变量分配栈空间
        for (LiveInterval interval : intervals) {
            if (interval.reg == null) {
                // 溢出到栈
                currentOffset += 4;
                interval.stackOffset = currentOffset;
                varToStackOffset.put(interval.varName, currentOffset);
                spilledVars.add(interval.varName);
            }
        }
    }
    
    private void expireOldIntervals(LiveInterval current, List<LiveInterval> active) {
        Iterator<LiveInterval> it = active.iterator();
        while (it.hasNext()) {
            LiveInterval interval = it.next();
            if (interval.end >= current.start) {
                break;
            }
            it.remove();
            // 寄存器可以重用
        }
    }
    
    private void spillAtInterval(LiveInterval current, List<LiveInterval> active) {
        LiveInterval spill = active.get(active.size() - 1);
        if (spill.end > current.end) {
            // 溢出spill
            spill.reg = null;
            spilledVars.add(spill.varName);
            current.reg = spill.reg;
            varToReg.put(current.varName, current.reg);
            
            // 从active中移除spill，添加current
            active.remove(active.size() - 1);
            active.add(current);
            active.sort(Comparator.comparingInt(i -> i.end));
        } else {
            // 溢出current
            spilledVars.add(current.varName);
        }
    }
    
    @Override
    public int getStackSize() {
        // 包括溢出变量和保存的寄存器
        int size = currentOffset;
        if (size % 16 != 0) {
            size = ((size / 16) + 1) * 16;
        }
        return size;
    }
    
    @Override
    public String loadValue(String varName, String preferredReg, StringBuilder code) {
        if (varToReg.containsKey(varName)) {
            // 在寄存器中
            String reg = varToReg.get(varName);
            return reg;
        } else if (varToStackOffset.containsKey(varName)) {
            // 在栈上
            String reg = allocateTempRegister();
            int offset = varToStackOffset.get(varName);
            code.append("  lw ").append(reg).append(", -").append(offset).append("(sp)\n");
            return reg;
        }
        
        // 默认返回t0
        return "t0";
    }
    
    @Override
    public void storeValue(String varName, String reg, StringBuilder code) {
        if (varToReg.containsKey(varName)) {
            // 变量在寄存器中，直接使用
            // 不需要存储
        } else if (varToStackOffset.containsKey(varName)) {
            // 变量在栈上
            int offset = varToStackOffset.get(varName);
            code.append("  sw ").append(reg).append(", -").append(offset).append("(sp)\n");
        }
    }
    
    @Override
    public String getVariableAddress(String varName, String preferredReg, StringBuilder code) {
        String reg = allocateTempRegister();
        
        if (varToStackOffset.containsKey(varName)) {
            int offset = varToStackOffset.get(varName);
            code.append("  addi ").append(reg).append(", sp, -").append(offset).append("\n");
        } else {
            // 变量在寄存器中，需要先保存到栈
            currentOffset += 4;
            varToStackOffset.put(varName, currentOffset);
            code.append("  sw ").append(preferredReg).append(", -").append(currentOffset).append("(sp)\n");
            code.append("  addi ").append(reg).append(", sp, -").append(currentOffset).append("\n");
        }
        
        return reg;
    }
    
    @Override
    public String allocateTempRegister() {
        // 简单实现：轮流使用寄存器
        return "t0";
    }
    
    @Override
    public void freeTempRegister(String reg) {
        // 简单实现：不管理临时寄存器
    }
}
