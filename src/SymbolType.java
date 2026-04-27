import java.util.Stack;
import java.util.HashMap;
import java.util.Map;

public class SymbolTable {
    private Stack<Map<String, Type>> scopes = new Stack<>();
    
    public SymbolTable() {
        enterScope(); // 全局作用域
    }
    
    public void enterScope() {
        scopes.push(new HashMap<>());
    }
    
    public void exitScope() {
        if (scopes.size() > 1) {
            scopes.pop();
        }
    }
    
    public boolean addSymbol(String name, Type type) {
        Map<String, Type> currentScope = scopes.peek();
        if (currentScope.containsKey(name)) {
            return false; // 重复定义
        }
        currentScope.put(name, type);
        return true;
    }
    
    public Type lookup(String name) {
        // 从内向外查找
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Type type = scopes.get(i).get(name);
            if (type != null) return type;
        }
        return null; // 未找到
    }
    
    public Type lookupInCurrentScope(String name) {
        return scopes.peek().get(name);
    }
    
    public boolean isInCurrentScope(String name) {
        return scopes.peek().containsKey(name);
    }
}
