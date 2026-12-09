package poly.edu.controller;

import java.io.IOException;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.BookingForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.service.BookingService;
import poly.edu.service.BookingService.BookingList;
import poly.edu.service.BookingService.BookingLookup;
import poly.edu.service.BookingService.CancelResult;
import poly.edu.service.BookingService.CreateResult;
import poly.edu.service.CartService;
import poly.edu.service.CartService.CheckoutResult;
import poly.edu.service.ConsultationService;
import poly.edu.service.FileStorageService;

@Controller
@RequestMapping("/booking")
@RequiredArgsConstructor
public class BookingController {

    private static final String REDIRECT_LIST = "redirect:/booking/list";

    private final ConsultationService consultationService;
    private final FileStorageService fileStorageService;
    private final BookingService bookingService;
    private final CartService cartService;

    @ModelAttribute
    public void addCommonAttributes(Model model) {
        model.addAttribute("packages", consultationService.findActivePackages());
        model.addAttribute("consultants", consultationService.findActiveConsultants());
        model.addAttribute("timeSlots", consultationService.findTimeSlots());
        model.addAttribute("activeMenu", "booking");
        model.addAttribute("uploadTooLarge", false);
    }

    @GetMapping("/form")
    public String form(@RequestParam(required = false) Integer packageId, Model model) {
        BookingForm bookingForm = new BookingForm();
        bookingForm.setConsultationPackageId(packageId);
        model.addAttribute("pageTitle", "booking.title.form");
        model.addAttribute("bookingForm", bookingForm);
        return "booking/form";
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("bookingForm") BookingForm bookingForm,
                       BindingResult bindingResult,
                       HttpSession session,
                       RedirectAttributes redirectAttributes,
                       Model model) throws IOException {
        CurrentAccount account = currentAccount(session);
        validateSelections(bookingForm, bindingResult, account.getUsername());
        validateAttachment(bookingForm, bindingResult);

        if (bindingResult.hasErrors()) {
            model.addAttribute("pageTitle", "booking.title.form");
            return "booking/form";
        }

        String storedName = null;
        String originalName = null;
        MultipartFile attachment = bookingForm.getAttachment();
        if (attachment != null && !attachment.isEmpty()) {
            storedName = fileStorageService.store(attachment);
            originalName = attachment.getOriginalFilename();
        }
        CreateResult result = bookingService.create(bookingForm, account.getUsername(), storedName, originalName);
        switch (result) {
            case CREATED -> {
                redirectAttributes.addFlashAttribute("messageKey", "booking.save.success");
                return REDIRECT_LIST;
            }
            case ACCOUNT_NOT_FOUND -> {
                redirectAttributes.addFlashAttribute("errorKey", "cart.checkout.accountNotFound");
                return REDIRECT_LIST;
            }
            case PACKAGE_UNAVAILABLE -> bindingResult.rejectValue("consultationPackageId", "booking.package.inactive");
            case CONSULTANT_UNAVAILABLE -> bindingResult.rejectValue("consultantId", "booking.consultant.inactive");
            case ALREADY_BOOKED -> bindingResult.rejectValue("consultationPackageId", "booking.package.alreadyBooked");
        }
        model.addAttribute("pageTitle", "booking.title.form");
        return "booking/form";
    }

    @PostMapping("/checkout")
    public String checkout(HttpSession session, RedirectAttributes redirectAttributes) {
        CurrentAccount account = currentAccount(session);
        if (account == null) {
            redirectAttributes.addFlashAttribute("errorKey", "cart.checkout.loginRequired");
            return "redirect:/auth/login";
        }

        CheckoutResult result = cartService.checkout(session, account.getUsername());
        if (result == CheckoutResult.COMPLETED) {
            cartService.clear(session);
            redirectAttributes.addFlashAttribute("messageKey", "booking.save.success");
            return REDIRECT_LIST;
        }

        String errorKey = switch (result) {
            case EMPTY_CART -> "cart.checkout.empty";
            case INCOMPLETE_CART -> "cart.checkout.incomplete";
            case ALREADY_BOOKED -> "cart.checkout.alreadyBooked";
            case UNAVAILABLE_ITEM -> "cart.checkout.unavailable";
            case ACCOUNT_NOT_FOUND -> "cart.checkout.accountNotFound";
            case COMPLETED -> throw new IllegalStateException("Checkout result was already handled");
        };
        redirectAttributes.addFlashAttribute("errorKey", errorKey);
        return "redirect:/cart/index";
    }

