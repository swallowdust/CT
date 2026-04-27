import java.util.ArrayList;
import java.util.List;

public class ArrayType extends Type {
    private Type elementType;
    private List<Integer> dimensions;
    
    public ArrayType(Type elementType, List<Integer> dimensions) {
        this.elementType = elementType;
        this.dimensions = dimensions;
    }
    
    @Override
    public boolean isInt() { return false; }
    @Override
    public boolean isArray() { return true; }
    @Override
    public boolean isFunction() { return false; }
    @Override
    public boolean isVoid() { return false; }
    
    @Override
    public boolean equals(Type other) {
        if (!other.isArray()) return false;
        ArrayType arr = (ArrayType) other;
        return this.elementType.equals(arr.elementType) && 
               this.dimensions.size() == arr.dimensions.size();
    }
    
    public Type getElementType() { return elementType; }
    public List<Integer> getDimensions() { return dimensions; }
    public Type getSubArrayType(int dims) {
        if (dims >= dimensions.size()) return elementType;
        return new ArrayType(elementType, dimensions.subList(dims, dimensions.size()));
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(elementType.toString());
        for (int dim : dimensions) {
            sb.append("[").append(dim).append("]");
        }
        return sb.toString();
    }
}
