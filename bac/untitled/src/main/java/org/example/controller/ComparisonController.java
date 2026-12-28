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
import org.example.service.newService.ComparisonSvgService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final ComparisonSvgService comparisonSvgService;

    @GetMapping
    public String comparison(
            HttpServletRequest request,
            Model model
    ) {
        UserEntity user = getEnabledUser(request);

        if (user == null) {
            return "redirect:/login.xhtml";
        }

        ComparisonPointRequestDTO form =
                new ComparisonPointRequestDTO(0, 0, null);

        addCommonAttributes(model, request, form);

        return "lab4/comparison";
    }

    @PostMapping
    public String compare(
            @ModelAttribute("comparisonPointRequestDTO")
            ComparisonPointRequestDTO form,
            HttpServletRequest request,
            Model model
    ) {
        UserEntity user = getEnabledUser(request);

        if (user == null) {
            return "redirect:/login.xhtml";
        }

        try {
            UUID reportId = comparisonReportsService.compare(form, user);

            return "redirect:/lab4/comparison/" + reportId;

        } catch (IllegalArgumentException | IllegalStateException exception) {
            addCommonAttributes(model, request, form);
            model.addAttribute("errorMessage", exception.getMessage());

            return "lab4/comparison";
        }
    }

    @PostMapping(
            value = "/ajax",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseBody
    public ResponseEntity<Map<String, String>> compareAjax(
            @ModelAttribute("comparisonPointRequestDTO")
            ComparisonPointRequestDTO form,
            HttpServletRequest request
    ) {
        UserEntity user = getEnabledUser(request);

        if (user == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Сессия завершена. Войдите в систему заново."
                    ));
        }

        try {
            UUID reportId = comparisonReportsService.compare(form, user);

            return ResponseEntity.ok(
                    Map.of("reportId", reportId.toString())
            );

        } catch (IllegalArgumentException | IllegalStateException exception) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "message",
                            exception.getMessage() != null
                                    ? exception.getMessage()
                                    : "Не удалось выполнить сравнение."
                    ));
        }
    }

    @GetMapping("/{reportId}")
    public String showReport(
            @PathVariable("reportId") UUID reportId,
            HttpServletRequest request,
            Model model
    ) {
        UserEntity user = getEnabledUser(request);

        if (user == null) {
            return "redirect:/login.xhtml";
        }

        Optional<ComparisonReportsEntity> optionalReport =
                comparisonReportsRepository.findByIdAndUser_Id(
                        reportId,
                        user.getId()
                );

        if (optionalReport.isEmpty()) {
            return "redirect:/lab4/comparison";
        }

        ComparisonReportsEntity report = optionalReport.get();

        List<ComparisonPointDTO> points =
                comparisonPointService.comparisonPoint(reportId);

        List<ComparisonPointDTO> changedPoints = points.stream()
                .filter(point -> point.resultOne() != point.resultTwo())
                .toList();

        ComparisonPointRequestDTO form =
                new ComparisonPointRequestDTO(
                        report.getAreaVersionOne().getVersion(),
                        report.getAreaVersionTwo().getVersion(),
                        report.getR()
                );

        addCommonAttributes(model, request, form);

        ReportsStatisticsDTO statistics = new ReportsStatisticsDTO(
                points.size(),
                report.getBothHitCount(),
                report.getBothMissCount(),
                report.getBecameHitCount(),
                report.getBecameMissCount()
        );

        model.addAttribute("comparisonPoints", points);
        model.addAttribute("changedPoints", changedPoints);
        model.addAttribute("comparisonStats", statistics);
        model.addAttribute("reportId", reportId);

        model.addAttribute(
                "comparisonSvg",
                comparisonSvgService.createComparisonSvg(
                        points,
                        report.getAreaVersionOne(),
                        report.getAreaVersionTwo(),
                        report.getR()
                )
        );

        model.addAttribute(
                "areaOneSvg",
                comparisonSvgService.createAreaOneSvg(
                        points,
                        report.getAreaVersionOne(),
                        report.getAreaVersionTwo(),
                        report.getR()
                )
        );

        model.addAttribute(
                "areaTwoSvg",
                comparisonSvgService.createAreaTwoSvg(
                        points,
                        report.getAreaVersionOne(),
                        report.getAreaVersionTwo(),
                        report.getR()
                )
        );

        return "lab4/comparison";
    }

    private void addCommonAttributes(
            Model model,
            HttpServletRequest request,
            ComparisonPointRequestDTO form
    ) {
        List<AreaVersionEntity> versions =
                areaVersionRepository.findAllByOrderByVersionAsc();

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

        model.addAttribute("comparisonPoints", List.of());
        model.addAttribute("changedPoints", List.of());
    }

    private UserEntity getEnabledUser(HttpServletRequest request) {
        UUID userId = getSessionUserId(request);

        if (userId == null) {
            return null;
        }

        return userRepository.findByIdAndEnabledTrue(userId)
                .orElse(null);
    }

    private UUID getSessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object value = session.getAttribute("userId");

        if (value instanceof UUID uuid) {
            return uuid;
        }

        if (value instanceof String stringValue) {
            try {
                return UUID.fromString(stringValue);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }

        return null;
    }
}