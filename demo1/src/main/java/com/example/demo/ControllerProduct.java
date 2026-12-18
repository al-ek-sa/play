package com.example.demo;


import org.springframework.stereotype.Controller;

@Controller
public class ControllerProduct {

    private ServiceProduct serviceProduct;

    @PostMapping("/api/price")
    public long getPrice(@RequestBody String name) {
        return serviceProduct.getPrice(name);
    }
}
