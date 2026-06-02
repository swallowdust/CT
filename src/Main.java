// Main.java
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import org.bytedeco.llvm.LLVM.LLVMModuleRef;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.lang.reflect.Field;

public class Main {
    
    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("用法: java Main <输入文件> <输出文件> [--opt]");
            return;
        }
        
        String sourcePath = args[0];
        String outputPath = args[1];
        boolean enableOptimization = args.length > 2 && args[2].equals("--opt");
        
        // 1. 解析输入
        CharStream input = CharStreams.fromFileName(sourcePath);
        SysYLexer lexer = new SysYLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        SysYParser parser = new SysYParser(tokens);
        ParseTree tree = parser.program();
        
        // 2. 创建LLVM4J上下文和模块
        Context context = new Context();
        IRBuilder builder = context.newIRBuilder();
        Module module = context.newModule("module");
        
        // 3. 创建访问者生成IR
        LLVMVisitor visitor = new LLVMVisitor(context, module, builder);
        visitor.visit(tree);
        
        // 4. 如果启用优化，运行优化器
        if (enableOptimization) {
            try {
                // 获取LLVM4J Module的底层LLVMModuleRef
                Field refField = module.getClass().getDeclaredField("ref");
                refField.setAccessible(true);
                LLVMModuleRef moduleRef = (LLVMModuleRef) refField.get(module);
                
                // 创建并运行优化器
                Optimizer optimizer = new Optimizer();
                optimizer.optimize(moduleRef);
                
            } catch (Exception e) {
                System.err.println("优化失败: " + e.getMessage());
                e.printStackTrace();
            }
        }
        
        // 5. 使用dump方法将IR输出到文件
        File outputFile = new File(outputPath);
        
        // 确保输出目录存在
        outputFile.getParentFile().mkdirs();
        
        // 使用dump方法将模块输出到文件
        // 根据测试代码，dump方法接受Option<File>参数
        // 如果传入Some(file)，则输出到文件；传入None则输出到标准输出
        Option<File> fileOption = new Some<File>(outputFile);
        
        // 调用dump方法
        // 注意：dump方法返回Result<Unit, AssertionError>，我们需要检查结果
        var result = module.dump(fileOption);
        
        // 检查是否成功
        if (result.isErr()) {
            System.err.println("输出IR到文件失败: " + outputPath);
            // 如果dump失败，回退到getAsString方法
            String irCode = module.getAsString();
            Files.write(Paths.get(outputPath), irCode.getBytes());
            System.err.println("已回退到getAsString方法");
        } else {
            System.err.println("IR已成功输出到: " + outputPath);
        }
        
        // 6. 输出到控制台（可选）
        System.out.println("=== 生成的LLVM IR ===");
        // 使用getAsString获取IR内容显示到控制台
        String irContent = module.getAsString();
        System.out.println(irContent);
        System.out.println("LLVM IR已生成到: " + outputPath);
        
        // 7. 验证输出文件是否存在
        if (outputFile.exists()) {
            long fileSize = outputFile.length();
            System.err.println("输出文件大小: " + fileSize + " 字节");
        } else {
            System.err.println("警告: 输出文件可能未创建");
        }
    }
}
