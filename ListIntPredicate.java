import org.llvm4j.llvm4j.IntPredicate;

public class ListIntPredicate {
    public static void main(String[] args) {
        for (IntPredicate p : IntPredicate.values()) {
            System.out.println(p.name());
        }
    }
}
