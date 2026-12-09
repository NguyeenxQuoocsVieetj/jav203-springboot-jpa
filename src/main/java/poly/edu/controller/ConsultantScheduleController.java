package poly.edu.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.CurrentAccount;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.Schedule;

@Controller
@RequestMapping("/consultant/schedule")
@RequiredArgsConstructor
public class ConsultantScheduleController {

    private final BookingService bookingService;

    @GetMapping("/index")
    public String index(HttpSession session, Model model) {
        CurrentAccount account = (CurrentAccount) session.getAttribute(CurrentAccount.SESSION_KEY);
        Schedule schedule = bookingService.findSchedule(account);
        model.addAttribute("pageTitle", "schedule.title");
        model.addAttribute("rows", schedule.rows());
        model.addAttribute("consultantUnlinked", schedule.consultantUnlinked());
        model.addAttribute("activeMenu", "schedule");
        return "consultant/schedule/index";
    }
}
