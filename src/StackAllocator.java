// StackAllocator.java
package compiler;

import java.util.*;
import java.io.*;

public class StackAllocator implements RegisterAllocator {
    private Map<String, Integer> varStackOffset;
    private Set<String> pointerVars;
    private int currentOffset;
    private List<String> tempRegs;
    private int nextTempReg;
    
    public StackAllocator() {
        this.varStackOffset = new HashMap<>();
        this.pointerVars = new HashSet<>();
        this.currentOffset = 0;
        this.tempRegs = Arrays.asList("t0", "t1", "t2", "t3", "t4", "t5", "t6");
        this.nextTempReg = 0;
    }
    
    @Override
    public void allocate(String varName, boolean isPointer) {
        if (!varStackOffset.containsKey(varName)) {
            currentOffset += 4;  // 每个变量4字节
            varStackOffset.put(varName, currentOffset);
            
            if (isPointer) {
                pointerVars.add(varName);
            }
        }
    }
    
    @Override
    public int getStackSize() {
        // 16字节对齐
        int size = currentOffset;
        if (size % 16 != 0) {
            size = ((size / 16) + 1) * 16;
        }
        return size;
    }
    
    @Override
    public String loadValue(String varName, String preferredReg, StringBuilder code) {
        String reg = allocateTempRegister();
        int offset = varStackOffset.getOrDefault(varName, 0);
        
        if (pointerVars.contains(varName)) {
            // 指针变量，需要加载指针指向的值
            code.append("  lw ").append(reg).append(", -").append(offset).append("(sp)\n");
        } else {
            // 普通变量
            code.append("  lw ").append(reg).append(", -").append(offset).append("(sp)\n");
        }
        
        return reg;
    }
    
    @Override
    public void storeValue(String varName, String reg, StringBuilder code) {
        int offset = varStackOffset.getOrDefault(varName, 0);
        code.append("  sw ").append(reg).append(", -").append(offset).append("(sp)\n");
    }
    
    @Override
    public String getVariableAddress(String varName, String preferredReg, StringBuilder code) {
        String reg = allocateTempRegister();
        int offset = varStackOffset.getOrDefault(varName, 0);
        
        if (pointerVars.contains(varName)) {
            // 指针变量本身在栈上
            code.append("  addi ").append(reg).append(", sp, -").append(offset).append("\n");
        } else {
            // 普通变量的地址
            code.append("  addi ").append(reg).append(", sp, -").append(offset).append("\n");
        }
        
        return reg;
    }
    
    @Override
    public String allocateTempRegister() {
        if (nextTempReg >= tempRegs.size()) {
            // 寄存器不足，使用栈
            currentOffset += 4;
            return "t6";  // 返回一个通用寄存器
        }
        
        String reg = tempRegs.get(nextTempReg);
        nextTempReg++;
        return reg;
    }
    
    @Override
    public void freeTempRegister(String reg) {
        // 简单实现：不管理临时寄存器
    }
}
