package poly.edu.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageStorageService {

    public static final String URL_PREFIX = "/media/images/";

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    private final Path root;

    public ImageStorageService(@Value("${app.image-dir:uploads/images}") String imageDir) throws IOException {
        this.root = Path.of(imageDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public boolean isAllowed(MultipartFile file) {
        String contentType = file.getContentType();
        return ALLOWED_EXTENSIONS.contains(extensionOf(file.getOriginalFilename()))
                && contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("image/");
    }

    public String store(MultipartFile file) throws IOException {
        if (!isAllowed(file)) {
            throw new IllegalArgumentException("Định dạng ảnh không được hỗ trợ");
        }
        String storedName = UUID.randomUUID() + "." + extensionOf(file.getOriginalFilename());
        file.transferTo(root.resolve(storedName));
        return URL_PREFIX + storedName;
    }

    public void deleteQuietly(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith(URL_PREFIX)) {
            return;
        }
        Path target = root.resolve(imageUrl.substring(URL_PREFIX.length())).normalize();
        if (!target.startsWith(root)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            return;
        }
    }

    private String extensionOf(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
