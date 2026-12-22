package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.AdministrationService;
import com.studentmarketplace.services.PasswordResetMailer;
import com.studentmarketplace.services.MessagingService;
import com.studentmarketplace.services.PasswordResetVerification;
import com.studentmarketplace.services.SellerListingService;
import com.studentmarketplace.services.TradeService;

@RestControllerAdvice(basePackageClasses = LoginController.class)
public class ApiExceptionHandler {
    public record ApiError(String message) {}

    @ExceptionHandler(MessagingService.ConversationNotFoundException.class)
    public ResponseEntity<ApiError> conversationNotFound(MessagingService.ConversationNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(AdministrationService.ItemNotFoundException.class)
    public ResponseEntity<ApiError> itemNotFound(AdministrationService.ItemNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(TradeService.OrderNotFoundException.class)
    public ResponseEntity<ApiError> orderNotFound(TradeService.OrderNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(SellerListingService.ListingNotFoundException.class)
    public ResponseEntity<ApiError> listingNotFound(SellerListingService.ListingNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> uploadTooLarge() {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(new ApiError("Ảnh không được vượt quá 5 MB."));
    }

    @ExceptionHandler(AuthService.LoginRequiredException.class)
    public ResponseEntity<ApiError> loginRequired(AuthService.LoginRequiredException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(PasswordResetMailer.DeliveryException.class)
    public ResponseEntity<ApiError> deliveryUnavailable(PasswordResetMailer.DeliveryException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(PasswordResetVerification.SendLimitException.class)
    public ResponseEntity<ApiError> sendLimited(PasswordResetVerification.SendLimitException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> badInput(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> invalidJson() {
        return ResponseEntity.badRequest().body(new ApiError("Nội dung yêu cầu phải là JSON hợp lệ."));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ApiError> accessDenied(SecurityException exception, HttpServletRequest request) {
        HttpStatus status = request.getSession(false) == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN;
        return ResponseEntity.status(status).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> conflict(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(SQLException.class)
    public ResponseEntity<ApiError> databaseError(SQLException exception) {
        System.getLogger(ApiExceptionHandler.class.getName()).log(System.Logger.Level.ERROR,
                "Lỗi truy cập dữ liệu khi xử lý API.", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("Chưa thể xử lý yêu cầu do lỗi cơ sở dữ liệu. Vui lòng thử lại."));
    }
}
