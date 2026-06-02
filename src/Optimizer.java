// Optimizer.java
import org.llvm4j.llvm4j.Module;
import java.util.*;

public class Optimizer {
    private List<Pass> passes = new ArrayList<>();
    
    public Optimizer() {
        // 添加优化Pass
        passes.add(new ConstantPropagationPass());
        passes.add(new UnusedVariableEliminationPass());
        passes.add(new DeadCodeEliminationPass());
    }
    
    public void run(Module module) {
        boolean changed;
        int iteration = 0;
        int maxIterations = 100; // 防止无限循环
        
        do {
            changed = false;
            iteration++;
            System.err.println("优化迭代: " + iteration);
            
            for (Pass pass : passes) {
                boolean passChanged = pass.run(module);
                if (passChanged) {
                    changed = true;
                    System.err.println("  " + pass.getClass().getSimpleName() + " 进行了优化");
                }
            }
        } while (changed && iteration < maxIterations);
        
        System.err.println("优化完成，共进行了 " + iteration + " 轮迭代");
    }
}
