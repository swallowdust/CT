public class IntType extends Type {
    @Override
    public boolean isInt() { return true; }
    @Override
    public boolean isArray() { return false; }
    @Override
    public boolean isFunction() { return false; }
    @Override
    public boolean isVoid() { return false; }
    @Override
    public boolean equals(Type other) { return other.isInt(); }
    @Override
    public String toString() { return "int"; }
}
