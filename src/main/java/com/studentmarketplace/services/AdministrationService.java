package com.studentmarketplace.services;

import static com.studentmarketplace.repositories.AdminRepositorySql.*;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;

import java.sql.Connection;
import org.springframework.scheduling.annotation.Scheduled;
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
        Long actor = auth.requireAdmin(request, "quản lý danh mục");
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
            return inTransaction(c -> {
                Long saved = id == null ? categories.insert(c,category) : id;
                if (id != null && categories.update(c,category) == 0) throw new ItemNotFoundException("Không tìm thấy danh mục.");
                audit(c,actor,id == null ? "CATEGORY_CREATE" : "CATEGORY_UPDATE",saved,name + " · " + input.status());
                return saved;
            });
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new IllegalArgumentException("Đã có danh mục cùng tên trong nhóm này.", exception);
            }
            if ("45000".equals(exception.getSQLState())) {
                throw new IllegalArgumentException("Không thể chọn chính danh mục hoặc danh mục con làm cha.", exception);
            }
            if ("23503".equals(exception.getSQLState())) {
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
        Long actor = auth.requireAdmin(request, "xóa danh mục");
        try {
            inTransaction(c -> {
                if (categories.delete(c,id) == 0) throw new ItemNotFoundException("Không tìm thấy danh mục.");
                audit(c,actor,"CATEGORY_DELETE",id,"Xóa danh mục");
                return null;
            });
        } catch (SQLException exception) {
            if ("23503".equals(exception.getSQLState())) {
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

    public record StatusChange(String status, String reason, Integer days) {}

    private static void notice(Connection c, Long user, String title, String reason) throws SQLException {
        update(c, "INSERT INTO moderation_notice(user_id,audit_id,title,reason) VALUES (?,currval(pg_get_serial_sequence('admin_audit','audit_id')),?,?)",
                user,title,reason);
    }

    public void accountStatus(HttpServletRequest request, Long id, StatusChange input) throws SQLException {
        Long actor = auth.requireAdmin(request, "đổi trạng thái tài khoản");
        if (actor.equals(id)) throw new IllegalArgumentException("Không thể đổi trạng thái tài khoản đang dùng.");
        String status = input.status();
        ValidationUtil.oneOf(status, "Trạng thái", "ACTIVE","LOCKED","DISABLED");
        boolean lock = "LOCKED".equals(status);
        if (lock) ValidationUtil.requireText(input.reason(), "Lý do khóa", 500);
        Integer days = input.days();
        if (days != null && (!lock || !List.of(1,3,7,30).contains(days))) {
            throw new IllegalArgumentException("Thời hạn khóa không hợp lệ.");
        }
        inTransaction(c -> {
            // Serialize administrator changes so two administrators cannot disable each other.
            var admins = rows(c,"SELECT user_id FROM app_user WHERE role='ADMIN' AND status='ACTIVE' ORDER BY user_id FOR UPDATE");
            if (admins.stream().noneMatch(row -> actor.toString().equals(row.get("user_id").toString()))) {
                throw new SecurityException("Quyền quản trị đã thay đổi.");
            }
            String old = users.findStatusForUpdate(c,id).orElseThrow(() -> new ItemNotFoundException("Không tìm thấy tài khoản."));
            if (status.equals(old) && !lock) return null;
            update(c,"UPDATE app_user SET status=?,locked_until=NOW()+(? * INTERVAL '1 DAY') WHERE user_id=?",status,days,id);
            if (rows(c,"SELECT user_id FROM app_user WHERE role='ADMIN' AND status='ACTIVE' LIMIT 1").isEmpty()) {
                throw new IllegalStateException("Phải giữ ít nhất một quản trị viên hoạt động.");
            }
            String duration = days == null ? "vô thời hạn" : days + " ngày";
            audit(c,actor,"ACCOUNT_STATUS",id,old + " → " + status + (lock ? " · " + duration + " · " + input.reason() : ""));
            if (lock) notice(c,id,"Tài khoản bị khóa " + duration,input.reason());
            return null;
        });
    }

    @Scheduled(fixedDelay=60000, initialDelay=60000)
    public void unlockExpired() throws SQLException {
        inTransaction(c -> {
            var due = rows(c,"""
                    SELECT user_id FROM app_user WHERE status='LOCKED' AND locked_until<=NOW()
                    ORDER BY locked_until LIMIT 100 FOR UPDATE SKIP LOCKED
                    """);
            for (var row : due) {
                Long id = Long.valueOf(row.get("user_id").toString());
                update(c,"UPDATE app_user SET status='ACTIVE',locked_until=NULL WHERE user_id=?",id);
                audit(c,null,"ACCOUNT_UNLOCK",id,"Hết thời gian khóa");
            }
            return null;
        });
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

    public void moderateListing(HttpServletRequest request, Long id, StatusChange input) throws SQLException {
        Long actor = auth.requireAdmin(request, "kiểm duyệt tin đăng");
        String status = input.status();
        ValidationUtil.oneOf(status,"Trạng thái","HIDDEN","ACTIVE","REMOVED");
        boolean remove = "REMOVED".equals(status);
        if (remove) ValidationUtil.requireText(input.reason(),"Lý do gỡ tin",500);
        inTransaction(c -> {
            var listing = rows(c,"SELECT status,seller_id FROM product WHERE product_id=? FOR UPDATE",id);
            if (listing.isEmpty()) throw new SellerListingService.ListingNotFoundException();
            String old = listing.getFirst().get("status").toString();
            if (old.equals(status)) return null;
            if (products.moderate(c,id,status) == 0) throw new IllegalStateException("Không thể đổi trạng thái tin đăng.");
            audit(c,actor,"LISTING_STATUS",id,old + " → " + status + (remove ? " · " + input.reason() : ""));
            if (remove) notice(c,Long.valueOf(listing.getFirst().get("seller_id").toString()),"Tin #" + id + " đã bị gỡ",input.reason());
            return null;
        });
    }
}
