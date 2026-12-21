package com.studentmarketplace.controllers;

import java.sql.SQLException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.MessagingService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class MessagingController {
    private final AuthService auth;
    private final MessagingService messaging;

    public MessagingController(AuthService auth, MessagingService messaging) {
        this.auth = auth;
        this.messaging = messaging;
    }

    public record StartConversation(String productId) {}
    public record ConversationId(String id) {}
    public record MessageInput(String body) {}
    public record ReadInput(String throughMessageId) {}

    @GetMapping(path = "/marketplace/messages", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView page(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        if (!auth.isLoggedIn(request)) return new ModelAndView("redirect:/login");
        return new ModelAndView(auth.isStudent(request) ? "messages/index" : "redirect:/access-denied");
    }

    @GetMapping("/api/marketplace/conversations")
    public List<MessagingService.ThreadView> list(HttpServletRequest request, HttpServletResponse response)
            throws SQLException {
        noStore(response);
        return messaging.list(auth.requireStudentProfile(request));
    }

    @PostMapping(path = "/api/marketplace/conversations", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ConversationId start(HttpServletRequest request, @RequestBody StartConversation input) throws SQLException {
        Long actor = auth.requireStudentProfile(request);
        return new ConversationId(messaging.start(actor, ValidationUtil.parseId(input.productId())).toString());
    }

    @GetMapping("/api/marketplace/conversations/{id}")
    public MessagingService.Detail detail(HttpServletRequest request, HttpServletResponse response,
                                          @PathVariable("id") String id) throws SQLException {
        noStore(response);
        return messaging.detail(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @PostMapping(path = "/api/marketplace/conversations/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(HttpServletRequest request, @PathVariable("id") String id, @RequestBody MessageInput input)
            throws SQLException {
        messaging.send(auth.requireStudentProfile(request), ValidationUtil.parseId(id), input.body());
    }

    @PostMapping(path = "/api/marketplace/conversations/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendImage(HttpServletRequest request, @PathVariable String id,
                          @RequestParam(defaultValue = "") String body, @RequestParam MultipartFile image) throws SQLException {
        messaging.sendImage(auth.requireStudentProfile(request), ValidationUtil.parseId(id), body, image);
    }

    @GetMapping(path = "/api/marketplace/messages/{id}/image", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] image(HttpServletRequest request, HttpServletResponse response, @PathVariable String id) throws SQLException {
        noStore(response);
        return messaging.image(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @GetMapping(path = "/api/marketplace/conversations/{id}/avatar", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] avatar(HttpServletRequest request, HttpServletResponse response, @PathVariable String id) throws SQLException {
        noStore(response);
        return messaging.avatar(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @PutMapping(path = "/api/marketplace/conversations/{id}/read", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(HttpServletRequest request, @PathVariable("id") String id, @RequestBody ReadInput input)
            throws SQLException {
        messaging.markRead(auth.requireStudentProfile(request), ValidationUtil.parseId(id),
                ValidationUtil.parseId(input.throughMessageId()));
    }

    private static void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
    }
}
