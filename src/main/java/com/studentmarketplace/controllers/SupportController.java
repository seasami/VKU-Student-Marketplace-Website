package com.studentmarketplace.controllers;

import java.sql.SQLException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.SupportService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class SupportController {
    private final AuthService auth;
    private final SupportService support;

    public SupportController(AuthService auth, SupportService support) {
        this.auth = auth;
        this.support = support;
    }

    public record Created(String id) {}
    public record MessageInput(String body) {}
    public record Action(String action, String note) {}

    @GetMapping(path = "/marketplace/support", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView page(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        if (!auth.isLoggedIn(request)) return new ModelAndView("redirect:/login");
        return new ModelAndView("support/index").addObject("studentViewer", auth.isStudent(request));
    }

    @GetMapping("/api/marketplace/support")
    public List<SupportService.TicketView> list(HttpServletRequest request, HttpServletResponse response,
                                               @RequestParam(name = "status", required = false) String status) throws SQLException {
        noStore(response);
        Long actor = auth.requireProfileCompleted(request);
        return support.list(actor, auth.isAdmin(request), status);
    }

    @PostMapping(path = "/api/marketplace/support", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Created create(HttpServletRequest request, @RequestBody SupportService.Input input) throws SQLException {
        return new Created(support.create(auth.requireStudentProfile(request), input).toString());
    }

    @GetMapping("/api/marketplace/support/{id}")
    public SupportService.Detail detail(HttpServletRequest request, HttpServletResponse response,
                                        @PathVariable("id") String id) throws SQLException {
        noStore(response);
        Long actor = auth.requireProfileCompleted(request);
        return support.detail(actor, auth.isAdmin(request), ValidationUtil.parseId(id));
    }

    @PostMapping(path = "/api/marketplace/support/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reply(HttpServletRequest request, @PathVariable("id") String id, @RequestBody MessageInput input)
            throws SQLException {
        Long actor = auth.requireProfileCompleted(request);
        support.reply(actor, auth.isAdmin(request), ValidationUtil.parseId(id), input.body());
    }

    @PostMapping(path = "/api/admin/support/{id}/actions", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void act(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Action input) throws SQLException {
        Long admin = auth.requireAdmin(request, "xử lý phiếu hỗ trợ");
        support.act(admin, ValidationUtil.parseId(id), input.action(), input.note());
    }

    private static void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }
}
