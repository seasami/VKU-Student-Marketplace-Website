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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.SimulatedPaymentService;
import com.studentmarketplace.services.WalletService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class WalletController {
    private final AuthService auth;
    private final WalletService wallet;
    private final SimulatedPaymentService payments;

    public WalletController(AuthService auth, WalletService wallet, SimulatedPaymentService payments) {
        this.auth = auth;
        this.wallet = wallet;
        this.payments = payments;
    }

    public record Created(String id) {}
    public record Decision(String action, String note) {}

    @GetMapping(path = "/marketplace/wallet", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView page(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        if (!auth.isLoggedIn(request)) return new ModelAndView("redirect:/login");
        if (auth.isModerator(request)) return new ModelAndView("redirect:/access-denied");
        return new ModelAndView("wallet/index").addObject("studentViewer", auth.isStudent(request));
    }

    @GetMapping("/api/marketplace/wallet")
    public WalletService.Summary summary(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        noStore(response);
        return wallet.summary(auth.requireStudentProfile(request));
    }

    @PostMapping(path = "/api/marketplace/wallet/withdrawals", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Created request(HttpServletRequest request, @RequestBody WalletService.Input input) throws SQLException {
        return new Created(wallet.requestWithdrawal(auth.requireStudentProfile(request), input).toString());
    }

    @DeleteMapping("/api/marketplace/wallet/withdrawals/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        wallet.cancel(auth.requireStudentProfile(request), ValidationUtil.parseId(id));
    }

    @GetMapping("/api/admin/withdrawals")
    public List<WalletService.Withdrawal> requests(HttpServletRequest request, HttpServletResponse response,
                                                   @RequestParam(name = "status", required = false) String status)
            throws SQLException {
        noStore(response);
        auth.requireAdmin(request, "xem yêu cầu rút tiền mô phỏng");
        return wallet.requests(status);
    }

    @PostMapping(path = "/api/admin/withdrawals/{id}/decision", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void process(HttpServletRequest request, @PathVariable("id") String id, @RequestBody Decision input)
            throws SQLException {
        Long admin = auth.requireAdmin(request, "xử lý yêu cầu rút tiền mô phỏng");
        wallet.process(admin, ValidationUtil.parseId(id), input.action(), input.note());
    }

    @GetMapping("/api/admin/fee-rules")
    public List<SimulatedPaymentService.FeeView> fees(HttpServletRequest request, HttpServletResponse response)
            throws SQLException {
        noStore(response);
        auth.requireAdmin(request, "xem quy tắc phí mô phỏng");
        return payments.fees();
    }

    @PostMapping(path = "/api/admin/fee-rules", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Created addFee(HttpServletRequest request, @RequestBody SimulatedPaymentService.FeeInput input) throws SQLException {
        Long actor = auth.requireAdmin(request, "tạo quy tắc phí mô phỏng");
        return new Created(payments.addFee(actor,input).toString());
    }

    @DeleteMapping("/api/admin/fee-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateFee(HttpServletRequest request, @PathVariable("id") String id) throws SQLException {
        Long actor = auth.requireAdmin(request, "ngừng áp dụng quy tắc phí mô phỏng");
        payments.deactivateFee(actor,ValidationUtil.parseId(id));
    }

    private static void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }
}
