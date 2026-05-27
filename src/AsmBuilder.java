// AsmBuilder.java
package compiler;

import java.io.*;

public class AsmBuilder {
    private StringBuilder code = new StringBuilder();
    
    public AsmBuilder() {
        code.append("  .text\n");
    }
    
    public void addLabel(String label) {
        code.append(label).append(":\n");
    }
    
    public void addInstruction(String opcode, String... operands) {
        code.append("  ").append(opcode);
        for (int i = 0; i < operands.length; i++) {
            code.append(" ");
            if (i == 0) {
                code.append(operands[i]);
            } else {
                code.append(", ").append(operands[i]);
            }
        }
        code.append("\n");
    }
    
    public void addComment(String comment) {
        code.append("  # ").append(comment).append("\n");
    }
    
    public void addDirective(String directive) {
        code.append(directive).append("\n");
    }
    
    public void addGlobal(String name) {
        code.append("  .globl ").append(name).append("\n");
    }
    
    public void addDataSection() {
        code.append("  .data\n");
    }
    
    public void addWord(String label, int value) {
        code.append(label).append(":\n");
        code.append("  .word ").append(value).append("\n");
    }
    
    public void addTextSection() {
        code.append("  .text\n");
    }
    
    public String getCode() {
        return code.toString();
    }
    
    public void writeToFile(String filename) throws IOException {
        try (PrintWriter writer = new PrintWriter(filename)) {
            writer.print(code.toString());
        }
    }
}
