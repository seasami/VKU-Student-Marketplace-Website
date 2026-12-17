package com.studentmarketplace.services;

import java.sql.SQLException;
import java.util.List;

import org.springframework.stereotype.Service;

import com.studentmarketplace.repositories.FavoriteRepository;

@Service
public class FavoriteService {
    private final FavoriteRepository favorites = new FavoriteRepository();

    public List<FavoriteRepository.SavedListing> list(Long student) throws SQLException {
        return favorites.listSaved(student);
    }

    public boolean contains(Long student, Long listing) throws SQLException {
        return favorites.contains(student, listing);
    }

    public void add(Long student, Long listing) throws SQLException {
        favorites.saveAvailable(student, listing);
        if (!favorites.contains(student, listing)) {
            throw new SellerListingService.ListingNotFoundException();
        }
    }

    public void remove(Long student, Long listing) throws SQLException {
        favorites.delete(student, listing);
    }
}
