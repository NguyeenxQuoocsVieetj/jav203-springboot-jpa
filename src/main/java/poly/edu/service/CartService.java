package poly.edu.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpSession;
import poly.edu.dto.CartItem;
import poly.edu.dto.CartUpdateForm;
import poly.edu.entity.ConsultationPackage;
import poly.edu.repository.ConsultationPackageRepository;

@Service
public class CartService {

    public static final String SESSION_KEY = "cart";

    public enum AddResult {
        ADDED, ALREADY_IN_CART, NOT_AVAILABLE
    }

    public enum UpdateResult {
        UPDATED, NOT_IN_CART, INVALID_DATE, INVALID_TIME, INVALID_CONSULTANT
    }

    public record CartLine(Integer packageId, String packageName, Double price, Integer duration,
                           Integer consultantId, String consultantName, LocalDate preferredDate,
                           String preferredTime, boolean available) {
    }

    private final ConsultationPackageRepository packageRepository;
    private final ConsultationService consultationService;
    private final Clock clock;

    @Autowired
    public CartService(ConsultationPackageRepository packageRepository, ConsultationService consultationService) {
        this(packageRepository, consultationService, Clock.systemDefaultZone());
    }

    public CartService(ConsultationPackageRepository packageRepository, ConsultationService consultationService,
                       Clock clock) {
        this.packageRepository = packageRepository;
        this.consultationService = consultationService;
        this.clock = clock;
    }

    public AddResult add(HttpSession session, Integer packageId) {
        Optional<ConsultationPackage> pkg = findActivePackage(packageId);
        if (pkg.isEmpty()) {
            return AddResult.NOT_AVAILABLE;
        }
        List<CartItem> items = readItems(session);
        if (find(items, packageId).isPresent()) {
            return AddResult.ALREADY_IN_CART;
        }
        Integer defaultConsultant = pkg.get().getConsultantId();
        if (defaultConsultant != null && !consultationService.isActiveConsultant(defaultConsultant)) {
            defaultConsultant = null;
        }
        items.add(new CartItem(packageId, defaultConsultant, null, null));
        save(session, items);
        return AddResult.ADDED;
    }

    public UpdateResult update(HttpSession session, CartUpdateForm form) {
        List<CartItem> items = readItems(session);
        Optional<CartItem> item = find(items, form.getPackageId());
        if (item.isEmpty()) {
            return UpdateResult.NOT_IN_CART;
        }
        if (form.getPreferredDate() == null || form.getPreferredDate().isBefore(LocalDate.now(clock))) {
            return UpdateResult.INVALID_DATE;
        }
        if (form.getPreferredTime() == null || !consultationService.findTimeSlots().contains(form.getPreferredTime())) {
            return UpdateResult.INVALID_TIME;
        }
        if (!consultationService.isActiveConsultant(form.getConsultantId())) {
            return UpdateResult.INVALID_CONSULTANT;
        }
        item.get().setConsultantId(form.getConsultantId());
        item.get().setPreferredDate(form.getPreferredDate());
        item.get().setPreferredTime(form.getPreferredTime());
        save(session, items);
        return UpdateResult.UPDATED;
    }

    public boolean remove(HttpSession session, Integer packageId) {
        List<CartItem> items = readItems(session);
        boolean removed = items.removeIf(i -> i.getPackageId().equals(packageId));
        if (removed) {
            save(session, items);
        }
        return removed;
    }

    public void clear(HttpSession session) {
        session.removeAttribute(SESSION_KEY);
    }

    public List<CartItem> getItems(HttpSession session) {
        return readItems(session).stream()
                .map(i -> new CartItem(i.getPackageId(), i.getConsultantId(), i.getPreferredDate(), i.getPreferredTime()))
                .toList();
    }

    public Optional<CartItem> getItem(HttpSession session, Integer packageId) {
        return getItems(session).stream().filter(i -> i.getPackageId().equals(packageId)).findFirst();
    }

    public int count(HttpSession session) {
        return readItems(session).size();
    }

    public List<CartLine> getLines(HttpSession session) {
        List<CartItem> items = readItems(session);
        if (items.isEmpty()) {
            return List.of();
        }
        Map<Integer, ConsultationPackage> packages = packageRepository
                .findAllById(items.stream().map(CartItem::getPackageId).toList()).stream()
                .collect(Collectors.toMap(ConsultationPackage::getId, Function.identity()));
        Map<Integer, String> consultantNames = consultationService.findConsultantNames();
        List<CartLine> lines = new ArrayList<>();
        for (CartItem item : items) {
            ConsultationPackage pkg = packages.get(item.getPackageId());
            boolean available = pkg != null && Boolean.TRUE.equals(pkg.getActive());
            lines.add(new CartLine(item.getPackageId(),
                    pkg == null ? null : pkg.getName(),
                    pkg == null ? null : pkg.getPrice(),
                    pkg == null ? null : pkg.getDuration(),
                    item.getConsultantId(),
                    item.getConsultantId() == null ? null : consultantNames.get(item.getConsultantId()),
                    item.getPreferredDate(),
                    item.getPreferredTime(),
                    available));
        }
        return lines;
    }

    public double subtotal(List<CartLine> lines) {
        return lines.stream()
                .filter(CartLine::available)
                .mapToDouble(l -> l.price() == null ? 0 : l.price())
                .sum();
    }

    private Optional<ConsultationPackage> findActivePackage(Integer packageId) {
        if (packageId == null) {
            return Optional.empty();
        }
        return packageRepository.findById(packageId).filter(p -> Boolean.TRUE.equals(p.getActive()));
    }

    private Optional<CartItem> find(List<CartItem> items, Integer packageId) {
        return items.stream().filter(i -> i.getPackageId().equals(packageId)).findFirst();
    }

    @SuppressWarnings("unchecked")
    private List<CartItem> readItems(HttpSession session) {
        Object value = session.getAttribute(SESSION_KEY);
        if (value instanceof List<?> list) {
            return new ArrayList<>((List<CartItem>) list);
        }
        return new ArrayList<>();
    }

    private void save(HttpSession session, List<CartItem> items) {
        if (items.isEmpty()) {
            session.removeAttribute(SESSION_KEY);
        } else {
            session.setAttribute(SESSION_KEY, new ArrayList<>(items));
        }
    }
}
