package com.studentmarketplace.services;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.studentmarketplace.repositories.AvatarRepository;

@Service
public class AvatarService {
    private static final int MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
    private static final int MAX_DIMENSION = 4096;
    private static final int AVATAR_SIZE = 256;

    private final AvatarRepository avatars = new AvatarRepository();
    private final AuthService auth;

    public AvatarService(AuthService auth) {
        this.auth = auth;
    }

    public boolean exists(Long userId) throws SQLException {
        return avatars.exists(userId);
    }

    public Optional<byte[]> findMine(HttpServletRequest request) throws SQLException {
        return avatars.find(auth.getCurrentUserId(request));
    }

    public void updateMine(HttpServletRequest request, MultipartFile file) throws SQLException {
        Long userId = auth.getCurrentUserId(request);
        if (file.isEmpty() || file.getSize() > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("Chọn ảnh đại diện có dung lượng tối đa 2 MB.");
        }
        avatars.save(userId, normalize(file));
    }

    public void deleteMine(HttpServletRequest request) throws SQLException {
        avatars.delete(auth.getCurrentUserId(request));
    }

    private static byte[] normalize(MultipartFile file) {
        try (var input = file.getInputStream(); var imageInput = new MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Ảnh đại diện phải là JPEG hoặc PNG.");
            }
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"JPEG".equalsIgnoreCase(format) && !"PNG".equalsIgnoreCase(format)) {
                    throw new IllegalArgumentException("Ảnh đại diện phải là JPEG hoặc PNG.");
                }
                reader.setInput(imageInput, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw new IllegalArgumentException("Kích thước ảnh tối đa là 4096 × 4096 pixel.");
                }
                int side = Math.min(width, height);
                var parameters = reader.getDefaultReadParam();
                parameters.setSourceRegion(new Rectangle((width - side) / 2, (height - side) / 2, side, side));
                int step = Math.max(1, side / (2 * AVATAR_SIZE));
                parameters.setSourceSubsampling(step, step, 0, 0);
                return squarePng(reader.read(0, parameters));
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Không đọc được ảnh đại diện.", exception);
        }
    }

    private static byte[] squarePng(BufferedImage source) throws IOException {
        int size = Math.min(AVATAR_SIZE, source.getWidth());
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, size, size);
            graphics.drawImage(source, 0, 0, size, size, null);
        } finally {
            graphics.dispose();
        }
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }
}
