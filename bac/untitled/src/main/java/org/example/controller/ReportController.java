package org.example.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/reports")
public class ReportController {

    private final Repo

    @GetMapping
    public String reports(Model model) {

        model.addAttribute("reports", List.of());

        model.addAttribute("statistics", Map.of(
                "totalPoints", 0L,
                "bothHit", 0L,
                "bothMiss", 0L,
                "becameHit", 0L,
                "becameMiss", 0L
        ));

        model.addAttribute("lastClearedAtText", null);

        return "lab4/reports";
    }
}