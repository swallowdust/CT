import java.io.*;

public class Main {
    public static void main(String[] args) {
        // 检查命令行参数
        if (args.length == 0) {
            System.err.println("Usage: java Main <filepath>");
            System.exit(1);
        }
        
        String filePath = args[0];
        File file = new File(filePath);
        
        // 验证文件是否存在且是普通文件
        if (!file.exists()) {
            System.err.println("Error: File '" + filePath + "' does not exist.");
            System.exit(1);
        }
        
        if (!file.isFile()) {
            System.err.println("Error: '" + filePath + "' is not a regular file.");
            System.exit(1);
        }
        
        // 使用try-with-resources自动关闭资源
        try (FileInputStream fis = new FileInputStream(file);
             BufferedInputStream bis = new BufferedInputStream(fis)) {
            
            byte[] buffer = new byte[8192]; // 8KB缓冲区
            int bytesRead;
            
            // 读取文件内容并输出到标准输出
            while ((bytesRead = bis.read(buffer)) != -1) {
                System.out.write(buffer, 0, bytesRead);
            }
            
        } catch (FileNotFoundException e) {
            System.err.println("Error: File '" + filePath + "' not found: " + e.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Error reading file '" + filePath + "': " + e.getMessage());
            System.exit(1);
        }
    }
}
