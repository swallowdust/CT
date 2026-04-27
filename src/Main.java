import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.ParseTree;
import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("input path is required");
            return;
        }
        
        String source = args[0];
        CharStream input = CharStreams.fromFileName(source);
        
        // 1. 词法分析
        SysYLexer lexer = new SysYLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        
        // 2. 语法分析
        SysYParser parser = new SysYParser(tokens);
        
        // 移除默认错误监听器，使用自定义的
        parser.removeErrorListeners();
        
        // 3. 解析生成语法树
        ParseTree tree = parser.compUnit();
        
        // 检查语法错误
        if (parser.getNumberOfSyntaxErrors() > 0) {
            return; // 有语法错误，不进行类型检查
        }
        
        // 4. 类型检查
        TypeCheckVisitor typeChecker = new TypeCheckVisitor();
        typeChecker.visit(tree);
        
        // 5. 输出错误信息
        ErrorReporter errorReporter = typeChecker.getErrorReporter();
        errorReporter.printErrors();
    }
}
