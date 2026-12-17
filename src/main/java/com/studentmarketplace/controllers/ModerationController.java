package com.studentmarketplace.controllers;

import java.sql.SQLException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AdministrationService;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.ReportService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class ModerationController {
    private final AuthService auth;
    private final ReportService reports;
    private final AdministrationService admin;

    public ModerationController(AuthService auth, ReportService reports, AdministrationService admin) {
        this.auth = auth;
        this.reports = reports;
        this.admin = admin;
    }

    public record Id(String id) {}
    public record StatusChange(String status) {}
    public record Resolution(String status, String note) {}

    @GetMapping(path = "/marketplace/report", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView reportPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        if (!auth.isLoggedIn(request)) return new ModelAndView("redirect:/access-denied");
        return new ModelAndView("listings/report").addObject("studentViewer", auth.isStudent(request));
    }

    @GetMapping(path = "/admin/manage", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView adminPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        return new ModelAndView(auth.isAdmin(request) ? "admin/manage" : "redirect:/access-denied");
    }

    @PostMapping(path = "/api/marketplace/reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Id submit(HttpServletRequest request, @RequestBody ReportService.Submission input) throws SQLException {
        return new Id(reports.submit(request, input).toString());
    }

    @GetMapping("/api/admin/reports")
    public List<ReportService.ReportView> reports(HttpServletRequest request, HttpServletResponse response,
            @RequestParam(name = "status", required = false) String status) throws SQLException {
        noStore(response);
        return reports.list(request, status);
    }

    @PutMapping(path = "/api/admin/reports/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Resolution input) throws SQLException {
        reports.handle(request, ValidationUtil.parseId(id), input.status(), input.note());
    }

    @GetMapping("/api/admin/categories")
    public List<AdministrationService.CategoryView> categories(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        return admin.categories(request);
    }

    @PostMapping(path = "/api/admin/categories", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Id createCategory(HttpServletRequest request, @RequestBody AdministrationService.CategoryInput input) throws SQLException {
        return new Id(admin.saveCategory(request, null, input).toString());
    }

    @PutMapping(path = "/api/admin/categories/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateCategory(HttpServletRequest request, @PathVariable("id") String id,
                              @RequestBody AdministrationService.CategoryInput input) throws SQLException {
        admin.saveCategory(request, ValidationUtil.parseId(id), input);
    }

    @DeleteMapping("/api/admin/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        admin.deleteCategory(request, ValidationUtil.parseId(id));
    }

    @GetMapping("/api/admin/accounts")
    public List<AdministrationService.AccountView> accounts(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        return admin.accounts(request);
    }

    @PostMapping(path = "/api/admin/accounts", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Id createAccount(HttpServletRequest request, @RequestBody AdministrationService.AccountInput input) throws SQLException {
        return new Id(admin.createAccount(request, input).toString());
    }

    @PutMapping(path = "/api/admin/accounts/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accountStatus(HttpServletRequest request, @PathVariable("id") String id,
                              @RequestBody StatusChange input) throws SQLException {
        admin.accountStatus(request, ValidationUtil.parseId(id), input.status());
    }

    @DeleteMapping("/api/admin/accounts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        admin.deleteAccount(request, ValidationUtil.parseId(id));
    }

    @GetMapping("/api/admin/listings")
    public List<AdministrationService.ListingView> listings(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        return admin.listings(request);
    }

    @PutMapping(path = "/api/admin/listings/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void listingStatus(HttpServletRequest request, @PathVariable("id") String id,
                              @RequestBody StatusChange input) throws SQLException {
        admin.moderateListing(request, ValidationUtil.parseId(id), input.status());
    }

    private static void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
    }
}
