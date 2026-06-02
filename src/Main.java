// 简化版Main.java
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class SimpleMain {
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("用法: java SimpleMain <输入文件> <输出文件>");
            return;
        }
        
        // 1. 解析输入
        CharStream input = CharStreams.fromFileName(args[0]);
        SysYLexer lexer = new SysYLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        SysYParser parser = new SysYParser(tokens);
        ParseTree tree = parser.program();
        
        // 2. 创建简单模块
        Context context = new Context();
        Module module = context.newModule("simple_module");
        
        // 3. 生成简单输出
        String irCode = "; ModuleID = 'simple_module'\n" +
                       "source_filename = \"simple\"\n\n" +
                       "define i32 @main() {\n" +
                       "  ret i32 0\n" +
                       "}\n";
        
        // 4. 写入文件
        Files.write(Paths.get(args[1]), irCode.getBytes());
        System.out.println("LLVM IR已生成到: " + args[1]);
    }
}
