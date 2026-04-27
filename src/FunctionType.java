import java.util.ArrayList;
import java.util.List;

public class FunctionType extends Type {
    private Type returnType;
    private List<Type> paramTypes;
    
    public FunctionType(Type returnType, List<Type> paramTypes) {
        this.returnType = returnType;
        this.paramTypes = paramTypes;
    }
    
    @Override
    public boolean isInt() { return false; }
    @Override
    public boolean isArray() { return false; }
    @Override
    public boolean isFunction() { return true; }
    @Override
    public boolean isVoid() { return false; }
    
    @Override
    public boolean equals(Type other) {
        if (!other.isFunction()) return false;
        FunctionType func = (FunctionType) other;
        return this.returnType.equals(func.returnType) && 
               this.paramTypes.equals(func.paramTypes);
    }
    
    public Type getReturnType() { return returnType; }
    public List<Type> getParamTypes() { return paramTypes; }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(returnType.toString());
        sb.append(" (");
        for (int i = 0; i < paramTypes.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(paramTypes.get(i).toString());
        }
        sb.append(")");
        return sb.toString();
    }
}
