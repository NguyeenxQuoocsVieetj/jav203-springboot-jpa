package poly.edu.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.CartItem;
import poly.edu.dto.CartUpdateForm;
import poly.edu.dto.CurrentAccount;
import poly.edu.service.CartService;
import poly.edu.service.CartService.AddResult;
import poly.edu.service.CartService.CartLine;
import poly.edu.service.CartService.CheckoutResult;
import poly.edu.service.CartService.UpdateResult;
import poly.edu.service.ConsultationService;

@Controller
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

    private static final String REDIRECT_INDEX = "redirect:/cart/index";

    private final CartService cartService;
    private final ConsultationService consultationService;

    @GetMapping("/index")
    public String index(@RequestParam(required = false) Integer edit, HttpSession session, Model model) {
        CartUpdateForm form = null;
        if (edit != null) {
            CartItem item = cartService.getItem(session, edit).orElse(null);
            if (item != null) {
                form = new CartUpdateForm(item.getPackageId(), item.getConsultantId(),
                        item.getPreferredDate(), item.getPreferredTime());
            }
        }
        return render(session, model, form);
    }

    @PostMapping("/add/{id}")
    public String add(@PathVariable Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        AddResult result = cartService.add(session, id);
        String key = switch (result) {
            case ADDED -> "cart.add.success";
            case ALREADY_IN_CART -> "cart.add.duplicate";
            case ALREADY_BOOKED -> "cart.add.alreadyBooked";
            case NOT_AVAILABLE -> "cart.add.unavailable";
        };
        boolean failed = result == AddResult.NOT_AVAILABLE || result == AddResult.ALREADY_BOOKED;
        redirectAttributes.addFlashAttribute(failed ? "errorKey" : "messageKey", key);
        return REDIRECT_INDEX;
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("cartUpdateForm") CartUpdateForm form, BindingResult bindingResult,
                         HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        if (form.getPackageId() == null || cartService.getItem(session, form.getPackageId()).isEmpty()) {
            redirectAttributes.addFlashAttribute("errorKey", "cart.update.notInCart");
            return REDIRECT_INDEX;
        }
        if (!bindingResult.hasFieldErrors("preferredTime")
                && !consultationService.findTimeSlots().contains(form.getPreferredTime())) {
            bindingResult.rejectValue("preferredTime", "booking.time.invalid");
        }
        if (!bindingResult.hasFieldErrors("consultantId")
                && !consultationService.isActiveConsultant(form.getConsultantId())) {
            bindingResult.rejectValue("consultantId", "booking.consultant.inactive");
        }
        if (!bindingResult.hasErrors()) {
            UpdateResult result = cartService.update(session, form);
            if (result == UpdateResult.UPDATED) {
                redirectAttributes.addFlashAttribute("messageKey", "cart.update.success");
                return REDIRECT_INDEX;
            }
            rejectFromResult(result, bindingResult);
        }
        model.addAttribute("errorKey", "cart.update.error");
        return render(session, model, form);
    }

    @PostMapping("/remove/{id}")
    public String remove(@PathVariable Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        if (cartService.remove(session, id)) {
            redirectAttributes.addFlashAttribute("messageKey", "cart.remove.success");
        }
        return REDIRECT_INDEX;
    }

    @PostMapping("/clear")
    public String clear(HttpSession session, RedirectAttributes redirectAttributes) {
        cartService.clear(session);
        redirectAttributes.addFlashAttribute("messageKey", "cart.clear.success");
        return REDIRECT_INDEX;
    }

    @PostMapping("/checkout")
    public String checkout(HttpSession session, RedirectAttributes redirectAttributes) {
        Object value = session.getAttribute(CurrentAccount.SESSION_KEY);
        if (!(value instanceof CurrentAccount account)) {
            redirectAttributes.addFlashAttribute("errorKey", "cart.checkout.loginRequired");
            return "redirect:/auth/login";
        }

        CheckoutResult result = cartService.checkout(session, account.getUsername());
        if (result == CheckoutResult.COMPLETED) {
            cartService.clear(session);
            redirectAttributes.addFlashAttribute("messageKey", "booking.save.success");
            return REDIRECT_INDEX;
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
        return REDIRECT_INDEX;
    }

    private void rejectFromResult(UpdateResult result, BindingResult bindingResult) {
        switch (result) {
            case INVALID_DATE -> bindingResult.rejectValue("preferredDate", "validation.date.past");
            case INVALID_TIME -> bindingResult.rejectValue("preferredTime", "booking.time.invalid");
            case INVALID_CONSULTANT -> bindingResult.rejectValue("consultantId", "booking.consultant.inactive");
            default -> bindingResult.reject("cart.update.notInCart");
        }
    }

    private String render(HttpSession session, Model model, CartUpdateForm form) {
        List<CartLine> lines = cartService.getLines(session);
        model.addAttribute("lines", lines);
        model.addAttribute("subtotal", cartService.subtotal(lines));
        model.addAttribute("editingId", form == null ? null : form.getPackageId());
        if (form != null && !model.containsAttribute("cartUpdateForm")) {
            model.addAttribute("cartUpdateForm", form);
        }
        model.addAttribute("consultants", consultationService.findActiveConsultants());
        model.addAttribute("timeSlots", consultationService.findTimeSlots());
        model.addAttribute("activeMenu", "cart");
        return "cart/index";
    }
}
