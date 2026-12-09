package poly.edu.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.service.AdminBookingService;
import poly.edu.service.AdminBookingService.BookingRow;
import poly.edu.service.AdminBookingService.StatusResult;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.BookingLookup;
import poly.edu.service.BookingService.LookupOutcome;
import poly.edu.service.ConsultationService;

@Controller
@RequestMapping("/admin/booking")
@RequiredArgsConstructor
public class AdminBookingController {

    private static final String REDIRECT_INDEX = "redirect:/admin/booking/index";

    private final AdminBookingService adminBookingService;
    private final BookingService bookingService;
    private final ConsultationService consultationService;

    @GetMapping({"/index", "/list"})
    public String index(@RequestParam(required = false) BookingStatus status,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                        @RequestParam(required = false) Integer consultantId,
                        @RequestParam(defaultValue = "1") int page,
                        Model model) {
        Page<BookingRow> result = adminBookingService.search(status, fromDate, toDate, consultantId, page);
        model.addAttribute("pageTitle", "admin.booking.title");
        model.addAttribute("bookings", result.getContent());
        model.addAttribute("currentPage", result.getNumber() + 1);
        model.addAttribute("totalPages", result.getTotalPages());
        model.addAttribute("totalElements", result.getTotalElements());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("selectedConsultant", consultantId);
        model.addAttribute("statuses", BookingStatus.values());
        model.addAttribute("consultants", consultationService.findConsultantNames());
        model.addAttribute("activeMenu", "adminBooking");
        return "admin/booking/index";
    }

    @GetMapping("/detail/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model,
                         RedirectAttributes redirectAttributes) {
        BookingLookup lookup = bookingService.findDetail(id, (CurrentAccount) session.getAttribute(CurrentAccount.SESSION_KEY));
        if (lookup.outcome() != LookupOutcome.FOUND) {
            redirectAttributes.addFlashAttribute("errorKey", "booking.detail.notFound");
            return REDIRECT_INDEX;
        }
        model.addAttribute("pageTitle", "booking.title.detail");
        model.addAttribute("booking", lookup.booking());
        model.addAttribute("nextStatuses", AdminBookingService.allowedTransitions(lookup.booking().status()));
        model.addAttribute("activeMenu", "adminBooking");
        return "admin/booking/detail";
    }

    @PostMapping("/status/{id}")
    public String updateStatus(@PathVariable Long id, @RequestParam BookingStatus status,
                               RedirectAttributes redirectAttributes) {
        StatusResult result = adminBookingService.updateStatus(id, status);
        switch (result) {
            case UPDATED -> redirectAttributes.addFlashAttribute("messageKey", "admin.booking.status.success");
            case INVALID_TRANSITION -> redirectAttributes.addFlashAttribute("errorKey", "admin.booking.status.invalid");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "booking.detail.notFound");
        }
        return result == StatusResult.NOT_FOUND ? REDIRECT_INDEX : "redirect:/admin/booking/detail/" + id;
    }
}
