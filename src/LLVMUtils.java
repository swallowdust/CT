import org.antlr.v4.runtime.tree.TerminalNode;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class LLVMUtils {
    public static Context context = new Context();
    public static IRBuilder builder = context.newIRBuilder();
    
    // 使用全限定名解决Module冲突
    public static org.llvm4j.llvm4j.Module module = context.newModule("module");
    
    public static IntegerType i32 = context.getInt32Type();
    public static IntegerType i1 = context.getInt1Type();
    public static VoidType voidType = context.getVoidType();
    
    public static ConstantInt zero = i32.getConstant(0, false);
    public static ConstantInt one = i32.getConstant(1, false);
    public static ConstantInt trueVal = i1.getConstant(1, false);
    public static ConstantInt falseVal = i1.getConstant(0, false);
    
    // 从常量获取整数值
    public static int getIntValue(String text) {
        text = text.trim();
        try {
            if (text.startsWith("0x") || text.startsWith("0X")) {
                return Integer.parseInt(text.substring(2), 16);
            } else if (text.startsWith("0") && text.length() > 1) {
                return Integer.parseInt(text.substring(1), 8);
            } else {
                return Integer.parseInt(text);
            }
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
