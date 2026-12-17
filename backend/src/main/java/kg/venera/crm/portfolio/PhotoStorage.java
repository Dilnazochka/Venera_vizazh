package kg.venera.crm.portfolio;

import kg.venera.crm.common.ApiException;
import kg.venera.crm.config.SalonProperties;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Хранит фотографии в папке uploads. */
@Component
public class PhotoStorage {
    private static final int MAX_SIDE = 1200;
    private final Path folder;

    public PhotoStorage(SalonProperties salon) {
        this.folder = Path.of(salon.uploads()).toAbsolutePath().normalize();
    }

    /**
     * Проверяет, что это действительно картинка, уменьшает её и сохраняет заново как JPEG.
     * Имя файла создаёт сервер, а скрытые данные фото (место съёмки, телефон) при этом удаляются.
     */
    public String save(byte[] bytes) throws IOException {
        var image = read(bytes);
        double scale = Math.min(1, (double) MAX_SIDE / Math.max(image.getWidth(), image.getHeight()));
        int w = Math.max(1, (int) (image.getWidth() * scale)), h = Math.max(1, (int) (image.getHeight() * scale));
        var result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, w, h, Color.WHITE, null);
        g.dispose();
        Files.createDirectories(folder);
        var name = UUID.randomUUID() + ".jpg";
        ImageIO.write(result, "jpg", folder.resolve(name).toFile());
        return name;
    }

    private static BufferedImage read(byte[] bytes) throws IOException {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw ApiException.badRequest("Загрузите фото в формате JPEG или PNG");
            var reader = readers.next();
            try {
                reader.setInput(input);
                // Размер проверяется до загрузки: маленький файл может распаковаться в огромную картинку
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 50_000_000) throw ApiException.badRequest("Фото слишком большое");
                return reader.read(0);
            } catch (IOException | RuntimeException e) {
                if (e instanceof ApiException api) throw api;
                throw ApiException.badRequest("Не получилось прочитать фото. Попробуйте другой файл");
            } finally {
                reader.dispose();
            }
        }
    }

    public byte[] load(String name) throws IOException {
        var file = folder.resolve(name).normalize();
        if (!file.startsWith(folder) || !Files.isRegularFile(file)) throw ApiException.notFound("Фото не найдено");
        return Files.readAllBytes(file);
    }

    public void delete(String name) throws IOException {
        var file = folder.resolve(name).normalize();
        if (file.startsWith(folder)) Files.deleteIfExists(file);
    }
}
