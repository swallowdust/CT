import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import org.llvm4j.llvm4j.Context;
import org.llvm4j.llvm4j.Module;
import org.llvm4j.llvm4j.IRBuilder;
import org.llvm4j.optional.Option;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class Main {
    
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("输入文件路径是必需的");
            return;
        }
        
        String sourcePath = args[0];
        String outputPath = args[1];
        
        // 读取源代码
        CharStream input = CharStreams.fromFileName(sourcePath);
        SysYLexer lexer = new SysYLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        SysYParser parser = new SysYParser(tokens);
        ParseTree tree = parser.program();
        
        // 创建 LLVM 上下文和模块
        Context context = new Context();
        Module module = context.newModule("sysy_module");
        IRBuilder builder = context.newIRBuilder();
        
        // 创建访问者并遍历语法树
        LLVMVisitor4j visitor = new LLVMVisitor4j(context, module, builder);
        visitor.visit(tree);
        
        // 运行优化
        Optimizer optimizer = new Optimizer();
        optimizer.run(module);
        
        // 输出优化后的模块
        String irCode = module.toString();
        Files.write(Paths.get(outputPath), irCode.getBytes());
        
        System.out.println("优化完成，结果已保存到: " + outputPath);
    }
}
