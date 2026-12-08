package poly.edu.controller;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import lombok.RequiredArgsConstructor;
import poly.edu.entity.ConsultationPackage;
import poly.edu.service.ConsultationService;

@Controller
@RequestMapping("/consultation")
@RequiredArgsConstructor
public class ConsultationController {

    private static final int RELATED_LIMIT = 3;

    private final ConsultationService consultationService;

    @GetMapping("/list")
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) String categoryId,
                       @RequestParam(required = false) Double minPrice,
                       @RequestParam(required = false) Double maxPrice,
                       @RequestParam(required = false) String sort,
                       @RequestParam(defaultValue = "1") int page,
                       Model model) {
        return renderList(model, keyword, categoryId, minPrice, maxPrice, sort, page);
    }

    @GetMapping("/search")
    public String search(@RequestParam(required = false) String keyword,
                         @RequestParam(required = false) String sort,
                         @RequestParam(defaultValue = "1") int page,
                         Model model) {
        return renderList(model, keyword, null, null, null, sort, page);
    }

    @GetMapping("/category/{id}")
    public String category(@PathVariable String id,
                           @RequestParam(required = false) String sort,
                           @RequestParam(defaultValue = "1") int page,
                           Model model) {
        return renderList(model, null, id, null, null, sort, page);
    }

    @GetMapping("/search-price")
    public String searchByPrice(@RequestParam(required = false) Double min,
                                @RequestParam(required = false) Double max,
                                @RequestParam(required = false) String sort,
                                @RequestParam(defaultValue = "1") int page,
                                Model model) {
        return renderList(model, null, null, min, max, sort, page);
    }

    @GetMapping("/detail/{id}")
    public String detail(@PathVariable Integer id, Model model) {
        ConsultationPackage pkg = consultationService.findPackageById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy gói tư vấn"));
        model.addAttribute("pkg", pkg);
        model.addAttribute("consultant", consultationService.findConsultantById(pkg.getConsultantId()).orElse(null));
        model.addAttribute("related",
                consultationService.findRelatedPackages(pkg.getCategoryId(), pkg.getId(), RELATED_LIMIT));
        model.addAttribute("categoryNames", consultationService.findCategoryNames());
        model.addAttribute("activeMenu", "consultation");
        return "consultation/detail";
    }

    private String renderList(Model model, String keyword, String categoryId, Double minPrice,
                              Double maxPrice, String sort, int page) {
        String normalizedKeyword = consultationService.normalize(keyword);
        String normalizedCategory = consultationService.normalize(categoryId);
        String sortKey = consultationService.normalizeSort(sort);
        Page<ConsultationPackage> result = consultationService.searchPackages(
                normalizedKeyword, normalizedCategory, minPrice, maxPrice, sortKey, page);

        model.addAttribute("pageTitle", resolveTitle(normalizedKeyword, normalizedCategory, minPrice, maxPrice));
        model.addAttribute("packages", result.getContent());
        model.addAttribute("currentPage", result.getNumber() + 1);
        model.addAttribute("totalPages", result.getTotalPages());
        model.addAttribute("totalElements", result.getTotalElements());
        model.addAttribute("keyword", normalizedKeyword == null ? "" : normalizedKeyword);
        model.addAttribute("selectedCategory", normalizedCategory);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("sort", sortKey);
        model.addAttribute("sortOptions", ConsultationService.SORT_OPTIONS);
        model.addAttribute("pageUrl", buildListUrl(normalizedKeyword, normalizedCategory, minPrice, maxPrice, sortKey));
        model.addAttribute("categoryUrl", buildListUrl(normalizedKeyword, null, minPrice, maxPrice, sortKey));
        model.addAttribute("categories", consultationService.findCategories());
        model.addAttribute("categoryNames", consultationService.findCategoryNames());
        model.addAttribute("activeMenu", "consultation");
        return "consultation/list";
    }

    private String resolveTitle(String keyword, String categoryId, Double minPrice, Double maxPrice) {
        if (keyword != null) {
            return "consultation.title.search";
        }
        if (categoryId != null) {
            return "consultation.title.category";
        }
        if (minPrice != null || maxPrice != null) {
            return "consultation.title.price";
        }
        return "consultation.title.all";
    }

    private String buildListUrl(String keyword, String categoryId, Double minPrice, Double maxPrice, String sort) {
        return UriComponentsBuilder.fromPath("/consultation/list")
                .queryParamIfPresent("keyword", Optional.ofNullable(keyword))
                .queryParamIfPresent("categoryId", Optional.ofNullable(categoryId))
                .queryParamIfPresent("minPrice", Optional.ofNullable(minPrice).map(this::formatPrice))
                .queryParamIfPresent("maxPrice", Optional.ofNullable(maxPrice).map(this::formatPrice))
                .queryParam("sort", sort)
                .encode()
                .build()
                .toUriString();
    }

    private String formatPrice(Double price) {
        return price % 1 == 0 ? String.valueOf(price.longValue()) : String.valueOf(price);
    }
}
