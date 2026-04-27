public abstract class Type {
    public abstract boolean isInt();
    public abstract boolean isArray();
    public abstract boolean isFunction();
    public abstract boolean isVoid();
    public abstract boolean equals(Type other);
    public abstract String toString();
}
