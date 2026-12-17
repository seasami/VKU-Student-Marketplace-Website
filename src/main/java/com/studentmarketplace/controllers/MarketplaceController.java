package com.studentmarketplace.controllers;

import java.net.URI;
import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.MarketplaceService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class MarketplaceController {
    private final MarketplaceService marketplace;
    private final AuthService auth;

    public MarketplaceController(MarketplaceService marketplace, AuthService auth) {
        this.marketplace = marketplace;
        this.auth = auth;
    }

    @GetMapping(path = "/marketplace", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView listingPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "listings/index");
    }

    @GetMapping(path = "/marketplace/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView detailPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "listings/detail");
    }

    @GetMapping("/marketplace/profile")
    public ResponseEntity<Void> profilePage(HttpServletRequest request) throws SQLException {
        if (!auth.isLoggedIn(request)) {
            return redirect(request, "/access-denied");
        }
        return redirect(request, auth.isAdmin(request) ? "/admin-profile" : "/student-profile");
    }

    @GetMapping(path = "/api/marketplace/listings", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MarketplaceService.ListingPage> listings(HttpServletRequest request,
            @RequestParam(name = "q", required = false) String keyword,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "minPrice", required = false) String minPrice,
            @RequestParam(name = "maxPrice", required = false) String maxPrice,
            @RequestParam(name = "condition", required = false) String condition,
            @RequestParam(name = "page", required = false) String page) throws SQLException {
        auth.requireProfileCompleted(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(marketplace.browse(keyword, category, minPrice, maxPrice, condition, page));
    }

    @GetMapping(path = "/api/marketplace/listings/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> listing(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long viewer = auth.requireProfileCompleted(request);
        var listing = marketplace.findListing(ValidationUtil.parseId(id), viewer);
        if (listing.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore())
                    .body(new ApiExceptionHandler.ApiError("Tin đăng không tồn tại hoặc hiện không còn khả dụng."));
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(listing.get());
    }

    private ModelAndView page(HttpServletRequest request, HttpServletResponse response, String viewName)
            throws SQLException {
        boolean allowed = auth.isLoggedIn(request);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return new ModelAndView(allowed ? viewName : "redirect:/access-denied")
                .addObject("studentViewer", allowed && auth.isStudent(request));
    }

    private static ResponseEntity<Void> redirect(HttpServletRequest request, String path) {
        return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noStore())
                .location(URI.create(request.getContextPath() + path)).build();
    }
}
