package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class ImageStorageServiceTest {

    @TempDir
    Path dir;

    @Test
    void storesAllowedImageUnderGeneratedName() throws IOException {
        ImageStorageService service = new ImageStorageService(dir.toString());
        MockMultipartFile file = new MockMultipartFile("image", "../../anh.PNG", "image/png", "abc".getBytes());

        String url = service.store(file);

        assertTrue(url.startsWith("/media/images/"));
        assertTrue(url.endsWith(".png"));
        assertTrue(Files.exists(dir.resolve(url.substring("/media/images/".length()))));
    }

    @Test
    void rejectsNonImageExtensionOrContentType() throws IOException {
        ImageStorageService service = new ImageStorageService(dir.toString());

        assertFalse(service.isAllowed(new MockMultipartFile("image", "a.pdf", "application/pdf", "x".getBytes())));
        assertFalse(service.isAllowed(new MockMultipartFile("image", "a.png", "text/html", "x".getBytes())));
        assertFalse(service.isAllowed(new MockMultipartFile("image", "noext", "image/png", "x".getBytes())));
        assertTrue(service.isAllowed(new MockMultipartFile("image", "a.webp", "image/webp", "x".getBytes())));
        assertThrows(IllegalArgumentException.class,
                () -> service.store(new MockMultipartFile("image", "a.exe", "image/png", "x".getBytes())));
    }

    @Test
    void deletesOnlyFilesInsideImageDirectory() throws IOException {
        ImageStorageService service = new ImageStorageService(dir.resolve("images").toString());
        Path outside = Files.writeString(dir.resolve("secret.txt"), "keep");
        String url = service.store(new MockMultipartFile("image", "a.jpg", "image/jpeg", "x".getBytes()));

        service.deleteQuietly("/media/images/../../secret.txt");
        service.deleteQuietly("https://example.com/a.png");
        service.deleteQuietly(null);
        service.deleteQuietly(url);

        assertTrue(Files.exists(outside));
        try (var files = Files.list(dir.resolve("images"))) {
            assertFalse(files.findAny().isPresent());
        }
    }
}
