import org.llvm4j.llvm4j.*;
import java.util.*;

public class SymbolTable {
    private List<Map<String, Value>> scopes = new ArrayList<>();
    private Stack<LoopInfo> loopStack = new Stack<>();
    
    public SymbolTable() {
        enterScope();
    }
    
    public void enterScope() {
        scopes.add(new HashMap<>());
    }
    
    public void exitScope() {
        if (scopes.size() > 1) {
            scopes.remove(scopes.size() - 1);
        }
    }
    
    public void addSymbol(String name, Value value, boolean isConst) {
        if (!scopes.isEmpty()) {
            scopes.get(scopes.size() - 1).put(name, value);
        }
    }
    
    public Value lookup(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Value value = scopes.get(i).get(name);
            if (value != null) {
                return value;
            }
        }
        return null;
    }
    
    public void enterLoop(BasicBlock condBlock, BasicBlock endBlock) {
        loopStack.push(new LoopInfo(condBlock, endBlock));
    }
    
    public void exitLoop() {
        if (!loopStack.isEmpty()) {
            loopStack.pop();
        }
    }
    
    public boolean inLoop() {
        return !loopStack.isEmpty();
    }
    
    public BasicBlock getCurrentLoopCondBlock() {
        return loopStack.isEmpty() ? null : loopStack.peek().condBlock;
    }
    
    public BasicBlock getCurrentLoopEndBlock() {
        return loopStack.isEmpty() ? null : loopStack.peek().endBlock;
    }
    
    private static class LoopInfo {
        BasicBlock condBlock;
        BasicBlock endBlock;
        
        LoopInfo(BasicBlock condBlock, BasicBlock endBlock) {
            this.condBlock = condBlock;
            this.endBlock = endBlock;
        }
    }
}
