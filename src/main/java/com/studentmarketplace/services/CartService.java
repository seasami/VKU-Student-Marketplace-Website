package com.studentmarketplace.services;

import java.sql.SQLException;
import java.util.List;

import org.springframework.stereotype.Service;

import com.studentmarketplace.repositories.CartRepository;
import com.studentmarketplace.repositories.ProductRepository;

@Service
public class CartService {
    private final CartRepository cart = new CartRepository();
    private final ProductRepository products = new ProductRepository();

    public List<CartRepository.Item> list(Long buyer) throws SQLException {
        return cart.list(buyer);
    }

    public void save(Long buyer, Long productId, Integer quantity) throws SQLException {
        if (quantity == null || quantity < 1) throw new IllegalArgumentException("Số lượng phải ít nhất là 1.");
        var product = products.findAvailableListing(productId)
                .orElseThrow(SellerListingService.ListingNotFoundException::new).product();
        if (buyer.equals(product.getSellerId())) throw new IllegalArgumentException("Bạn không thể thêm tin của mình vào giỏ.");
        if (quantity > product.getStockQuantity()) {
            throw new IllegalArgumentException("Số lượng vượt quá số hàng còn lại.");
        }
        cart.save(buyer, productId, quantity);
    }

    public void remove(Long buyer, Long product) throws SQLException {
        cart.delete(buyer, product);
    }
}
