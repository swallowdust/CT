import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.ParseTree;
import java.io.IOException;

public class Main {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java Main <input_file> <output_file>");
            return;
        }
        
        try {
            // 1. 词法分析和语法分析
            CharStream input = CharStreams.fromFileName(args[0]);
            SysYLexer lexer = new SysYLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            SysYParser parser = new SysYParser(tokens);
            ParseTree tree = parser.compUnit();
            
            // 2. 生成IR
            IRGenerator generator = new IRGenerator();
            generator.generateIR(tree);
            
            // 3. 输出IR
            generator.dumpModule(args[1]);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
