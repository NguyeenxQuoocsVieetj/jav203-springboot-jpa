package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.entity.Enum.BookingStatus;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.Schedule;
import poly.edu.service.BookingService.ScheduleRow;
import poly.edu.service.ConsultationService;

@WebMvcTest(ConsultantScheduleController.class)
class ConsultantScheduleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private ConsultationService consultationService;

    private static MockHttpSession session(AccountRole role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY, new CurrentAccount("u", "Người dùng", role));
        return session;
    }

    @Test
    void consultantSeesAssignedSchedule() throws Exception {
        when(bookingService.findSchedule(any(CurrentAccount.class))).thenReturn(new Schedule(List.of(
                new ScheduleRow(7L, "Nguyễn Văn An", "Định hướng nghề IT", "Chuyên viên A",
                        LocalDate.of(2026, 12, 20), "08:00 - 10:00", BookingStatus.NEW)), false));

        mockMvc.perform(get("/consultant/schedule/index").session(session(AccountRole.CONSULTANT)))
                .andExpect(status().isOk())
                .andExpect(view().name("consultant/schedule/index"))
                .andExpect(content().string(containsString("Nguyễn Văn An")))
                .andExpect(content().string(containsString("/booking/detail/7")));
    }

    @Test
    void adminCanOpenSchedule() throws Exception {
        when(bookingService.findSchedule(any(CurrentAccount.class))).thenReturn(new Schedule(List.of(), false));

        mockMvc.perform(get("/consultant/schedule/index").session(session(AccountRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chưa có lịch nào được phân công.")));
    }

    @Test
    void unlinkedConsultantSeesNoticeInsteadOfError() throws Exception {
        when(bookingService.findSchedule(any(CurrentAccount.class))).thenReturn(new Schedule(List.of(), true));

        mockMvc.perform(get("/consultant/schedule/index").session(session(AccountRole.CONSULTANT)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("chưa liên kết với chuyên viên nào")));
    }

    @Test
    void studentAndGuestAreBlocked() throws Exception {
        mockMvc.perform(get("/consultant/schedule/index").session(session(AccountRole.STUDENT)))
                .andExpect(redirectedUrl("/auth/access-denied"));
        mockMvc.perform(get("/consultant/schedule/index")).andExpect(redirectedUrl("/auth/login"));
    }
}
