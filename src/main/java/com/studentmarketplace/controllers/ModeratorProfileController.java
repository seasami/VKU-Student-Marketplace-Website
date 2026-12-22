package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import com.studentmarketplace.models.Moderator;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.ModeratorProfileService;
import com.studentmarketplace.utilities.ValidationUtil;

@Controller
public class ModeratorProfileController {
    private final AuthService auth;
    private final ModeratorProfileService profiles;

    public ModeratorProfileController(AuthService auth, ModeratorProfileService profiles) {
        this.auth = auth;
        this.profiles = profiles;
    }

    public record ProfileView(String userId, Moderator profile) {}
    public record ProfileResult(String message, String nextPage) {}

    @GetMapping("/moderator/profile")
    public String profile(HttpServletRequest request) throws SQLException {
        return auth.isModerator(request) ? "moderator/profile" : "redirect:/access-denied";
    }

    @GetMapping("/api/moderators/me")
    public ResponseEntity<ProfileView> mine(HttpServletRequest request) throws SQLException {
        var profile = profiles.mine(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ProfileView(profile.userId().toString(), profile));
    }

    @PutMapping("/api/moderators/{id}/profile")
    @ResponseBody
    public ProfileResult updateProfile(HttpServletRequest request, @PathVariable String id,
                                @RequestBody ModeratorProfileService.ProfileInput input) throws SQLException {
        boolean complete = auth.hasCompletedProfile(request);
        boolean changed = profiles.update(request, ValidationUtil.parseId(id), input);
        String next = !complete && auth.hasCompletedProfile(request) ? "/moderator" : null;
        return new ProfileResult(changed ? "Đã lưu hồ sơ kiểm duyệt viên." : "Hồ sơ không có thay đổi.", next);
    }
}
