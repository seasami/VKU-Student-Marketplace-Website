package com.studentmarketplace.services;

import java.sql.SQLException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.studentmarketplace.repositories.MarketOrderRepository;

@Component
public record OrderExpiryJob(TradeService trades) {
    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void run() throws SQLException {
        SQLException failure = null;
        for (Long id : new MarketOrderRepository().overdue()) {
            try {
                trades.expire(id);
            } catch (SQLException e) {
                if (failure == null) failure = e;
                else failure.addSuppressed(e);
            }
        }
        if (failure != null) throw failure;
    }
}
