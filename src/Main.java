import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.ParseTree;
import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("Usage: java Main <input_file> <output_file>");
            return;
        }
        
        String inputFile = args[0];
        String outputFile = args[1];
        
        // 1. 词法分析
        CharStream input = CharStreams.fromFileName(inputFile);
        SysYLexer lexer = new SysYLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        
        // 2. 语法分析
        SysYParser parser = new SysYParser(tokens);
        ParseTree tree = parser.compUnit();
        
        // 3. 生成IR
        IRGenerator generator = new IRGenerator();
        generator.generateIR(tree);
        
        // 4. 输出IR文件
        generator.dumpModule(outputFile);
        
        System.out.println("LLVM IR generated successfully: " + outputFile);
    }
}
