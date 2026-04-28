import org.llvm4j.llvm4j.Value;
import org.llvm4j.llvm4j.Function;
import org.llvm4j.llvm4j.BasicBlock;

import java.util.*;

public class SymbolTable {
    private Stack<Map<String, Value>> scopes = new Stack<>();
    private Stack<Map<String, Boolean>> isConstMap = new Stack<>();
    
    // 用于循环控制
    private Stack<BasicBlock> loopCondBlocks = new Stack<>();
    private Stack<BasicBlock> loopEndBlocks = new Stack<>();
    
    public SymbolTable() {
        enterScope();
    }
    
    public void enterScope() {
        scopes.push(new HashMap<>());
        isConstMap.push(new HashMap<>());
    }
    
    public void exitScope() {
        if (scopes.size() > 1) {
            scopes.pop();
            isConstMap.pop();
        }
    }
    
    public void addSymbol(String name, Value value, boolean isConst) {
        scopes.peek().put(name, value);
        isConstMap.peek().put(name, isConst);
    }
    
    public Value lookup(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Value value = scopes.get(i).get(name);
            if (value != null) return value;
        }
        return null;
    }
    
    public boolean isConst(String name) {
        for (int i = isConstMap.size() - 1; i >= 0; i--) {
            Boolean isConst = isConstMap.get(i).get(name);
            if (isConst != null) return isConst;
        }
        return false;
    }
    
    public boolean isInCurrentScope(String name) {
        return scopes.peek().containsKey(name);
    }
    
    // 循环控制
    public void enterLoop(BasicBlock condBlock, BasicBlock endBlock) {
        loopCondBlocks.push(condBlock);
        loopEndBlocks.push(endBlock);
    }
    
    public void exitLoop() {
        if (!loopCondBlocks.isEmpty()) {
            loopCondBlocks.pop();
            loopEndBlocks.pop();
        }
    }
    
    public BasicBlock getCurrentLoopCondBlock() {
        return loopCondBlocks.isEmpty() ? null : loopCondBlocks.peek();
    }
    
    public BasicBlock getCurrentLoopEndBlock() {
        return loopEndBlocks.isEmpty() ? null : loopEndBlocks.peek();
    }
    
    public boolean inLoop() {
        return !loopCondBlocks.isEmpty();
    }
}
