package com.studentmarketplace.services;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.studentmarketplace.models.ProductDetail;
import com.studentmarketplace.repositories.CategoryRepository;
import com.studentmarketplace.repositories.ProductDetailRepository;
import com.studentmarketplace.repositories.ProductImageRepository;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.repositories.ReviewRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class MarketplaceService {
    private static final int PAGE_SIZE = 24;
    private static final String[] CONDITIONS = {"NEW", "LIKE_NEW", "GOOD", "FAIR", "FOR_PARTS"};
    private final ReviewRepository reviews = new ReviewRepository();
    private final ProductRepository products = new ProductRepository();
    private final CategoryRepository categories = new CategoryRepository();
    private final ProductDetailRepository details = new ProductDetailRepository();
    private final ProductImageRepository images = new ProductImageRepository();

    public record CategoryOption(String id, String parentId, String name) {}
    public record Image(String path, String alt) {}
    public record ListingCard(String id, String title, BigDecimal price, String condition, String category, Image image) {}
    public record ListingPage(List<ListingCard> listings, List<CategoryOption> categories, int page, boolean hasNext) {}
    public record ListingDetail(ListingCard listing, String description, String seller, int stock,
                                LocalDate postedOn, ProductDetail details, List<Image> images, boolean ownListing,
                                String sellerId, boolean sold, ReviewRepository.SellerReviews reviews) {}
    public record SellerItem(ListingCard listing, boolean sold) {}
    public record SellerPage(String seller, List<SellerItem> listings, ReviewRepository.SellerReviews reviews) {}

    private boolean sold(ProductRepository.Listing row) {
        return "SOLD".equals(row.product().getStatus()) || row.product().getStockQuantity() == 0;
    }

    public Optional<SellerPage> sellerPage(Long sellerId) throws SQLException {
        var rows = products.publicListingsBySeller(sellerId);
        if (rows.isEmpty()) return Optional.empty();
        var items = rows.stream().map(row -> new SellerItem(toCard(row), sold(row))).toList();
        return Optional.of(new SellerPage(rows.getFirst().sellerName(), items, reviews.sellerReviews(sellerId, false)));
    }

    public ReviewRepository.SellerReviews allSellerReviews(Long sellerId) throws SQLException {
        return reviews.sellerReviews(sellerId, true);
    }

    public ListingPage browse(String keyword, String category, String minPrice, String maxPrice,
                              String condition, String page, String sort) throws SQLException {
        String search = optionalText(keyword);
        if (search != null) {
            ValidationUtil.requireText(search, "Từ khóa", 180);
        }
        String selectedCategory = optionalText(category);
        Long categoryId = selectedCategory == null ? null : ValidationUtil.parseId(selectedCategory);
        BigDecimal minimum = parsePrice(minPrice, "Giá từ");
        BigDecimal maximum = parsePrice(maxPrice, "Giá đến");
        if (minimum != null && maximum != null && minimum.compareTo(maximum) > 0) {
            throw new IllegalArgumentException("Giá từ không được lớn hơn giá đến.");
        }
        String selectedCondition = optionalText(condition);
        if (selectedCondition != null) {
            selectedCondition = selectedCondition.toUpperCase(Locale.ROOT);
            ValidationUtil.oneOf(selectedCondition, "Tình trạng", CONDITIONS);
        }
        String pageNumber = optionalText(page);
        long requestedPage = pageNumber == null ? 1L : ValidationUtil.parseId(pageNumber);
        if (requestedPage > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Số trang vượt quá giới hạn.");
        }
        List<ProductRepository.Listing> rows = products.searchListings(search, categoryId, minimum, maximum,
                selectedCondition, sort, PAGE_SIZE + 1, (requestedPage - 1) * PAGE_SIZE);
        return new ListingPage(rows.stream().limit(PAGE_SIZE).map(this::toCard).toList(),
                categoryOptions(), (int) requestedPage, rows.size() > PAGE_SIZE);
    }

    public List<CategoryOption> categoryOptions() throws SQLException {
        return categories.search(null, null, "ACTIVE", null).stream()
                .map(categoryItem -> new CategoryOption(categoryItem.getCategoryId().toString(),
                        categoryItem.getParentCategoryId() == null ? null : categoryItem.getParentCategoryId().toString(),
                        categoryItem.getCategoryName()))
                .toList();
    }

    public Optional<ListingDetail> findListing(Long id, Long viewer) throws SQLException {
        var listing = products.findPublicListing(id);
        if (listing.isEmpty()) {
            return Optional.empty();
        }
        var row = listing.get();
        var product = row.product();
        var detail = details.findById(id).orElse(null);
        var gallery = images.findByProductId(id).stream()
                .map(image -> new Image(image.getStoragePath(), image.getAltText()))
                .toList();
        return Optional.of(new ListingDetail(toCard(row), product.getDescription(), row.sellerName(),
                product.getStockQuantity(), product.getCreatedAt().toLocalDate(), detail, gallery,
                product.getSellerId().equals(viewer), product.getSellerId().toString(), sold(row),
                reviews.sellerReviews(product.getSellerId(), false)));
    }

    private ListingCard toCard(ProductRepository.Listing row) {
        var product = row.product();
        Image cover = row.imagePath() == null ? null : new Image(row.imagePath(), row.imageAlt());
        return new ListingCard(product.getProductId().toString(), product.getTitle(), product.getPrice(),
                product.getItemCondition(), row.categoryName(), cover);
    }

    private static String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static BigDecimal parsePrice(String value, String name) {
        String amount = optionalText(value);
        if (amount == null) {
            return null;
        }
        if (!amount.matches("[0-9]{1,10}(?:\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException(name + " phải là số không âm, tối đa 10 chữ số và 2 chữ số thập phân.");
        }
        return new BigDecimal(amount);
    }
}
