public class VoidType extends Type {
    @Override
    public boolean isInt() { return false; }
    @Override
    public boolean isArray() { return false; }
    @Override
    public boolean isFunction() { return false; }
    @Override
    public boolean isVoid() { return true; }
    @Override
    public boolean equals(Type other) { return other.isVoid(); }
    @Override
    public String toString() { return "void"; }
}
