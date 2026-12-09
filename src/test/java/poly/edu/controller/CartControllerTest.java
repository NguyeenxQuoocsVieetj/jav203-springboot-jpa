package poly.edu.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import poly.edu.dto.CurrentAccount;
import poly.edu.entity.ConsultationPackage;
import poly.edu.entity.Enum.AccountRole;
import poly.edu.repository.AccountRepository;
import poly.edu.repository.BookingRepository;
import poly.edu.repository.ConsultantRepository;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.CartService;
import poly.edu.service.ConsultationService;
import poly.edu.support.TestCatalog;

@WebMvcTest(CartController.class)
@Import(CartService.class)
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultationPackageRepository packageRepository;

    @MockitoBean
    private ConsultationService consultationService;

    @MockitoBean
    private AccountRepository accountRepository;

    @MockitoBean
    private BookingRepository bookingRepository;

    @MockitoBean
    private ConsultantRepository consultantRepository;

    private MockHttpSession session;
    private final List<ConsultationPackage> packages = TestCatalog.packages();

    @BeforeEach
    void setUp() {
        session = new MockHttpSession();
        session.setAttribute(CurrentAccount.SESSION_KEY,
                new CurrentAccount("sv01", "Nguyễn Văn An", AccountRole.STUDENT));
        when(packageRepository.findById(anyInt())).thenAnswer(inv -> packages.stream()
                .filter(p -> p.getId().equals(inv.getArgument(0))).findFirst());
        when(packageRepository.findAllById(anyIterable())).thenAnswer(inv -> {
            Iterable<Integer> ids = inv.getArgument(0);
            List<Integer> list = new ArrayList<>();
            ids.forEach(list::add);
            return packages.stream().filter(p -> list.contains(p.getId())).toList();
        });
        when(consultationService.isActiveConsultant(anyInt())).thenAnswer(inv -> (Integer) inv.getArgument(0) != 5);
        when(consultationService.findTimeSlots())
                .thenReturn(List.of("08:00 - 10:00", "10:00 - 12:00", "13:30 - 15:30", "15:30 - 17:30"));
        when(consultationService.findConsultantNames())
                .thenReturn(Map.of(1, "Nguyễn Minh Anh", 2, "Trần Quốc Huy", 3, "Lê Thu Hà", 4, "Phạm Đức Long"));
        when(consultationService.findActiveConsultants()).thenReturn(TestCatalog.consultants().stream()
                .filter(c -> c.getActive()).toList());
    }

    private String future() {
        return LocalDate.now().plusDays(3).toString();
    }

    @Test
    void emptyCartShowsMessage() throws Exception {
        mockMvc.perform(get("/cart/index").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("cart/index"))
                .andExpect(content().string(containsString("Giỏ đặt lịch đang trống")))
                .andExpect(content().string(containsString("Giỏ đặt lịch (0)")));
    }

    @Test
    void addRedirectsAndShowsItemWithSubtotal() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("messageKey", "cart.add.success"));
        mockMvc.perform(post("/cart/add/3").session(session));

        mockMvc.perform(get("/cart/index").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Định hướng nghề IT")))
                .andExpect(content().string(containsString("Chuẩn bị CV và phỏng vấn")))
                .andExpect(content().string(containsString("Trần Quốc Huy")))
                .andExpect(content().string(containsString("900.000")))
                .andExpect(content().string(containsString("Giỏ đặt lịch (2)")));
    }

    @Test
    void addDuplicateAndUnavailableShowMessages() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));
        mockMvc.perform(post("/cart/add/2").session(session))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("messageKey", "cart.add.duplicate"));
        mockMvc.perform(post("/cart/add/7").session(session))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("errorKey", "cart.add.unavailable"));
    }

    @Test
    void changingCartWithGetIsNotAllowed() throws Exception {
        mockMvc.perform(get("/cart/add/2").session(session)).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/cart/clear").session(session)).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void editShowsBoundUpdateForm() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));

        mockMvc.perform(get("/cart/index").param("edit", "2").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cập nhật lịch mong muốn")))
                .andExpect(content().string(containsString("name=\"packageId\"")));
    }

    @Test
    void updateSuccessRedirects() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));

        mockMvc.perform(post("/cart/update").session(session)
                        .param("packageId", "2")
                        .param("consultantId", "3")
                        .param("preferredDate", future())
                        .param("preferredTime", "10:00 - 12:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("messageKey", "cart.update.success"));

        mockMvc.perform(get("/cart/index").session(session))
                .andExpect(content().string(containsString("Lê Thu Hà")))
                .andExpect(content().string(containsString("10:00 - 12:00")));
    }

    @Test
    void updateShowsValidationErrors() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));

        mockMvc.perform(post("/cart/update").session(session)
                        .param("packageId", "2")
                        .param("consultantId", "")
                        .param("preferredDate", LocalDate.now().minusDays(1).toString())
                        .param("preferredTime", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("cart/index"))
                .andExpect(content().string(containsString("Vui lòng chọn chuyên viên")))
                .andExpect(content().string(containsString("Ngày mong muốn không được là ngày quá khứ")))
                .andExpect(content().string(containsString("Vui lòng chọn khung giờ")));
    }

    @Test
    void updateRejectsInactiveConsultantAndUnknownTime() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));

        mockMvc.perform(post("/cart/update").session(session)
                        .param("packageId", "2")
                        .param("consultantId", "5")
                        .param("preferredDate", future())
                        .param("preferredTime", "23:00 - 24:00"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chuyên viên không khả dụng")))
                .andExpect(content().string(containsString("Khung giờ không hợp lệ")));
    }

    @Test
    void updateForItemNotInCartRedirectsWithError() throws Exception {
        mockMvc.perform(post("/cart/update").session(session)
                        .param("packageId", "4")
                        .param("consultantId", "3")
                        .param("preferredDate", future())
                        .param("preferredTime", "10:00 - 12:00"))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("errorKey", "cart.update.notInCart"));
    }

    @Test
    void removeAndClearRedirect() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));
        mockMvc.perform(post("/cart/add/3").session(session));

        mockMvc.perform(post("/cart/remove/2").session(session))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("messageKey", "cart.remove.success"));
        assertEquals(1, ((List<?>) session.getAttribute(CartService.SESSION_KEY)).size());

        mockMvc.perform(post("/cart/clear").session(session))
                .andExpect(redirectedUrl("/cart/index"))
                .andExpect(flash().attribute("messageKey", "cart.clear.success"));
        assertNull(session.getAttribute(CartService.SESSION_KEY));
    }

    @Test
    void cartPageDoesNotLeakSensitiveData() throws Exception {
        mockMvc.perform(post("/cart/add/2").session(session));

        mockMvc.perform(get("/cart/index").session(session))
                .andExpect(content().string(not(containsString("$2a$"))))
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("Mô tả Định hướng nghề IT"))));
    }

    @Test
    void guestCanViewCartButCheckoutRequiresLogin() throws Exception {
        mockMvc.perform(get("/cart/index")).andExpect(status().isOk());
        mockMvc.perform(post("/cart/checkout")).andExpect(redirectedUrl("/auth/login"));
    }
}
