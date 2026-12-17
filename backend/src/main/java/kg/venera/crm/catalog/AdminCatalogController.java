package kg.venera.crm.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminCatalogController {
    private final CatalogService catalog;

    public record ServiceRequest(
            @NotBlank(message = "Укажите категорию") @Size(max = 100, message = "Категория слишком длинная") String category,
            @NotBlank(message = "Укажите название") @Size(max = 150, message = "Название слишком длинное") String name,
            String description,
            @Min(value = 5, message = "Длительность не меньше 5 минут") @Max(value = 720, message = "Длительность не больше 12 часов") int durationMin,
            boolean active) {
    }

    public record OfferRequest(long serviceId, @Min(value = 0, message = "Цена не может быть отрицательной") int priceFrom, Integer priceTo) {
    }

    public record EmployeeRequest(
            @NotBlank(message = "Укажите имя") @Size(max = 120, message = "Имя слишком длинное") String name,
            @NotBlank(message = "Укажите специализацию") @Size(max = 200, message = "Специализация слишком длинная") String specialization,
            @Min(value = 0, message = "Проверьте опыт") @Max(value = 70, message = "Проверьте опыт") Integer experienceYears,
            boolean active, boolean byRequest,
            @NotNull(message = "Выберите услуги") List<@Valid OfferRequest> offers,
            @Email(message = "Проверьте email") String email, String password) {
    }

    @GetMapping("/services")
    List<CatalogService.ServiceView> services() {
        return catalog.services(false);
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    CatalogService.ServiceView addService(@Valid @RequestBody ServiceRequest r) {
        return catalog.saveService(null, r);
    }

    @PutMapping("/services/{id}")
    CatalogService.ServiceView editService(@PathVariable long id, @Valid @RequestBody ServiceRequest r) {
        return catalog.saveService(id, r);
    }

    @GetMapping("/employees")
    List<CatalogService.EmployeeView> employees() {
        return catalog.employees(false);
    }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    CatalogService.EmployeeView addEmployee(@Valid @RequestBody EmployeeRequest r) {
        return catalog.saveEmployee(null, r);
    }

    @PutMapping("/employees/{id}")
    CatalogService.EmployeeView editEmployee(@PathVariable long id, @Valid @RequestBody EmployeeRequest r) {
        return catalog.saveEmployee(id, r);
    }
}
