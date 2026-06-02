import org.llvm4j.llvm4j.*;
import org.llvm4j.llvm4j.enums.IntPredicate;
import org.llvm4j.llvm4j.enums.WrapSemantics;
import org.llvm4j.optional.Option;
import java.util.*;

public interface Pass {
    boolean run(Module module);
}

public class Optimizer {
    private List<Pass> passes = new ArrayList<>();
    
    public Optimizer() {
        passes.add(new ConstantPropagationPass());
        passes.add(new DeadCodeEliminationPass());
        passes.add(new UnusedVariableEliminationPass());
    }
    
    public void run(Module module) {
        boolean changed;
        int iteration = 0;
        do {
            changed = false;
            System.err.println("优化迭代: " + (++iteration));
            for (Pass pass : passes) {
                boolean passChanged = pass.run(module);
                if (passChanged) {
                    changed = true;
                    System.err.println("  " + pass.getClass().getSimpleName() + " 进行了优化");
                }
            }
        } while (changed);
        System.err.println("优化完成，共进行了 " + iteration + " 轮迭代");
    }
}
