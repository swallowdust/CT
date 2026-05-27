import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;
import java.io.*;
import java.nio.file.*;

public class Main {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java Main <input_file> <output_file>");
            return;
        }
        
        String inputFile = args[0];
        String outputFile = args[1];
        
        try {
            // 读取源文件
            CharStream input = CharStreams.fromFileName(inputFile);
            
            // 创建词法分析器
            SysYLexer lexer = new SysYLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            
            // 创建语法分析器
            SysYParser parser = new SysYParser(tokens);
            
            // 设置错误监听器
            parser.removeErrorListeners();
            parser.addErrorListener(new BaseErrorListener() {
                @Override
                public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                        int line, int charPositionInLine,
                                        String msg, RecognitionException e) {
                    throw new RuntimeException("Syntax error at line " + line + ":" + charPositionInLine + " " + msg);
                }
            });
            
            // 开始解析
            ParseTree tree = parser.compUnit();
            
            // 初始化LLVM上下文
            Context context = Context.create();
            Module module = Module.create("module", context);
            
            // 创建Visitor
            MyVisitor visitor = new MyVisitor(context, module);
            
            // 遍历语法树生成IR
            visitor.visit(tree);
            
            // 验证模块
            String error = module.verify();
            if (error != null && !error.isEmpty()) {
                System.err.println("LLVM IR verification failed: " + error);
                System.exit(1);
            }
            
            // 输出IR到文件
            try (PrintWriter writer = new PrintWriter(new FileWriter(outputFile))) {
                writer.print(module.print());
            }
            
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
