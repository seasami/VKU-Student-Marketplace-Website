package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.NotificationService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
@RequestMapping("/api/marketplace/notifications")
public class NotificationController {
    private final AuthService auth;
    private final NotificationService notifications;

    public NotificationController(AuthService auth, NotificationService notifications) {
        this.auth = auth;
        this.notifications = notifications;
    }

    @GetMapping
    public ResponseEntity<NotificationService.Inbox> list(HttpServletRequest request) throws SQLException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(notifications.list(auth.requireStudentProfile(request)));
    }

    @PutMapping("/{kind}/{id}/read")
    public ResponseEntity<Void> read(HttpServletRequest request, @PathVariable("kind") String kind,
                                     @PathVariable("id") String id) throws SQLException {
        notifications.markRead(auth.requireStudentProfile(request), kind, ValidationUtil.parseId(id));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/read")
    public ResponseEntity<Void> readAll(HttpServletRequest request) throws SQLException {
        notifications.markAllRead(auth.requireStudentProfile(request));
        return ResponseEntity.noContent().build();
    }
}
