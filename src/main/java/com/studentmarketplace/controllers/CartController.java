package com.studentmarketplace.controllers;

import java.sql.SQLException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.repositories.CartRepository;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.CartService;
import com.studentmarketplace.services.TradeService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class CartController {
    private final AuthService auth;
    private final CartService cart;
    private final TradeService trades;

    public CartController(AuthService auth, CartService cart, TradeService trades) {
        this.auth = auth;
        this.cart = cart;
        this.trades = trades;
    }

    public record Quantity(Integer quantity) {}
    public record Checkout(String paymentMethod) {}
    public record CreatedOrder(String id) {}

    @GetMapping(path = "/marketplace/cart", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView page(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        if (!auth.isLoggedIn(request)) return new ModelAndView("redirect:/login");
        return new ModelAndView(auth.isStudent(request) ? "cart/index" : "redirect:/access-denied");
    }

    @GetMapping("/api/marketplace/cart")
    public List<CartRepository.Item> list(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        return cart.list(auth.requireStudentProfile(request));
    }

    @PutMapping(path = "/api/marketplace/cart/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Quantity input)
            throws SQLException {
        cart.save(auth.requireStudentProfile(request), ValidationUtil.parseId(id), input.quantity());
    }

    @DeleteMapping("/api/marketplace/cart/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        cart.remove(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @PostMapping(path = "/api/marketplace/cart/{id}/checkout", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedOrder checkout(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Checkout input)
            throws SQLException {
        Long order = trades.createFromCart(auth.requireStudentProfile(request), ValidationUtil.parseId(id), input.paymentMethod());
        return new CreatedOrder(order.toString());
    }

    private static void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }
}
