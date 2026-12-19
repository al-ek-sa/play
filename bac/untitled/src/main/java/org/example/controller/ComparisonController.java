package org.example.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import lombok.RequiredArgsConstructor;

import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.dto.newDTO.ComparisonPointRequestDTO;
import org.example.dto.newDTO.ReportsStatisticsDTO;

import org.example.entity.AreaVersionEntity;
import org.example.entity.ComparisonReportsEntity;
import org.example.entity.UserEntity;

import org.example.repository.newRepository.AreaVersionRepository;
import org.example.repository.newRepository.ComparisonReportsRepository;
import org.example.repository.newRepository.UserRepository;

import org.example.service.newService.ComparisonPointService;
import org.example.service.newService.ComparisonReportsService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/comparison")
@RequiredArgsConstructor
public class ComparisonController {

    private final AreaVersionRepository areaVersionRepository;
    private final ComparisonReportsRepository comparisonReportsRepository;
    private final UserRepository userRepository;

    private final ComparisonReportsService comparisonReportsService;
    private final ComparisonPointService comparisonPointService;

    @GetMapping
    public String comparison(
            HttpServletRequest request,
            Model model
    ) {
        UserEntity user = getCurrentUser(request);

        if (user == null) {
            return "redirect:/login.xhtml";
        }

        Object savedForm = model.asMap().get("comparisonRequest");

        ComparisonPointRequestDTO form;

        if (savedForm instanceof ComparisonPointRequestDTO dto) {
            form = dto;
        } else {
            form = new ComparisonPointRequestDTO(0, 0, null);
        }

        addBaseAttributes(model, form, request);

        return "lab4/comparison";
    }

    @PostMapping
    public String compare(
            @ModelAttribute("comparisonPointRequestDTO")
            ComparisonPointRequestDTO form,

            HttpServletRequest request,
            RedirectAttributes redirectAttributes
    ) {
        UserEntity user = getCurrentUser(request);

        if (user == null) {
            return "redirect:/login.xhtml";
        }

        try {
            UUID reportId = comparisonReportsService.compare(form, user);
            return "redirect:/lab4/comparison/" + reportId;

        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute(
                    "comparisonRequest",
                    form
            );

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );

            return "redirect:/lab4/comparison";
        }
    }

    @GetMapping("/{reportId}")
    public String showReport(
            @PathVariable("reportId") UUID reportId,
            HttpServletRequest request,
            Model model
    ) {
        UserEntity user = getCurrentUser(request);

        if (user == null) {
            return "redirect:/login.xhtml";
        }

        ComparisonReportsEntity report = comparisonReportsRepository
                .findByIdAndUser_Id(reportId, user.getId())
                .orElse(null);

        if (report == null) {
            return "redirect:/lab4/reports";
        }

        List<ComparisonPointDTO> points = comparisonPointService.comparisonPoint(reportId);

        ReportsStatisticsDTO statistics = new ReportsStatisticsDTO(
                points.size(),
                report.getBothHitCount(),
                report.getBothMissCount(),
                report.getBecameHitCount(),
                report.getBecameMissCount()
        );

        ComparisonPointRequestDTO form = new ComparisonPointRequestDTO(
                report.getAreaVersionOne().getVersion(),
                report.getAreaVersionTwo().getVersion(),
                report.getR()
        );

        addBaseAttributes(model, form, request);

        model.addAttribute("comparisonPoints", points);
        model.addAttribute("comparisonStats", statistics);
        model.addAttribute("reportId", report.getId());

        return "lab4/comparison";
    }

    private void addBaseAttributes(
            Model model,
            ComparisonPointRequestDTO form,
            HttpServletRequest request
    ) {
        List<AreaVersionEntity> versions = areaVersionRepository.findAllByOrderByVersionAsc();

        model.addAttribute("comparisonPointRequestDTO", form);
        model.addAttribute("publishedVersions", versions);
        model.addAttribute("versionsCount", versions.size());
        model.addAttribute("studentName", "Лишик Александра Юрьевна");
        model.addAttribute("groupNumber", "P3206");
        model.addAttribute("variantNumber", "5");

        model.addAttribute(
                "csrfToken",
                request.getAttribute("csrfToken")
        );
    }

    private UserEntity getCurrentUser(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object value = session.getAttribute("userId");

        if (value == null) {
            return null;
        }

        UUID userId;

        try {
            if (value instanceof UUID uuid) {
                userId = uuid;
            } else {
                userId = UUID.fromString(value.toString());
            }

        } catch (IllegalArgumentException exception) {
            return null;
        }

        return userRepository.findByIdAndEnabledTrue(userId)
                .orElse(null);
    }
}