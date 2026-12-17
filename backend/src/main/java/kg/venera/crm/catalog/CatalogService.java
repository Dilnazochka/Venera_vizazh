package kg.venera.crm.catalog;

import kg.venera.crm.auth.AuthService;
import kg.venera.crm.auth.Role;
import kg.venera.crm.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private final ServiceRepository services;
    private final CategoryRepository categories;
    private final EmployeeRepository employees;
    private final AuthService auth;

    public record ServiceView(long id, String category, String name, String description,
                              int priceFrom, int priceTo, int durationMin, boolean active) {
        static ServiceView of(SalonService s) {
            return new ServiceView(s.getId(), s.getCategory().getName(), s.getName(), s.getDescription(),
                    s.getPriceFrom(), s.getPriceTo(), s.getDurationMin(), s.isActive());
        }
    }

    public record EmployeeView(long id, String name, String specialization, int experienceYears,
                               boolean active, boolean hasAccount, List<Long> serviceIds) {
        static EmployeeView of(Employee e) {
            return new EmployeeView(e.getId(), e.getName(), e.getSpecialization(), e.getExperienceYears(), e.isActive(),
                    e.getUser() != null, e.getServices().stream().map(SalonService::getId).sorted().toList());
        }
    }

    @Transactional(readOnly = true)
    public List<ServiceView> services(boolean onlyActive) {
        return services.findAllWithCategory().stream().filter(s -> s.isActive() || !onlyActive).map(ServiceView::of).toList();
    }

    @Transactional(readOnly = true)
    public List<EmployeeView> employees(boolean onlyActive) {
        return employees.findAllWithServices().stream().filter(e -> e.isActive() || !onlyActive).map(EmployeeView::of).toList();
    }

    @Transactional
    public ServiceView saveService(Long id, AdminCatalogController.ServiceRequest r) {
        if (r.priceTo() < r.priceFrom()) throw ApiException.badRequest("Цена «до» не может быть меньше цены «от»");
        var s = id == null ? new SalonService()
                : services.findById(id).orElseThrow(() -> ApiException.notFound("Услуга не найдена"));
        var category = r.category().strip();
        s.setCategory(categories.findByNameIgnoreCase(category).orElseGet(() -> categories.save(new ServiceCategory(category))));
        s.setName(r.name().strip());
        s.setDescription(r.description() == null ? "" : r.description().strip());
        s.setPriceFrom(r.priceFrom());
        s.setPriceTo(r.priceTo());
        s.setDurationMin(r.durationMin());
        s.setActive(r.active());
        return ServiceView.of(services.save(s));
    }

    @Transactional
    public EmployeeView saveEmployee(Long id, AdminCatalogController.EmployeeRequest r) {
        var e = id == null ? new Employee()
                : employees.findById(id).orElseThrow(() -> ApiException.notFound("Мастер не найден"));
        var chosen = new HashSet<>(services.findAllById(r.serviceIds()));
        if (chosen.size() != Set.copyOf(r.serviceIds()).size()) throw ApiException.badRequest("Услуга не найдена");
        e.setName(r.name().strip());
        e.setSpecialization(r.specialization().strip());
        e.setExperienceYears(r.experienceYears());
        e.setActive(r.active());
        e.setServices(chosen);
        if (r.email() != null && !r.email().isBlank()) {
            if (e.getUser() != null) throw ApiException.conflict("У мастера уже есть аккаунт");
            e.setUser(auth.createUser(r.email(), r.password() == null ? "" : r.password(), Role.MASTER));
        }
        return EmployeeView.of(employees.save(e));
    }
}
