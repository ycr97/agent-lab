package com.example.javaagent.infrastructure.file;

import com.example.javaagent.config.AppProperties;
import com.example.javaagent.domain.document.StoredFile;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
public class LocalFileStorage {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "text/plain",
            "text/markdown",
            "application/pdf"
    );

    private final Path storageRoot;

    public LocalFileStorage(AppProperties appProperties) {
        this.storageRoot = Path.of(appProperties.storage().baseDir()).toAbsolutePath().normalize();
    }

    public StoredFile store(MultipartFile file) throws IOException {
        String contentType = normalizeContentType(file.getContentType());
        // 仅允许当前解析链路已支持的文件类型，避免存入后续无法处理的内容。
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Unsupported content type: " + file.getContentType());
        }

        String originalFilename = originalFilename(file);
        // UUID 防止同名覆盖；清洗文件名并再次校验目标路径，阻断路径穿越。
        String storedFilename = UUID.randomUUID() + "-" + sanitizeFilename(originalFilename);
        Path target = storageRoot.resolve(storedFilename).normalize();
        if (!target.startsWith(storageRoot)) {
            throw new IllegalArgumentException("Invalid filename: " + originalFilename);
        }

        // 写入边界集中在本地存储根目录：先确保目录存在，再复制上传流。
        Files.createDirectories(storageRoot);
        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        }

        return new StoredFile(originalFilename, contentType, file.getSize(), target);
    }

    private static String normalizeContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "";
        }
        int parameterStart = contentType.indexOf(';');
        String mediaType = parameterStart >= 0 ? contentType.substring(0, parameterStart) : contentType;
        return mediaType.trim().toLowerCase(Locale.ROOT);
    }

    private static String originalFilename(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("Original filename must not be blank");
        }
        return originalFilename;
    }

    private static String sanitizeFilename(String originalFilename) {
        String normalizedSeparators = originalFilename.replace('\\', '/');
        int filenameStart = normalizedSeparators.lastIndexOf('/') + 1;
        String filename = normalizedSeparators.substring(filenameStart);
        String sanitized = filename.replaceAll("[^A-Za-z0-9._-]", "_");
        sanitized = sanitized.replaceAll("^\\.+", "");
        return sanitized.isBlank() ? "file" : sanitized;
    }
}
