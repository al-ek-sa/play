package org.example.controller;

import org.example.dto.newDTO.ComparisonPointRequestDTO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/comparison")
public class ComparisonController {

    @GetMapping
    public String comparison(Model model) {
        model.addAttribute(
                "comparisonPointRequestDTO",
                new ComparisonPointRequestDTO(0, 0, null)
        );

        model.addAttribute("publishedVersions", List.of());
        model.addAttribute("versionsCount", 0);
        model.addAttribute("studentName", "Александра Лишик");
        model.addAttribute("groupNumber", "P3206");
        model.addAttribute("variantNumber", "5");

        return "lab4/comparison";
    }
}