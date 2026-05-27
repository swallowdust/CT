import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;
import java.io.*;
import java.nio.file.*;

public class IRGenerator {
    public static void main(String[] args) {
        // 检查参数数量
        if (args.length != 2) {
            System.err.println("Usage: java IRGenerator <source_file> <output_file>");
            System.exit(1);
        }
        
        String sourceFile = args[0];
        String outputFile = args[1];
        
        try {
            // 读取源文件
            String sourceCode = new String(Files.readAllBytes(Paths.get(sourceFile)));
            
            // 创建词法分析器
            CharStream input = CharStreams.fromString(sourceCode);
            SysYLexer lexer = new SysYLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            
            // 创建语法分析器
            SysYParser parser = new SysYParser(tokens);
            ParseTree tree = parser.compUnit();
            
            // 检查语法错误
            if (parser.getNumberOfSyntaxErrors() > 0) {
                System.err.println("Syntax errors found in source file");
                System.exit(1);
            }
            
            // 创建LLVM上下文和模块
            Context context = Context.create();
            Module module = Module.create(context, "module");
            
            // 创建访问器并遍历AST
            MyVisitor visitor = new MyVisitor(context, module);
            visitor.visit(tree);
            
            // 验证模块
            String error = module.verify();
            if (error != null && !error.isEmpty()) {
                System.err.println("LLVM IR verification failed: " + error);
                System.exit(1);
            }
            
            // 将IR写入文件
            String ir = module.print();
            Files.write(Paths.get(outputFile), ir.getBytes());
            
            System.out.println("LLVM IR generated successfully: " + outputFile);
            
        } catch (IOException e) {
            System.err.println("File error: " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Error during IR generation: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
