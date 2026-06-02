import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class Main {
    
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("用法: java Main <输入文件> <输出文件>");
            return;
        }
        
        String sourcePath = args[0];
        String outputPath = args[1];
        
        // 1. 解析输入
        CharStream input = CharStreams.fromFileName(sourcePath);
        SysYLexer lexer = new SysYLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        SysYParser parser = new SysYParser(tokens);
        ParseTree tree = parser.program();
        
        // 2. 创建LLVM4J上下文和模块
        Context context = new Context();
        IRBuilder builder = context.newIRBuilder();
        Module module = context.newModule("module");
        
        // 3. 创建访问者
        LLVMVisitor visitor = new LLVMVisitor(context, module, builder);
        visitor.visit(tree);
        
        // 4. 输出LLVM IR
        module.dump(Option.of(Paths.get(outputPath).toFile()));
        
        // 同时打印到控制台以便调试
        System.out.println("=== 生成的LLVM IR ===");
        String irCode = module.toString();
        System.out.println(irCode);
        System.out.println("LLVM IR已生成到: " + outputPath);
    }
}
