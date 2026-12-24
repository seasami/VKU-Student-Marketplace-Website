package com.studentmarketplace.services;

import java.sql.SQLException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import com.studentmarketplace.models.Moderator;
import com.studentmarketplace.repositories.ModeratorRepository;
import com.studentmarketplace.utilities.DateUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class ModeratorProfileService {
    public record ProfileInput(String fullName, String gender, String dob, String moderatorCode,
                               String department, String phone) {}

    private final ModeratorRepository repository = new ModeratorRepository();
    private final AuthService auth;

    public ModeratorProfileService(AuthService auth) {
        this.auth = auth;
    }

    public Moderator mine(HttpServletRequest request) throws SQLException {
        var user = auth.requireActiveAccount(request);
        if (!"MODERATOR".equals(user.getRole())) throw new SecurityException("Chỉ dành cho kiểm duyệt viên.");
        return repository.findById(user.getUserId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy hồ sơ kiểm duyệt viên."));
    }

    public boolean update(HttpServletRequest request, Long id, ProfileInput input) throws SQLException {
        var current = mine(request);
        if (!current.userId().equals(id)) throw new SecurityException("Bạn chỉ được sửa hồ sơ của mình.");
        ValidationUtil.requireText(input.fullName(), "Họ tên", 160);
        ValidationUtil.oneOf(input.gender(), "Giới tính", "MALE", "FEMALE", "OTHER");
        var dob = DateUtil.parseRequiredDate(input.dob(), "Ngày sinh");
        ValidationUtil.requireAge(dob);
        ValidationUtil.requireText(input.moderatorCode(), "Mã kiểm duyệt viên", 40);
        ValidationUtil.requireText(input.department(), "Phòng ban", 120);
        ValidationUtil.requireText(input.phone(), "Số điện thoại", 10);
        ValidationUtil.requirePhoneNumber(input.phone());
        var profile = new Moderator(id, input.fullName().strip(), input.gender(), dob,
                input.moderatorCode().strip(), input.department().strip(), input.phone());
        if (current.equals(profile)) return false;
        try {
            repository.update(profile);
            return true;
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new IllegalArgumentException("Mã kiểm duyệt viên hoặc số điện thoại đã được sử dụng.", e);
            }
            throw e;
        }
    }
}
