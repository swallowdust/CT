import org.llvm4j.llvm4j.Value;
import java.util.*;

public class SymbolTable {
    private Stack<Map<String, Value>> scopes;
    private Stack<BasicBlock> breakTargets;    // break跳转目标
    private Stack<BasicBlock> continueTargets; // continue跳转目标
    
    public SymbolTable() {
        scopes = new Stack<>();
        breakTargets = new Stack<>();
        continueTargets = new Stack<>();
        enterScope(); // 全局作用域
    }
    
    public void enterScope() {
        scopes.push(new HashMap<>());
    }
    
    public void exitScope() {
        scopes.pop();
    }
    
    public void addSymbol(String name, Value value) {
        scopes.peek().put(name, value);
    }
    
    public Value getSymbol(String name) {
        // 从内向外查找
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Value value = scopes.get(i).get(name);
            if (value != null) return value;
        }
        return null;
    }
    
    // 循环控制相关
    public void pushLoop(BasicBlock breakTarget, BasicBlock continueTarget) {
        breakTargets.push(breakTarget);
        continueTargets.push(continueTarget);
    }
    
    public void popLoop() {
        breakTargets.pop();
        continueTargets.pop();
    }
    
    public BasicBlock getCurrentBreakTarget() {
        return breakTargets.isEmpty() ? null : breakTargets.peek();
    }
    
    public BasicBlock getCurrentContinueTarget() {
        return continueTargets.isEmpty() ? null : continueTargets.peek();
    }
}
