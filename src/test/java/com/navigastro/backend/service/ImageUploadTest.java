package com.navigastro.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.navigastro.backend.config.AppLimits;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.ErrorCode;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

/** Yükleme: görsel gerçekten çözülür, bağlama göre küçültülür, JPEG olarak yeniden kodlanır. */
class ImageUploadTest {

    @TempDir Path dir;
    FileStorageService storage;
    final UUID restaurant = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        storage = new FileStorageService(dir.toString(), new AppLimits(5 * 1024 * 1024, 8));
    }

    private static byte[] image(int w, int h, int type, String format, Color fill) throws IOException {
        BufferedImage img = new BufferedImage(w, h, type);
        Graphics2D g = img.createGraphics();
        if (fill != null) {
            g.setColor(fill);
            g.fillRect(0, 0, w, h);
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private BufferedImage stored(String relativePath) throws IOException {
        return ImageIO.read(dir.resolve(relativePath).toFile());
    }

    private String upload(String context, byte[] bytes, String contentType) {
        return storage.store(restaurant, context, new MockMultipartFile("file", "x", contentType, bytes));
    }

    @Test
    void largeImageIsScaledDownToTheContextLimitKeepingAspectRatio() throws IOException {
        byte[] big = image(4000, 3000, BufferedImage.TYPE_INT_RGB, "png", Color.ORANGE);
        BufferedImage out = stored(upload("products", big, "image/png"));
        assertEquals(1200, out.getWidth());
        assertEquals(900, out.getHeight());
    }

    @Test
    void limitDependsOnContext() throws IOException {
        byte[] big = image(2000, 2000, BufferedImage.TYPE_INT_RGB, "png", Color.BLUE);
        assertEquals(512, stored(upload("logo", big, "image/png")).getWidth());
        assertEquals(1600, stored(upload("cover", big, "image/png")).getWidth());
    }

    @Test
    void smallImageIsNeverEnlarged() throws IOException {
        byte[] small = image(300, 200, BufferedImage.TYPE_INT_RGB, "png", Color.GREEN);
        BufferedImage out = stored(upload("products", small, "image/png"));
        assertEquals(300, out.getWidth());
        assertEquals(200, out.getHeight());
    }

    @Test
    void storedFileIsMuchSmallerThanTheOriginal() throws IOException {
        // Yumuşak degrade: 5 MB yükleme sınırının altında kalır ama boyutu hedeften büyüktür.
        BufferedImage photoLike = new BufferedImage(3000, 2000, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 3000; x++) {
            for (int y = 0; y < 2000; y++) {
                photoLike.setRGB(x, y, ((x * 255 / 3000) << 16) | ((y * 255 / 2000) << 8) | ((x + y) * 255 / 5000));
            }
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(photoLike, "png", png);
        assertTrue(png.size() < 5 * 1024 * 1024, "test görseli yükleme sınırının altında olmalı");
        String path = upload("products", png.toByteArray(), "image/png");
        assertTrue(Files.size(dir.resolve(path)) < png.size() / 3, "yeniden kodlanan dosya en az 3 kat küçük olmalı");
    }

    @Test
    void transparentPixelsBecomeWhite() throws IOException {
        byte[] transparent = image(100, 100, BufferedImage.TYPE_INT_ARGB, "png", null); // tamamen saydam
        BufferedImage out = stored(upload("logo", transparent, "image/png"));
        int rgb = out.getRGB(50, 50) & 0xFFFFFF;
        assertTrue((rgb >> 16 & 0xFF) > 245 && (rgb >> 8 & 0xFF) > 245 && (rgb & 0xFF) > 245, "saydam alan beyaz olmalı");
    }

    @Test
    void outputIsAlwaysJpegEvenForPngInput() throws IOException {
        String path = upload("products", image(50, 50, BufferedImage.TYPE_INT_RGB, "png", Color.RED), "image/png");
        assertTrue(path.endsWith(".jpg"));
        byte[] head = Files.readAllBytes(dir.resolve(path));
        assertEquals((byte) 0xFF, head[0]);
        assertEquals((byte) 0xD8, head[1]);
    }

    @Test
    void notAnImageIsRejectedEvenIfTheContentTypeClaimsOtherwise() {
        BadRequestException ex = assertThrows(
                BadRequestException.class, () -> upload("products", "bu bir görsel değil".getBytes(), "image/jpeg"));
        assertEquals(ErrorCode.UPLOAD_NOT_IMAGE, ex.code());
    }

    @Test
    void hugeDimensionsAreRejectedBeforeDecoding() throws IOException {
        // 7000x7000 tek renkli gri PNG çok küçük bir dosyadır ama bellekte ~49 MB açılırdı (üst sınır 40 MP).
        byte[] bomb = image(7000, 7000, BufferedImage.TYPE_BYTE_GRAY, "png", Color.GRAY);
        assertTrue(bomb.length < 5 * 1024 * 1024, "test görseli yükleme sınırının altında olmalı");
        BadRequestException ex = assertThrows(BadRequestException.class, () -> upload("products", bomb, "image/png"));
        assertEquals(ErrorCode.UPLOAD_NOT_IMAGE, ex.code());
    }

    @Test
    void unknownContextAndNonImageContentTypeAreRejected() {
        byte[] ok = new byte[] {1, 2, 3};
        assertEquals(
                ErrorCode.UPLOAD_INVALID_CONTEXT,
                assertThrows(BadRequestException.class, () -> upload("evil", ok, "image/png")).code());
        assertEquals(
                ErrorCode.UPLOAD_NOT_IMAGE,
                assertThrows(BadRequestException.class, () -> upload("products", ok, "text/plain")).code());
    }

    @Test
    void deleteOnlyTouchesTheRestaurantsOwnFolder() throws IOException {
        String path = upload("products", image(50, 50, BufferedImage.TYPE_INT_RGB, "png", Color.RED), "image/png");
        storage.delete(UUID.randomUUID(), path); // başka restoran: dokunmaz
        assertTrue(Files.exists(dir.resolve(path)));
        storage.delete(restaurant, path);
        assertFalse(Files.exists(dir.resolve(path)));
    }
}
