package com.studentmarketplace.controllers;

import java.sql.SQLException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.SimulatedPaymentService;
import com.studentmarketplace.services.TradeService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class TradeController {
    private final AuthService auth;
    private final TradeService trades;

    public TradeController(AuthService auth, TradeService trades) {
        this.auth = auth;
        this.trades = trades;
    }

    public record Claim(String reason, String evidence) {}

    @PostMapping("/api/marketplace/orders/{id}/disputes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dispute(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Claim claim) throws SQLException {
        trades.dispute(auth.requireStudentProfile(request), ValidationUtil.parseId(id), claim.reason(), claim.evidence());
    }

    public record Purchase(String productId, Integer quantity, String paymentMethod) {}
    public record CreatedOrder(String id) {}
    public record Action(String action, String reason, String paymentCode) {}
    public record MessageInput(String body) {}
    public record ReviewInput(Integer rating, String comment) {}

    @GetMapping(path = "/marketplace/orders", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView orders(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "orders/index");
    }

    @GetMapping(path = "/marketplace/orders/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView order(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        return page(request, response, "orders/detail");
    }

    private ModelAndView page(HttpServletRequest request, HttpServletResponse response, String template) throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return new ModelAndView(auth.isStudent(request) ? template : "redirect:/access-denied");
    }

    @GetMapping("/api/marketplace/orders")
    public List<TradeService.OrderView> myOrders(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return trades.list(auth.requireStudentProfile(request));
    }

    @PostMapping(path = "/api/marketplace/orders", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedOrder create(HttpServletRequest request, @RequestBody Purchase purchase) throws SQLException {
        Long buyer = auth.requireStudentProfile(request);
        return new CreatedOrder(trades.create(buyer, ValidationUtil.parseId(purchase.productId()),
                purchase.quantity(), purchase.paymentMethod()).toString());
    }

    @GetMapping("/api/marketplace/orders/{id}")
    public TradeService.Detail detail(HttpServletRequest request, HttpServletResponse response, @PathVariable("id") String id)
            throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return trades.detail(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @PostMapping(path = "/api/marketplace/orders/{id}/actions", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void act(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Action input) throws SQLException {
        trades.act(auth.requireStudentProfile(request), ValidationUtil.parseId(id),
                input.action(), input.reason(), input.paymentCode());
    }

    @PostMapping("/api/marketplace/orders/{id}/payment-code")
    public SimulatedPaymentService.IssuedCode paymentCode(HttpServletRequest request, HttpServletResponse response,
                                                        @PathVariable("id") String id) throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return trades.issuePaymentCode(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @PostMapping(path = "/api/marketplace/orders/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void message(HttpServletRequest request, @PathVariable("id") String id, @RequestBody MessageInput input)
            throws SQLException {
        trades.sendMessage(auth.requireStudentProfile(request), ValidationUtil.parseId(id), input.body());
    }

    @PostMapping(path = "/api/marketplace/orders/{id}/review", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(HttpServletRequest request, @PathVariable("id") String id, @RequestBody ReviewInput input)
            throws SQLException {
        trades.review(auth.requireStudentProfile(request), ValidationUtil.parseId(id), input.rating(), input.comment());
    }
}
