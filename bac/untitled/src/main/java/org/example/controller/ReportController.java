package org.example.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

import org.example.dto.newDTO.ReportsPageDTO;
import org.example.service.newService.ReportsService;
import org.example.service.oldService.SessionService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportsService reportsService;

    @GetMapping
    public String showReports(
            HttpServletRequest request,
            Model model
    ) {
        UUID userId = getSessionUserId(request);

        if (!reportsService.isEnabledUser(userId)) {
            return "redirect:/login.xhtml";
        }

        ReportsPageDTO page = reportsService.getReportsPage(userId);

        model.addAttribute("reports", page.pageReports());
        model.addAttribute("statistics", page.statistic());
        model.addAttribute("lastClearedAtText", page.lastClearedAtText());

        model.addAttribute(
                "csrfToken",
                request.getAttribute("csrfToken")
        );

        return "lab4/reports";
    }

    @PostMapping("/clear")
    public String clearReports(
            HttpServletRequest request,
            RedirectAttributes redirectAttributes
    ) {
        UUID userId = getSessionUserId(request);

        if (!reportsService.isEnabledUser(userId)) {
            return "redirect:/login.xhtml";
        }

        reportsService.clearReports(userId);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Все ваши сравнения успешно удалены."
        );

        return "redirect:/lab4/reports";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return "redirect:/login.xhtml";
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