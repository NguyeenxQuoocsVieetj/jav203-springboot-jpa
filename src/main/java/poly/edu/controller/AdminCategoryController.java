package poly.edu.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import poly.edu.dto.CategoryForm;
import poly.edu.service.CategoryAdminService;
import poly.edu.service.CategoryAdminService.DeleteResult;
import poly.edu.service.CategoryAdminService.SaveResult;

@Controller
@RequestMapping("/admin/category")
@RequiredArgsConstructor
public class AdminCategoryController {

    private static final String REDIRECT_INDEX = "redirect:/admin/category/index";
    private static final String FORM_VIEW = "admin/category/form";

    private final CategoryAdminService categoryService;

    @GetMapping("/index")
    public String index(Model model) {
        model.addAttribute("pageTitle", "admin.category.title");
        model.addAttribute("rows", categoryService.findRows());
        model.addAttribute("activeMenu", "adminCategory");
        return "admin/category/index";
    }

    @GetMapping("/create")
    public String createForm(Model model) {
        return form(model, new CategoryForm(), false);
    }

    @PostMapping("/create")
    public String create(@Valid @ModelAttribute("categoryForm") CategoryForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return form(model, form, false);
        }
        if (categoryService.create(form) == SaveResult.DUPLICATE_ID) {
            bindingResult.rejectValue("id", "admin.category.id.exists");
            return form(model, form, false);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.category.create.success");
        return REDIRECT_INDEX;
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable String id, Model model, RedirectAttributes redirectAttributes) {
        return categoryService.findForm(id)
                .map(form -> form(model, form, true))
                .orElseGet(() -> notFound(redirectAttributes));
    }

    @PostMapping("/update")
    public String update(@Valid @ModelAttribute("categoryForm") CategoryForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return form(model, form, true);
        }
        if (categoryService.update(form) == SaveResult.NOT_FOUND) {
            return notFound(redirectAttributes);
        }
        redirectAttributes.addFlashAttribute("messageKey", "admin.category.update.success");
        return REDIRECT_INDEX;
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable String id, RedirectAttributes redirectAttributes) {
        DeleteResult result = categoryService.delete(id);
        switch (result) {
            case DELETED -> redirectAttributes.addFlashAttribute("messageKey", "admin.category.delete.success");
            case HAS_PACKAGES -> redirectAttributes.addFlashAttribute("errorKey", "admin.category.delete.hasPackages");
            case NOT_FOUND -> redirectAttributes.addFlashAttribute("errorKey", "admin.category.notFound");
        }
        return REDIRECT_INDEX;
    }

    private String form(Model model, CategoryForm form, boolean editing) {
        model.addAttribute("categoryForm", form);
        model.addAttribute("editing", editing);
        model.addAttribute("pageTitle", editing ? "admin.category.title.edit" : "admin.category.title.create");
        model.addAttribute("activeMenu", "adminCategory");
        return FORM_VIEW;
    }

    private String notFound(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorKey", "admin.category.notFound");
        return REDIRECT_INDEX;
    }
}
