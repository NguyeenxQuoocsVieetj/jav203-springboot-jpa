package poly.edu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.lenient;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;

import poly.edu.dto.CartItem;
import poly.edu.dto.CartUpdateForm;
import poly.edu.entity.ConsultationPackage;
import poly.edu.repository.ConsultationPackageRepository;
import poly.edu.service.CartService.AddResult;
import poly.edu.service.CartService.UpdateResult;
import poly.edu.support.TestCatalog;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    @Mock
    private ConsultationPackageRepository packageRepository;

    @Mock
    private ConsultationService consultationService;

    private CartService cartService;
    private MockHttpSession session;
    private final List<ConsultationPackage> packages = TestCatalog.packages();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        cartService = new CartService(packageRepository, consultationService, clock);
        session = new MockHttpSession();
        lenient().when(packageRepository.findById(anyInt())).thenAnswer(inv -> packages.stream()
                .filter(p -> p.getId().equals(inv.getArgument(0))).findFirst());
        lenient().when(packageRepository.findAllById(anyIterable())).thenAnswer(inv -> {
            Iterable<Integer> ids = inv.getArgument(0);
            List<Integer> list = new java.util.ArrayList<>();
            ids.forEach(list::add);
            return packages.stream().filter(p -> list.contains(p.getId())).toList();
        });
        lenient().when(consultationService.isActiveConsultant(anyInt()))
                .thenAnswer(inv -> (Integer) inv.getArgument(0) != 5);
        lenient().when(consultationService.findTimeSlots())
                .thenReturn(List.of("08:00 - 10:00", "10:00 - 12:00", "13:30 - 15:30", "15:30 - 17:30"));
        lenient().when(consultationService.findConsultantNames())
                .thenReturn(Map.of(1, "Nguyễn Minh Anh", 2, "Trần Quốc Huy", 3, "Lê Thu Hà", 4, "Phạm Đức Long"));
    }

    private CartUpdateForm form(Integer packageId, Integer consultantId, LocalDate date, String time) {
        return new CartUpdateForm(packageId, consultantId, date, time);
    }

    @Test
    void addsActivePackageWithDefaultConsultant() {
        assertEquals(AddResult.ADDED, cartService.add(session, 2));

        List<CartItem> items = cartService.getItems(session);
        assertEquals(1, items.size());
        assertEquals(2, items.get(0).getPackageId());
        assertEquals(2, items.get(0).getConsultantId());
        assertNull(items.get(0).getPreferredDate());
        assertTrue(session.getAttribute(CartService.SESSION_KEY) instanceof List<?>);
    }

    @Test
    void unknownPackageIsNotAdded() {
        assertEquals(AddResult.NOT_AVAILABLE, cartService.add(session, 999));
        assertEquals(AddResult.NOT_AVAILABLE, cartService.add(session, null));
        assertEquals(0, cartService.count(session));
    }

    @Test
    void inactivePackageIsNotAdded() {
        assertEquals(AddResult.NOT_AVAILABLE, cartService.add(session, 7));
        assertEquals(0, cartService.count(session));
    }

    @Test
    void samePackageIsNotAddedTwice() {
        cartService.add(session, 3);

        assertEquals(AddResult.ALREADY_IN_CART, cartService.add(session, 3));
        assertEquals(1, cartService.count(session));
    }

    @Test
    void inactiveDefaultConsultantIsNotPreselected() {
        packages.get(0).setConsultantId(5);

        cartService.add(session, 1);

        assertNull(cartService.getItems(session).get(0).getConsultantId());
    }

    @Test
    void updateStoresScheduleForItemInCart() {
        cartService.add(session, 2);

        UpdateResult result = cartService.update(session, form(2, 3, TODAY.plusDays(1), "10:00 - 12:00"));

        assertEquals(UpdateResult.UPDATED, result);
        CartItem item = cartService.getItems(session).get(0);
        assertEquals(3, item.getConsultantId());
        assertEquals(TODAY.plusDays(1), item.getPreferredDate());
        assertEquals("10:00 - 12:00", item.getPreferredTime());
        assertTrue(item.isComplete());
    }

    @Test
    void updateAcceptsToday() {
        cartService.add(session, 2);

        assertEquals(UpdateResult.UPDATED, cartService.update(session, form(2, 3, TODAY, "08:00 - 10:00")));
    }

    @Test
    void updateRejectsPastDate() {
        cartService.add(session, 2);

        assertEquals(UpdateResult.INVALID_DATE,
                cartService.update(session, form(2, 3, TODAY.minusDays(1), "08:00 - 10:00")));
        assertNull(cartService.getItems(session).get(0).getPreferredDate());
    }

    @Test
    void updateRejectsUnknownTimeAndInactiveConsultantAndMissingItem() {
        cartService.add(session, 2);

        assertEquals(UpdateResult.INVALID_TIME, cartService.update(session, form(2, 3, TODAY, "23:00 - 24:00")));
        assertEquals(UpdateResult.INVALID_CONSULTANT, cartService.update(session, form(2, 5, TODAY, "08:00 - 10:00")));
        assertEquals(UpdateResult.NOT_IN_CART, cartService.update(session, form(4, 3, TODAY, "08:00 - 10:00")));
    }

    @Test
    void removeDeletesOnlyThatItem() {
        cartService.add(session, 2);
        cartService.add(session, 3);

        assertTrue(cartService.remove(session, 2));
        assertFalse(cartService.remove(session, 2));
        assertEquals(List.of(3), cartService.getItems(session).stream().map(CartItem::getPackageId).toList());
    }

    @Test
    void clearRemovesEverything() {
        cartService.add(session, 2);
        cartService.add(session, 3);

        cartService.clear(session);

        assertEquals(0, cartService.count(session));
        assertNull(session.getAttribute(CartService.SESSION_KEY));
    }

    @Test
    void subtotalUsesPricesFromRepository() {
        cartService.add(session, 2);
        cartService.add(session, 3);
        packages.get(1).setPrice(550000.0);

        var lines = cartService.getLines(session);

        assertEquals(950000.0, cartService.subtotal(lines));
        assertEquals("Trần Quốc Huy", lines.get(0).consultantName());
    }

    @Test
    void packageDeactivatedAfterAddingIsExcludedFromSubtotal() {
        cartService.add(session, 2);
        cartService.add(session, 3);
        packages.get(2).setActive(false);

        var lines = cartService.getLines(session);

        assertFalse(lines.get(1).available());
        assertEquals(500000.0, cartService.subtotal(lines));
    }

    @Test
    void getItemsReturnsCopiesThatDoNotChangeSession() {
        cartService.add(session, 2);

        cartService.getItems(session).get(0).setPreferredTime("hack");

        assertNull(cartService.getItems(session).get(0).getPreferredTime());
    }
}
