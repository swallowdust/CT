// Main.java
package compiler;

import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.ParseTree;
import org.llvm4j.llvm4j.*;

import java.io.*;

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
            
            // 2. 生成LLVM IR
            IRGenerator generator = new IRGenerator();
            generator.generateIR(tree);
            
            // 3. 从LLVM IR生成RISC-V汇编
            Module module = generator.getModule();
            RiscVCodeGenerator riscvGenerator = new RiscVCodeGenerator(module);
            String assembly = riscvGenerator.generate();
            
            // 4. 输出汇编代码
            try (PrintWriter writer = new PrintWriter(args[1])) {
                writer.print(assembly);
            }
            
            System.out.println("RISC-V assembly generated successfully!");
            
        } catch (Exception e) {
            System.err.println("Compilation error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
