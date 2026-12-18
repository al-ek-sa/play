package com.example.demo;

import org.springframework.stereotype.Service;

@Service
public class ServiceProduct {

    private RepositoryProduct repositoryProduct;

    public long getPrice(String name) {
        return repositoryProduct.findPriceByName(name);
    }
}
