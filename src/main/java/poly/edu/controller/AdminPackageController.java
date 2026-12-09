package poly.edu.controller;

import java.io.IOException;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.PackageForm;
import poly.edu.entity.ConsultationPackage;
import poly.edu.service.ImageStorageService;
import poly.edu.service.PackageAdminService;
import poly.edu.service.PackageAdminService.DeleteResult;
import poly.edu.service.PackageAdminService.SaveResult;

@Controller
@RequestMapping("/admin/package")
@RequiredArgsConstructor
public class AdminPackageController {

    private static final String REDIRECT_INDEX = "redirect:/admin/package/index";
    private static final String FORM_VIEW = "admin/package/form";

    private final PackageAdminService packageService;
    private final ImageStorageService imageStorageService;

    @GetMapping({"/index", "/page"})
    public String index(@RequestParam(required = false) String keyword,
                        @RequestParam(required = false) String categoryId,
                        @RequestParam(required = false) String sort,
                        @RequestParam(defaultValue = "1") int page,
                        Model model) {
        Page<ConsultationPackage> result = packageService.search(keyword, categoryId, sort, page);
        model.addAttribute("pageTitle", "admin.package.title");
        model.addAttribute("packages", result.getContent());
        model.addAttribute("currentPage", result.getNumber() + 1);
        model.addAttribute("totalPages", result.getTotalPages());
        model.addAttribute("totalElements", result.getTotalElements());
        model.addAttribute("keyword", keyword == null ? "" : keyword.trim());
        model.addAttribute("selectedCategory", categoryId == null || categoryId.isBlank() ? null : categoryId.trim());
        model.addAttribute("sort", packageService.normalizeSort(sort));
        model.addAttribute("sortOptions", PackageAdminService.SORT_OPTIONS);
        model.addAttribute("categories", packageService.categories());
        model.addAttribute("categoryNames", packageService.categoryNames());
        model.addAttribute("activeMenu", "adminPackage");
        return "admin/package/index";
    }

    @GetMapping("/create")
    public String createForm(Model model) {
        return form(model, new PackageForm(), false);
    }

    @PostMapping("/create")
    public String create(@Valid @ModelAttribute("packageForm") PackageForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) throws IOException {
        validateImage(form, bindingResult);
        if (bindingResult.hasErrors()) {
            return form(model, form, false);
        }
        SaveResult result = packageService.create(form);
        if (result != SaveResult.SAVED) {
            rejectFromResult(result, bindingResult);
            return form(model, form, false);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.package.create.success");
        return REDIRECT_INDEX;
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Integer id, Model model, RedirectAttributes redirectAttributes) {
        return packageService.findForm(id)
                .map(form -> form(model, form, true))
                .orElseGet(() -> notFound(redirectAttributes));
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("packageForm") PackageForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) throws IOException {
        validateImage(form, bindingResult);
        if (bindingResult.hasErrors()) {
            form.setCurrentImage(packageService.findCurrentImage(form.getId()).orElse(null));
            return form(model, form, true);
        }
        SaveResult result = packageService.update(form);
        if (result == SaveResult.NOT_FOUND) {
            return notFound(redirectAttributes);
        }
        if (result != SaveResult.SAVED) {
            rejectFromResult(result, bindingResult);
            form.setCurrentImage(packageService.findCurrentImage(form.getId()).orElse(null));
            return form(model, form, true);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.package.update.success");
        return REDIRECT_INDEX;
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        DeleteResult result = packageService.delete(id);
        switch (result) {
            case DELETED -> redirectAttributes.addFlashAttribute("messageKey", "admin.package.delete.success");
            case HAS_BOOKINGS -> redirectAttributes.addFlashAttribute("errorKey", "admin.package.delete.hasBookings");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "admin.package.notFound");
        }
        return REDIRECT_INDEX;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleFileTooLarge(Model model) {
        String view = form(model, new PackageForm(), false);
        model.addAttribute("uploadTooLarge", true);
        return view;
    }

    private String form(Model model, PackageForm form, boolean editing) {
        model.addAttribute("packageForm", form);
        model.addAttribute("editing", editing);
        model.addAttribute("uploadTooLarge", false);
        model.addAttribute("pageTitle", editing ? "admin.package.title.edit" : "admin.package.title.create");
        model.addAttribute("categories", packageService.categories());
        model.addAttribute("consultants", packageService.consultants());
        model.addAttribute("activeMenu", "adminPackage");
        return FORM_VIEW;
    }

    private String notFound(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorKey", "admin.package.notFound");
        return REDIRECT_INDEX;
    }

    private void validateImage(PackageForm form, BindingResult bindingResult) {
        MultipartFile image = form.getImage();
        if (image != null && !image.isEmpty() && !imageStorageService.isAllowed(image)) {
            bindingResult.rejectValue("image", "admin.package.image.type");
        }
    }

    private void rejectFromResult(SaveResult result, BindingResult bindingResult) {
        switch (result) {
            case CATEGORY_NOT_FOUND -> bindingResult.rejectValue("categoryId", "admin.package.category.invalid");
            case CONSULTANT_NOT_FOUND -> bindingResult.rejectValue("consultantId", "admin.package.consultant.invalid");
            case IMAGE_REJECTED -> bindingResult.rejectValue("image", "admin.package.image.type");
            default -> bindingResult.reject("admin.package.notFound");
        }
    }
}
