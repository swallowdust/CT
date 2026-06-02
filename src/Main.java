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
        
        // 4. 使用module.dump()输出到文件
        module.dump(Option.of(new java.io.File(outputPath)));
        
        // 5. 同时，为了验证，我们可以读取文件内容并打印
        String irCode = new String(Files.readAllBytes(Paths.get(outputPath)));
        System.out.println("=== 生成的LLVM IR ===");
        System.out.println(irCode);
        System.out.println("LLVM IR已生成到: " + outputPath);
    }
}
