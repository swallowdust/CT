import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import java.io.IOException;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("input path is required");
            return;
        }
        
        String source = args[0];
        CharStream input = CharStreams.fromFileName(source);
        SysYLexer sysYLexer = new SysYLexer(input);
        
        // 自定义错误监听器
        MyErrorListener myErrorListener = new MyErrorListener();
        sysYLexer.removeErrorListeners();
        sysYLexer.addErrorListener(myErrorListener);
        
        // 获取所有Token
        List<? extends Token> myTokens = sysYLexer.getAllTokens();
        
        // 处理输出
        if (myErrorListener.hasError()) {
            myErrorListener.printLexerErrorInformation();
        } else {
            for (Token t : myTokens) {
                printSysYTokenInformation(t);
            }
        }
    }
    
    private static void printSysYTokenInformation(Token t) {
        String tokenText = t.getText();
        String tokenType = SysYLexer.VOCABULARY.getSymbolicName(t.getType());
        
        // 处理常量转换
        if ("INT_CONST".equals(tokenType)) {
            tokenText = convertToDecimal(tokenText);
            tokenType = "INTEGER_CONST"; // 按样例要求修改类型名
        }
        
        System.err.println(
            tokenType + " " + tokenText + " at Line " + t.getLine() + "."
        );
    }
    
    private static String convertToDecimal(String num) {
        try {
            if (num.startsWith("0x") || num.startsWith("0X")) {
                return String.valueOf(Integer.parseInt(num.substring(2), 16));
            } else if (num.startsWith("0") && num.length() > 1) {
                return String.valueOf(Integer.parseInt(num, 8));
            }
            return num;
        } catch (NumberFormatException e) {
            return num; // 转换失败时返回原始文本
        }
    }
}
