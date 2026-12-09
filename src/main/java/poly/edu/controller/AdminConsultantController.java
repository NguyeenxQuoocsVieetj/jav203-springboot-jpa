package poly.edu.controller;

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

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.ConsultantForm;
import poly.edu.service.ConsultantAdminService;
import poly.edu.service.ConsultantAdminService.DeleteResult;
import poly.edu.service.ConsultantAdminService.SaveResult;
import poly.edu.service.ConsultantAdminService.ToggleResult;

@Controller
@RequestMapping("/admin/consultant")
@RequiredArgsConstructor
public class AdminConsultantController {

    private static final String REDIRECT_INDEX = "redirect:/admin/consultant/index";
    private static final String FORM_VIEW = "admin/consultant/form";

    private final ConsultantAdminService consultantService;

    @GetMapping("/index")
    public String index(@RequestParam(required = false) String specialty, Model model) {
        model.addAttribute("pageTitle", "admin.consultant.title");
        model.addAttribute("consultants", consultantService.search(specialty));
        model.addAttribute("specialties", consultantService.specialties());
        model.addAttribute("specialty", specialty == null ? "" : specialty.trim());
        model.addAttribute("activeMenu", "adminConsultant");
        return "admin/consultant/index";
    }

    @GetMapping("/create")
    public String createForm(Model model) {
        return form(model, new ConsultantForm(), false);
    }

    @PostMapping("/create")
    public String create(@Valid @ModelAttribute("consultantForm") ConsultantForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return form(model, form, false);
        }
        if (consultantService.create(form) == SaveResult.DUPLICATE_EMAIL) {
            bindingResult.rejectValue("email", "admin.consultant.email.exists");
            return form(model, form, false);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.consultant.create.success");
        return REDIRECT_INDEX;
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Integer id, Model model, RedirectAttributes redirectAttributes) {
        return consultantService.findForm(id)
                .map(form -> form(model, form, true))
                .orElseGet(() -> notFound(redirectAttributes));
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("consultantForm") ConsultantForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return form(model, form, true);
        }
        SaveResult result = consultantService.update(form);
        if (result == SaveResult.NOT_FOUND) {
            return notFound(redirectAttributes);
        }
        if (result == SaveResult.DUPLICATE_EMAIL) {
            bindingResult.rejectValue("email", "admin.consultant.email.exists");
            return form(model, form, true);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.consultant.update.success");
        return REDIRECT_INDEX;
    }

    @PostMapping("/toggle/{id}")
    public String toggle(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        ToggleResult result = consultantService.toggleActive(id);
        switch (result) {
            case LOCKED -> redirectAttributes.addFlashAttribute("messageKey", "admin.consultant.locked");
            case UNLOCKED -> redirectAttributes.addFlashAttribute("messageKey", "admin.consultant.unlocked");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "admin.consultant.notFound");
        }
        return REDIRECT_INDEX;
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        DeleteResult result = consultantService.delete(id);
        switch (result) {
            case DELETED -> redirectAttributes.addFlashAttribute("messageKey", "admin.consultant.delete.success");
            case HAS_BOOKINGS -> redirectAttributes.addFlashAttribute("errorKey", "admin.consultant.delete.hasBookings");
            case DEFAULT_OF_PACKAGES -> redirectAttributes.addFlashAttribute("errorKey", "admin.consultant.delete.hasPackages");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "admin.consultant.notFound");
        }
        return REDIRECT_INDEX;
    }

    private String form(Model model, ConsultantForm form, boolean editing) {
        model.addAttribute("consultantForm", form);
        model.addAttribute("editing", editing);
        model.addAttribute("pageTitle", editing ? "admin.consultant.title.edit" : "admin.consultant.title.create");
        model.addAttribute("activeMenu", "adminConsultant");
        return FORM_VIEW;
    }

    private String notFound(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorKey", "admin.consultant.notFound");
        return REDIRECT_INDEX;
    }
}
