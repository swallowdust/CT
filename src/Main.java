import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.llvm4j.llvm4j.*;

public class Main {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java Main <input_file> <output_file>");
            return;
        }
        
        String inputFile = args[0];
        String outputFile = args[1];
        
        try {
            CharStream input = CharStreams.fromFileName(inputFile);
            SysYLexer lexer = new SysYLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            SysYParser parser = new SysYParser(tokens);
            ParseTree tree = parser.compUnit();
            
            // 初始化LLVM上下文
            Context context = Context.create();
            Module module = Module.create("module", context);
            
            // 创建IR生成器和Visitor
            IRGenerator irGen = new IRGenerator(context, module);
            MyVisitor visitor = new MyVisitor(irGen);
            
            // 遍历语法树生成IR
            visitor.visit(tree);
            
            // 输出IR到文件
            module.writeToFile(outputFile);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
