package util;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;

public class FileManager {

    // 统一的路径生成私有方法
    private static Path getPath(String subDir, String prefix, String ext) {
        String time = LocalDateTime.now().toString().replace(":", "-");
        // 如果传入了子目录，就拼入子目录；否则直接放在根目录下
        if (subDir != null && !subDir.isEmpty()) {
            return Paths.get(Constants.DATA_DIR, subDir, prefix + "_" + time + "." + ext);
        }
        return Paths.get(Constants.DATA_DIR, prefix + "_" + time + "." + ext);
    }

    /**
     * 将字符串内容保存到指定子目录文件（4个参数）
     */
    public static String saveToFile(String content, String subDir, String prefix, String ext) throws IOException {
        Path filePath = getPath(subDir, prefix, ext);
        Files.createDirectories(filePath.getParent()); // 动态创建多级目录
        Files.writeString(filePath, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        return filePath.toAbsolutePath().toString();
    }

    /**
     * 直接保存到根目录下（3个参数）
     */
    public static String saveToFile(String content, String prefix, String ext) throws IOException {
        return saveToFile(content, null, prefix, ext); // 优雅复用上面的4参数方法
    }
}