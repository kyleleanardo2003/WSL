package wsl.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

@Service
public class FileStorageService {

    // Extension is derived from this map, never from the client-supplied filename, so an attacker
    // can't smuggle an executable/HTML file onto the server under a spoofed content type.
    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.ofEntries(
            Map.entry("image/jpeg", ".jpg"),
            Map.entry("image/png", ".png"),
            Map.entry("image/webp", ".webp"),
            Map.entry("image/gif", ".gif"),
            Map.entry("video/mp4", ".mp4"),
            Map.entry("video/quicktime", ".mov"),
            Map.entry("video/webm", ".webm")
    );

    private final Path uploadDir;

    public FileStorageService(@Value("${wsl.upload.dir}") String uploadDir) throws IOException {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadDir);
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("A photo or video of the lift is required.");
        }
        String contentType = file.getContentType();
        String extension = contentType == null ? null : ALLOWED_CONTENT_TYPES.get(contentType);
        if (extension == null) {
            throw new IllegalArgumentException("Unsupported file type: " + contentType);
        }

        String storedName = UUID.randomUUID() + extension;
        Path target = uploadDir.resolve(storedName).normalize();

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to store uploaded file", e);
        }

        return storedName;
    }

    public void delete(String storedFilename) {
        try {
            Files.deleteIfExists(uploadDir.resolve(storedFilename).normalize());
        } catch (IOException ignored) {
            // best-effort cleanup
        }
    }

    public Path resolve(String storedFilename) {
        return uploadDir.resolve(storedFilename).normalize();
    }
}
