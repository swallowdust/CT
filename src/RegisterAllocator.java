// RegisterAllocator.java
package compiler;

import java.util.*;
import java.io.*;

public interface RegisterAllocator {
    // 分配变量
    void allocate(String varName, boolean isPointer);
    
    // 获取栈大小
    int getStackSize();
    
    // 加载值到寄存器
    String loadValue(String varName, String preferredReg, StringBuilder code);
    
    // 存储值
    void storeValue(String varName, String reg, StringBuilder code);
    
    // 获取变量地址
    String getVariableAddress(String varName, String preferredReg, StringBuilder code);
    
    // 分配临时寄存器
    String allocateTempRegister();
    
    // 释放临时寄存器
    void freeTempRegister(String reg);
}
