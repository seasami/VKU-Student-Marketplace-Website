package com.studentmarketplace.services;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.studentmarketplace.models.Product;
import com.studentmarketplace.models.ProductImage;
import com.studentmarketplace.repositories.CategoryRepository;
import com.studentmarketplace.repositories.DatabaseConnection;
import com.studentmarketplace.repositories.ProductImageRepository;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class SellerListingService {
    private static final List<String> EDITABLE = List.of("DRAFT", "ACTIVE", "HIDDEN");
    private static final int MAX_IMAGES = 5;
    private final ProductRepository products = new ProductRepository();
    private final CategoryRepository categories = new CategoryRepository();
    private final ProductImageRepository images = new ProductImageRepository();
    private final Path uploadDirectory;

    public SellerListingService(@Value("${MARKETPLACE_UPLOAD_DIR:uploads/listings}") String uploadDirectory) {
        this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    public record Input(String title, String description, String categoryId, String price, Integer stock, String condition) {}
    public record Listing(String id, String categoryId, String title, String description, BigDecimal price,
                          int stock, String condition, String status, boolean editable) {}
    public static class ListingNotFoundException extends RuntimeException {
        public ListingNotFoundException() {
            super("Không tìm thấy tin đăng.");
        }
    }

    public List<Listing> findMine(Long seller) throws SQLException {
        return products.search(null, null, seller, null, null, null, null, null).stream()
                .filter(product -> !"REMOVED".equals(product.getStatus()))
                .sorted(java.util.Comparator.comparing(Product::getUpdatedAt).reversed()
                        .thenComparing(Product::getProductId, java.util.Comparator.reverseOrder()))
                .map(this::toListing).toList();
    }

    public List<MarketplaceService.Image> images(Long seller, Long id) throws SQLException {
        requireOwned(seller, id);
        return images.findByProductId(id).stream()
                .map(image -> new MarketplaceService.Image(image.getStoragePath(), image.getAltText())).toList();
    }

    public Long create(Long seller, Input input, List<MultipartFile> files) throws SQLException, IOException {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng thêm ít nhất một ảnh sản phẩm.");
        }
        if (files.size() > MAX_IMAGES) {
            throw new IllegalArgumentException("Mỗi tin chỉ được tải tối đa " + MAX_IMAGES + " ảnh.");
        }
        Product product = validateInput(seller, input);
        if (product.getStockQuantity() < 1) {
            throw new IllegalArgumentException("Số lượng khi đăng bán phải ít nhất là 1.");
        }
        product.setStatus("ACTIVE");
        var stored = new ArrayList<Path>();
        boolean committed = false;
        try {
            for (MultipartFile file : files) {
                stored.add(storeImage(file));
            }
            try (Connection connection = DatabaseConnection.getConnection()) {
                connection.setAutoCommit(false);
                try {
                    Long id = products.insert(connection, product);
                    for (int index = 0; index < stored.size(); index++) {
                        String url = "/listing-images/" + stored.get(index).getFileName();
                        images.insert(connection, new ProductImage(null, id, url, product.getTitle(), index, null));
                    }
                    connection.commit();
                    committed = true;
                    return id;
                } catch (SQLException | RuntimeException exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackError) {
                        exception.addSuppressed(rollbackError);
                    }
                    throw exception;
                }
            }
        } catch (SQLException | IOException | RuntimeException exception) {
            if (!committed) {
                for (Path file : stored) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (IOException cleanupError) {
                        exception.addSuppressed(cleanupError);
                    }
                }
            }
            throw exception;
        }
    }

    public void update(Long seller, Long id, Input input) throws SQLException {
        requireEditable(requireOwned(seller, id));
        Product details = validateInput(seller, input);
        Product product = new Product(id, seller, details.getCategoryId(), details.getTitle(),
                details.getDescription(), details.getPrice(), details.getStockQuantity(), details.getItemCondition(),
                null, null, null);
        if (products.updateOwned(product) == 0) {
            throw new IllegalStateException("Không thể cập nhật tin khi trạng thái đã đổi hoặc số lượng đang liên quan đến đơn hàng.");
        }
    }

    public void changeStatus(Long seller, Long id, String status) throws SQLException {
        ValidationUtil.oneOf(status, "Trạng thái", "ACTIVE", "HIDDEN", "SOLD");
        Product product = requireOwned(seller, id);
        if (status.equals(product.getStatus())) {
            return;
        }
        requireEditable(product);
        if (products.updateOwnedStatus(id, seller, status) == 0) {
            throw new IllegalStateException("Không thể đổi trạng thái tin. Hãy kiểm tra tồn kho và đơn hàng đang xử lý.");
        }
    }

    public MarketplaceService.Image upload(Long seller, Long id, MultipartFile file) throws SQLException, IOException {
        requireEditable(requireOwned(seller, id));
        Path stored = storeImage(file);
        String url = "/listing-images/" + stored.getFileName();
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Product product = products.lockOwned(connection, id, seller).orElseThrow(ListingNotFoundException::new);
                requireEditable(product);
                var current = images.findByProductId(connection, id);
                if (current.size() >= MAX_IMAGES) {
                    throw new IllegalStateException("Mỗi tin chỉ được tải tối đa " + MAX_IMAGES + " ảnh.");
                }
                int sortOrder = current.isEmpty() ? 0 : current.getLast().getSortOrder();
                if (!current.isEmpty() && sortOrder < 65535) {
                    sortOrder++;
                }
                images.insert(connection, new ProductImage(null, id, url, product.getTitle(), sortOrder, null));
                connection.commit();
                return new MarketplaceService.Image(url, product.getTitle());
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    exception.addSuppressed(rollbackError);
                }
                throw exception;
            }
        } catch (SQLException | RuntimeException exception) {
            try {
                Files.deleteIfExists(stored);
            } catch (IOException cleanupError) {
                exception.addSuppressed(cleanupError);
            }
            throw exception;
        }
    }

    public Path findImage(Long viewer, String filename) throws SQLException {
        if (!filename.matches("[a-f0-9-]{36}\\.(png|jpg)")) {
            throw new ListingNotFoundException();
        }
        ProductImage image = images.findByStoragePath("/listing-images/" + filename)
                .orElseThrow(ListingNotFoundException::new);
        Product product = products.findById(image.getProductId()).orElseThrow(ListingNotFoundException::new);
        if (!product.getSellerId().equals(viewer) && products.findAvailableListing(product.getProductId()).isEmpty()) {
            throw new ListingNotFoundException();
        }
        Path file = uploadDirectory.resolve(filename);
        if (!Files.isRegularFile(file)) {
            throw new ListingNotFoundException();
        }
        return file;
    }

    private Path storeImage(MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("Ảnh phải có dung lượng từ 1 byte đến 5 MB.");
        }
        try (var input = new MemoryCacheImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Chỉ chấp nhận ảnh JPEG hoặc PNG.");
            }
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                boolean png = "png".equalsIgnoreCase(format);
                if (!png && !"jpeg".equalsIgnoreCase(format)) {
                    throw new IllegalArgumentException("Chỉ chấp nhận ảnh JPEG hoặc PNG.");
                }
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 16_000_000L) {
                    throw new IllegalArgumentException("Ảnh không được vượt quá 16 triệu điểm ảnh.");
                }
                var pixels = reader.read(0);
                Files.createDirectories(uploadDirectory);
                Path stored = uploadDirectory.resolve(UUID.randomUUID() + (png ? ".png" : ".jpg"));
                try {
                    if (!ImageIO.write(pixels, png ? "png" : "jpeg", stored.toFile())) {
                        throw new IOException("Không thể lưu ảnh sản phẩm.");
                    }
                    return stored;
                } catch (IOException exception) {
                    Files.deleteIfExists(stored);
                    throw exception;
                }
            } catch (javax.imageio.IIOException exception) {
                throw new IllegalArgumentException("File ảnh bị hỏng hoặc không đọc được.", exception);
            } finally {
                reader.dispose();
            }
        }
    }

    private Product validateInput(Long seller, Input input) throws SQLException {
        ValidationUtil.requireText(input.title(), "Tiêu đề", 180);
        ValidationUtil.requireText(input.description(), "Mô tả", 10_000);
        Long categoryId = ValidationUtil.parseId(input.categoryId());
        if (categories.findById(categoryId).filter(category -> "ACTIVE".equals(category.getStatus())).isEmpty()) {
            throw new IllegalArgumentException("Danh mục không tồn tại hoặc đã ngừng hoạt động.");
        }
        if (input.price() == null || !input.price().matches("[0-9]{1,10}(?:\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Giá phải là số không âm và có tối đa 2 chữ số thập phân.");
        }
        if (input.stock() == null || input.stock() < 0) {
            throw new IllegalArgumentException("Số lượng phải là số nguyên không âm.");
        }
        ValidationUtil.oneOf(input.condition(), "Tình trạng", "NEW", "LIKE_NEW", "GOOD", "FAIR", "FOR_PARTS");
        return new Product(seller, categoryId, input.title().strip(), input.description().strip(),
                new BigDecimal(input.price()), input.stock(), input.condition());
    }

    private Product requireOwned(Long seller, Long id) throws SQLException {
        return products.findById(id).filter(product -> product.getSellerId().equals(seller))
                .orElseThrow(ListingNotFoundException::new);
    }

    private static void requireEditable(Product product) {
        if (!EDITABLE.contains(product.getStatus())) {
            throw new IllegalStateException("Tin đã bán, bị gỡ hoặc đang được giữ chỗ nên không thể chỉnh sửa.");
        }
    }

    private Listing toListing(Product product) {
        return new Listing(product.getProductId().toString(), product.getCategoryId().toString(), product.getTitle(),
                product.getDescription(), product.getPrice(), product.getStockQuantity(), product.getItemCondition(),
                product.getStatus(), EDITABLE.contains(product.getStatus()));
    }
}
