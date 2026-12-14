package back.storage;

import back.exception.AvatarStorageException;
import back.exception.InvalidAvatarException;
import back.exception.UserNotFoundException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class LocalAvatarStorage implements AvatarStorage {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 8_000_000;
    private static final int MAX_IMAGE_DIMENSION = 6000;
    private static final String KEY_PATTERN = "^[a-f0-9-]{36}\\.(jpg|png|webp)$";

    private final Path directory;

    public LocalAvatarStorage(
            @Value("${app.storage.avatar-directory:./uploads/avatars}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.directory);
        } catch (IOException exception) {
            throw new AvatarStorageException("Não foi possível preparar o armazenamento de fotos.", exception);
        }
    }

    @Override
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidAvatarException("Selecione uma imagem para enviar.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new InvalidAvatarException("A foto deve ter no máximo 5 MB.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new AvatarStorageException("Não foi possível ler a foto enviada.", exception);
        }

        String extension = detectImageExtension(bytes);
        String expectedContentType = contentTypeFor(extension);
        String receivedContentType = file.getContentType();
        if (receivedContentType == null
                || !expectedContentType.equalsIgnoreCase(receivedContentType.split(";", 2)[0].trim())) {
            throw new InvalidAvatarException("Envie uma imagem JPEG, PNG ou WebP válida.");
        }

        String key = UUID.randomUUID() + "." + extension;
        Path destination = resolveKey(key);
        try {
            Files.write(destination, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new AvatarStorageException("Não foi possível armazenar a foto enviada.", exception);
        }
        return key;
    }

    @Override
    public AvatarFile load(String key) {
        Path path = resolveKey(key);
        if (!Files.isRegularFile(path)) {
            throw new UserNotFoundException();
        }
        return new AvatarFile(new FileSystemResource(path), contentTypeFor(extensionOf(key)));
    }

    @Override
    public void delete(String key) {
        Path path = resolveKey(key);
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw new AvatarStorageException("Não foi possível remover a foto armazenada.", exception);
        }
    }

    private static String detectImageExtension(byte[] bytes) {
        if (isPng(bytes)) {
            validateRasterImage(bytes, "png");
            return "png";
        }
        if (isJpeg(bytes)) {
            validateRasterImage(bytes, "jpeg");
            return "jpg";
        }
        if (isWebp(bytes)) {
            return "webp";
        }
        throw new InvalidAvatarException("Envie uma imagem JPEG, PNG ou WebP válida.");
    }

    private static boolean isPng(byte[] bytes) {
        byte[] signature = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a};
        if (bytes.length < signature.length + 12) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 4
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff
                && (bytes[bytes.length - 2] & 0xff) == 0xff
                && (bytes[bytes.length - 1] & 0xff) == 0xd9;
    }

    private static boolean isWebp(byte[] bytes) {
        if (bytes.length < 30
                || !asciiAt(bytes, 0, "RIFF")
                || !asciiAt(bytes, 8, "WEBP")
                || readUnsignedIntLittleEndian(bytes, 4) != bytes.length - 8L) {
            return false;
        }

        int offset = 12;
        boolean hasImageChunk = false;
        while (offset < bytes.length) {
            if (offset + 8 > bytes.length) {
                return false;
            }
            String chunkType = new String(bytes, offset, 4, StandardCharsets.US_ASCII);
            long chunkSize = readUnsignedIntLittleEndian(bytes, offset + 4);
            long dataEnd = offset + 8L + chunkSize;
            long paddedEnd = dataEnd + (chunkSize & 1);
            if (dataEnd > bytes.length || paddedEnd > bytes.length) {
                return false;
            }
            if ("VP8 ".equals(chunkType) && chunkSize >= 10) {
                hasImageChunk = true;
            }
            if ("VP8L".equals(chunkType) && chunkSize >= 5) {
                hasImageChunk = true;
            }
            if ("VP8X".equals(chunkType) && chunkSize != 10) {
                return false;
            }
            offset = (int) paddedEnd;
        }
        return offset == bytes.length && hasImageChunk;
    }

    private static void validateRasterImage(byte[] bytes, String expectedFormat) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidAvatarException("O arquivo não contém uma imagem válida.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if (!expectedFormat.equalsIgnoreCase(reader.getFormatName())) {
                    throw new InvalidAvatarException("O conteúdo da imagem não corresponde ao formato informado.");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1
                        || width > MAX_IMAGE_DIMENSION
                        || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS
                        || reader.read(0) == null) {
                    throw new InvalidAvatarException("A imagem possui dimensões inválidas ou excede o limite.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new InvalidAvatarException("O arquivo não contém uma imagem válida.");
        }
    }

    private Path resolveKey(String key) {
        if (key == null || !key.matches(KEY_PATTERN)) {
            throw new AvatarStorageException("A referência da foto armazenada é inválida.",
                    new IllegalArgumentException("Invalid avatar key"));
        }
        Path path = directory.resolve(key).normalize();
        if (!path.startsWith(directory)) {
            throw new AvatarStorageException("A referência da foto armazenada é inválida.",
                    new IllegalArgumentException("Avatar key escapes storage directory"));
        }
        return path;
    }

    private static String extensionOf(String key) {
        return key.substring(key.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private static String contentTypeFor(String extension) {
        return switch (extension) {
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> throw new IllegalArgumentException("Unsupported avatar extension");
        };
    }

    private static boolean asciiAt(byte[] bytes, int offset, String value) {
        return offset + value.length() <= bytes.length
                && value.equals(new String(bytes, offset, value.length(), StandardCharsets.US_ASCII));
    }

    private static long readUnsignedIntLittleEndian(byte[] bytes, int offset) {
        return Integer.toUnsignedLong(ByteBuffer.wrap(bytes, offset, Integer.BYTES)
                .order(ByteOrder.LITTLE_ENDIAN)
                .getInt());
    }
}
