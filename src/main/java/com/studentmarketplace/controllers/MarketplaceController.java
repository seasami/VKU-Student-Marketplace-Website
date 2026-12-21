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

    @GetMapping(path = "/", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Void> root(HttpServletRequest request) {
        return redirect(request, "/index");
    }

    @GetMapping(path = "/index", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView home(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "listings/index").addObject("storeHome", true);
    }

    @GetMapping(path = "/marketplace", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView listingPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "listings/index");
    }

    @GetMapping(path = "/marketplace/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView detailPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "listings/detail");
    }

    @GetMapping("/marketplace/sellers/{id}")
    public ModelAndView sellerPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "listings/seller");
    }

    @GetMapping("/api/marketplace/sellers/{id}")
    public ResponseEntity<?> seller(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long sellerId = ValidationUtil.parseId(id);
        var seller = marketplace.sellerPage(sellerId);
        if (seller.isEmpty()) {
            var owner = auth.getHeaderAccount(request)
                    .filter(account -> account.student() && sellerId.equals(account.userId()));
            if (owner.isPresent()) {
                return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                        new MarketplaceService.SellerPage(owner.get().username(), java.util.List.of(),
                                marketplace.allSellerReviews(sellerId)));
            }
        }
        if (seller.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ApiExceptionHandler.ApiError("Người bán hiện không có tin đăng công khai."));
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(seller.get());
    }

    @GetMapping("/api/marketplace/sellers/{id}/reviews")
    public ResponseEntity<?> sellerReviews(@PathVariable("id") String id) throws SQLException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(marketplace.allSellerReviews(ValidationUtil.parseId(id)));
    }

    @GetMapping("/marketplace/profile")
    public ResponseEntity<Void> profilePage(HttpServletRequest request) throws SQLException {
        if (!auth.isLoggedIn(request)) {
            return redirect(request, "/access-denied");
        }
        if (auth.isModerator(request)) return redirect(request, "/moderator/profile");
        return redirect(request, auth.isAdmin(request) ? "/admin-profile" : "/student-profile");
    }

    @GetMapping(path = "/api/marketplace/listings", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MarketplaceService.ListingPage> listings(
            @RequestParam(name = "q", required = false) String keyword,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "minPrice", required = false) String minPrice,
            @RequestParam(name = "maxPrice", required = false) String maxPrice,
            @RequestParam(name = "condition", required = false) String condition,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "sort", defaultValue = "newest") String sort) throws SQLException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(marketplace.browse(keyword, category, minPrice, maxPrice, condition, page, sort));
    }

    @GetMapping(path = "/api/marketplace/listings/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> listing(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long viewer = auth.findCurrentUserId(request).orElse(null);
        var listing = marketplace.findListing(ValidationUtil.parseId(id), viewer);
        if (listing.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore())
                    .body(new ApiExceptionHandler.ApiError("Tin đăng không tồn tại hoặc hiện không còn khả dụng."));
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(listing.get());
    }

    private ModelAndView page(HttpServletRequest request, HttpServletResponse response, String viewName)
            throws SQLException {
        var profile = auth.getSessionProfile(request);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        boolean student = profile.filter(viewer -> "STUDENT".equals(viewer.role())).isPresent();
        return new ModelAndView(viewName)
                .addObject("guestViewer", profile.isEmpty())
                .addObject("studentViewer", student)
                .addObject("studentReady", student && profile.get().completed());
    }

    private static ResponseEntity<Void> redirect(HttpServletRequest request, String path) {
        return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noStore())
                .location(URI.create(request.getContextPath() + path)).build();
    }
}
