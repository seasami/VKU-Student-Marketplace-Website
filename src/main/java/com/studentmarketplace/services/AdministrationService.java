package com.studentmarketplace.services;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import com.studentmarketplace.models.Category;
import com.studentmarketplace.models.Product;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.CategoryRepository;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class AdministrationService {
    private final AuthService auth;
    private final UserService accounts = new UserService();
    private final UserRepository users = new UserRepository();
    private final CategoryRepository categories = new CategoryRepository();
    private final ProductRepository products = new ProductRepository();

    public AdministrationService(AuthService auth) {
        this.auth = auth;
    }

    public static class ItemNotFoundException extends RuntimeException {
        public ItemNotFoundException(String message) {
            super(message);
        }
    }

    public record CategoryInput(String name, String parentId, String description, String status) {}
    public record CategoryView(String id, String name, String parentId, String description, String status) {}
    public record AccountInput(String username, String email, String password, String role) {}
    public record AccountView(String id, String username, String email, String role, String status, boolean current) {}
    public record ListingView(String id, String title, String seller, String category, BigDecimal price,
                              int stock, String status) {}

    public List<CategoryView> categories(HttpServletRequest request) throws SQLException {
        auth.requireAdmin(request, "quản lý danh mục");
        return categories.all().stream().sorted(Comparator.comparing(Category::getCategoryName))
                .map(category -> new CategoryView(category.getCategoryId().toString(), category.getCategoryName(),
                        category.getParentCategoryId() == null ? null : category.getParentCategoryId().toString(),
                        category.getDescription(), category.getStatus())).toList();
    }

    public Long saveCategory(HttpServletRequest request, Long id, CategoryInput input) throws SQLException {
        auth.requireAdmin(request, "quản lý danh mục");
        if (id != null && categories.findById(id).isEmpty()) {
            throw new ItemNotFoundException("Không tìm thấy danh mục.");
        }
        String name = input.name() == null ? null : input.name().strip();
        ValidationUtil.requireText(name, "Tên danh mục", 100);
        ValidationUtil.oneOf(input.status(), "Trạng thái danh mục", "ACTIVE", "INACTIVE");
        String description = input.description();
        if (description != null && !description.isBlank()) {
            description = description.strip();
            ValidationUtil.requireText(description, "Mô tả danh mục", 500);
        } else {
            description = null;
        }
        Long parent = input.parentId() == null || input.parentId().isBlank() ? null
                : ValidationUtil.parseId(input.parentId());
        validateCategoryParent(id, parent);
        var category = new Category(id, parent, name, description, input.status(), null);
        try {
            if (id == null) return categories.insert(category);
            categories.update(category);
            return id;
        } catch (SQLException exception) {
            if (exception.getErrorCode() == 1062) {
                throw new IllegalArgumentException("Đã có danh mục cùng tên trong nhóm này.", exception);
            }
            if ("45000".equals(exception.getSQLState())) {
                throw new IllegalArgumentException("Không thể chọn chính danh mục hoặc danh mục con làm cha.", exception);
            }
            if (exception.getErrorCode() == 1452) {
                throw new IllegalArgumentException("Danh mục cha không còn tồn tại.", exception);
            }
            throw exception;
        }
    }

    private void validateCategoryParent(Long id, Long parent) throws SQLException {
        var visited = new HashSet<Long>();
        for (Long current = parent; current != null; ) {
            if (current.equals(id) || !visited.add(current)) {
                throw new IllegalArgumentException("Không thể chọn chính danh mục hoặc danh mục con làm cha.");
            }
            current = categories.findById(current)
                    .orElseThrow(() -> new IllegalArgumentException("Danh mục cha không tồn tại."))
                    .getParentCategoryId();
        }
    }

    public void deleteCategory(HttpServletRequest request, Long id) throws SQLException {
        auth.requireAdmin(request, "xóa danh mục");
        try {
            if (categories.delete(id) == 0) throw new ItemNotFoundException("Không tìm thấy danh mục.");
        } catch (SQLException exception) {
            if (exception.getErrorCode() == 1451) {
                throw new IllegalStateException("Danh mục còn danh mục con hoặc tin đăng. Bạn có thể ngừng hoạt động danh mục.", exception);
            }
            throw exception;
        }
    }

    public List<AccountView> accounts(HttpServletRequest request) throws SQLException {
        Long admin = auth.requireAdmin(request, "quản lý tài khoản");
        return users.all().stream().sorted(Comparator.comparing(User::getUsername))
                .map(user -> new AccountView(user.getUserId().toString(), user.getUsername(), user.getEmail(),
                        user.getRole(), user.getStatus(), admin.equals(user.getUserId()))).toList();
    }

    public Long createAccount(HttpServletRequest request, AccountInput input) throws SQLException {
        auth.requireAdmin(request, "tạo tài khoản");
        String username = input.username() == null ? null : input.username().strip();
        String email = input.email() == null ? null : input.email().strip();
        if ("STUDENT".equals(input.role())) email = ValidationUtil.requireVkuEmail(email);
        return accounts.createAccount(username, email, input.password(), input.role(), request, auth);
    }

    public void accountStatus(HttpServletRequest request, Long id, String status) throws SQLException {
        Long admin = auth.requireAdmin(request, "đổi trạng thái tài khoản");
        if (admin.equals(id)) throw new IllegalArgumentException("Bạn không thể đổi trạng thái tài khoản đang dùng.");
        if (accounts.updateStatus(id, status, request, auth) == UserService.UpdateStatusResult.NOT_FOUND) {
            throw new ItemNotFoundException("Không tìm thấy tài khoản.");
        }
    }

    public void deleteAccount(HttpServletRequest request, Long id) throws SQLException {
        Long admin = auth.requireAdmin(request, "xóa tài khoản");
        if (admin.equals(id)) throw new IllegalArgumentException("Bạn không thể xóa tài khoản đang dùng.");
        accounts.delete(id, request, auth);
    }

    public List<ListingView> listings(HttpServletRequest request) throws SQLException {
        auth.requireAdmin(request, "quản lý tin đăng");
        var sellerNames = new HashMap<Long, String>();
        var categoryNames = new HashMap<Long, String>();
        users.all().forEach(user -> sellerNames.put(user.getUserId(), user.getUsername()));
        categories.all().forEach(category -> categoryNames.put(category.getCategoryId(), category.getCategoryName()));
        return products.all().stream().sorted(Comparator.comparing(Product::getProductId).reversed())
                .map(p -> new ListingView(p.getProductId().toString(), p.getTitle(), sellerNames.get(p.getSellerId()),
                        categoryNames.get(p.getCategoryId()), p.getPrice(), p.getStockQuantity(), p.getStatus())).toList();
    }

    public void moderateListing(HttpServletRequest request, Long id, String status) throws SQLException {
        auth.requireAdmin(request, "kiểm duyệt tin đăng");
        ValidationUtil.oneOf(status, "Trạng thái kiểm duyệt", "HIDDEN", "ACTIVE", "REMOVED");
        var listing = products.findById(id).orElseThrow(SellerListingService.ListingNotFoundException::new);
        if (status.equals(listing.getStatus())) return;
        if (products.moderate(id, status) == 0) {
            throw new IllegalStateException("Không thể chuyển trạng thái này. Để hiện lại, tin phải đang ẩn, còn hàng và có người bán cùng danh mục đang hoạt động.");
        }
    }
}
