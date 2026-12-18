package com.example.demo;

import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface RepositoryProduct extends JpaRepository<ProductEntity, UUID> {
    ProductEntity findById(UUID id);

    @Query("SELECT price FROM product where name = : name", true)
    long findPriceByName(String name)
}
