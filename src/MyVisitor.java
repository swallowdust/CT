import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.io.*;

public class IRGenerator {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java IRGenerator <source_file> <output_file>");
            return;
        }
        
        String sourceFile = args[0];
        String outputFile = args[1];
        
        try {
            // 读取源文件
            CharStream input = CharStreams.fromFileName(sourceFile);
            
            // 创建词法分析器
            SysYLexer lexer = new SysYLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            
            // 创建语法分析器
            SysYParser parser = new SysYParser(tokens);
            
            // 开始解析
            ParseTree tree = parser.compUnit();
            
            // 创建LLVM上下文和模块
            Context context = new Context();
            Module module = context.newModule("module");
            
            // 创建Visitor
            MyVisitor visitor = new MyVisitor(context, module, new File(outputFile));
            
            // 遍历语法树生成IR
            visitor.visit(tree);
            
            // 输出IR到文件
            module.dump(Option.of(new File(outputFile)));
            
            System.out.println("LLVM IR generated successfully: " + outputFile);
            
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
