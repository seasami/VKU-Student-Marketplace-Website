package com.studentmarketplace.controllers;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.repositories.FavoriteRepository;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.FavoriteService;
import com.studentmarketplace.services.MarketplaceService;
import com.studentmarketplace.services.SellerListingService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class StudentMarketplaceController {
    private final AuthService auth;
    private final MarketplaceService marketplace;
    private final SellerListingService seller;
    private final FavoriteService favorites;

    public StudentMarketplaceController(AuthService auth, MarketplaceService marketplace,
                                        SellerListingService seller, FavoriteService favorites) {
        this.auth = auth;
        this.marketplace = marketplace;
        this.seller = seller;
        this.favorites = favorites;
    }

    public record SellerPage(List<SellerListingService.Listing> listings, List<MarketplaceService.CategoryOption> categories) {}
    public record ListingCreated(String id) {}
    public record StatusChange(String status) {}
    public record SavedState(boolean saved) {}

    @GetMapping(path = "/marketplace/my-listings", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView myListingsPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return studentPage(request, response, "listings/manage");
    }

    @GetMapping(path = "/marketplace/favorites", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView favoritesPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return studentPage(request, response, "listings/favorites");
    }

    private ModelAndView studentPage(HttpServletRequest request, HttpServletResponse response, String template)
            throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return new ModelAndView(auth.isStudent(request) ? template : "redirect:/access-denied");
    }

    @GetMapping("/api/marketplace/my-listings")
    public SellerPage myListings(HttpServletRequest request) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        return new SellerPage(seller.findMine(student), marketplace.categoryOptions());
    }

    @PostMapping(path = "/api/marketplace/my-listings", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ListingCreated create(HttpServletRequest request, @RequestPart("listing") SellerListingService.Input input,
                                 @RequestParam(name = "images", required = false) List<MultipartFile> images)
            throws SQLException, IOException {
        Long student = auth.requireStudentProfile(request);
        return new ListingCreated(seller.create(student, input, images).toString());
    }

    @PutMapping(path = "/api/marketplace/my-listings/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(HttpServletRequest request, @PathVariable("id") String id,
                       @RequestBody SellerListingService.Input input) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        seller.update(student, ValidationUtil.parseId(id), input);
    }

    @PutMapping(path = "/api/marketplace/my-listings/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeStatus(HttpServletRequest request, @PathVariable("id") String id,
                             @RequestBody StatusChange change) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        seller.changeStatus(student, ValidationUtil.parseId(id), change.status());
    }

    @GetMapping("/api/marketplace/my-listings/{id}/images")
    public List<MarketplaceService.Image> images(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        return seller.images(student, ValidationUtil.parseId(id));
    }

    @PostMapping(path = "/api/marketplace/my-listings/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MarketplaceService.Image upload(HttpServletRequest request, @PathVariable("id") String id,
                                           @RequestParam("image") MultipartFile image) throws SQLException, IOException {
        Long student = auth.requireStudentProfile(request);
        return seller.upload(student, ValidationUtil.parseId(id), image);
    }

    @GetMapping("/listing-images/{filename}")
    public ResponseEntity<Resource> image(HttpServletRequest request, @PathVariable("filename") String filename) throws SQLException {
        var file = seller.findImage(auth.findCurrentUserId(request).orElse(null), filename);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
                .contentType(filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .body(new FileSystemResource(file));
    }

    @GetMapping("/api/marketplace/favorites")
    public List<FavoriteRepository.SavedListing> favorites(HttpServletRequest request) throws SQLException {
        return favorites.list(auth.requireStudentProfile(request));
    }

    @GetMapping("/api/marketplace/favorites/{id}")
    public SavedState saved(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        return new SavedState(favorites.contains(student, ValidationUtil.parseId(id)));
    }

    @PutMapping("/api/marketplace/favorites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addFavorite(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        favorites.add(student, ValidationUtil.parseId(id));
    }

    @DeleteMapping("/api/marketplace/favorites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFavorite(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long student = auth.requireStudentProfile(request);
        favorites.remove(student, ValidationUtil.parseId(id));
    }
}