    @GetMapping("/list")
    public String list(HttpSession session, Model model) {
        model.addAttribute("pageTitle", "booking.title.list");
        BookingList visible = bookingService.findVisibleBookings(currentAccount(session));
        model.addAttribute("bookings", visible.bookings());
        model.addAttribute("consultantUnlinked", visible.consultantUnlinked());
        return "booking/list";
    }

    @GetMapping("/detail/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model,
                         RedirectAttributes redirectAttributes) {
        BookingLookup lookup = bookingService.findDetail(id, currentAccount(session));
        switch (lookup.outcome()) {
            case NOT_FOUND -> {
                redirectAttributes.addFlashAttribute("errorKey", "booking.detail.notFound");
                return REDIRECT_LIST;
            }
            case FORBIDDEN -> {
                return "redirect:/auth/access-denied";
            }
            default -> {
                model.addAttribute("pageTitle", "booking.title.detail");
                model.addAttribute("booking", lookup.booking());
                return "booking/detail";
            }
        }
    }

    @PostMapping("/cancel/{id}")
    public String cancel(@PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
        CancelResult result = bookingService.cancel(id, currentAccount(session));
        if (result == CancelResult.FORBIDDEN) {
            return "redirect:/auth/access-denied";
        }
        String key = switch (result) {
            case CANCELLED -> "booking.cancel.success";
            case ALREADY_DONE -> "booking.cancel.done";
            case ALREADY_CANCELLED -> "booking.cancel.already";
            case NOT_FOUND -> "booking.detail.notFound";
            case FORBIDDEN -> throw new IllegalStateException("Forbidden result was already handled");
        };
        redirectAttributes.addFlashAttribute(result == CancelResult.CANCELLED ? "messageKey" : "errorKey", key);
        return REDIRECT_LIST;
    }

    @GetMapping("/my-packages")
    public String myPackages(HttpSession session, Model model) {
        model.addAttribute("pageTitle", "booking.title.myPackages");
        model.addAttribute("history", bookingService.findBookedPackages(currentAccount(session).getUsername()));
        return "booking/my-packages";
    }

    private CurrentAccount currentAccount(HttpSession session) {
        return session.getAttribute(CurrentAccount.SESSION_KEY) instanceof CurrentAccount account ? account : null;
    }

    private void validateSelections(BookingForm form, BindingResult bindingResult, String username) {
        if (form.getConsultationPackageId() != null
                && !consultationService.isActivePackage(form.getConsultationPackageId())) {
            bindingResult.rejectValue("consultationPackageId", "booking.package.inactive");
        } else if (form.getConsultationPackageId() != null
                && cartService.hasBooked(username, form.getConsultationPackageId())) {
            bindingResult.rejectValue("consultationPackageId", "booking.package.alreadyBooked");
        }
        if (form.getConsultantId() != null
                && !consultationService.isActiveConsultant(form.getConsultantId())) {
            bindingResult.rejectValue("consultantId", "booking.consultant.inactive");
        }
        if (form.getPreferredTime() != null
                && !consultationService.findTimeSlots().contains(form.getPreferredTime())) {
            bindingResult.rejectValue("preferredTime", "booking.time.invalid");
        }
    }

    private void validateAttachment(BookingForm form, BindingResult bindingResult) {
        MultipartFile attachment = form.getAttachment();
        if (attachment != null && !attachment.isEmpty() && !fileStorageService.isAllowed(attachment)) {
            bindingResult.rejectValue("attachment", "booking.attachment.type");
        }
    }
}
