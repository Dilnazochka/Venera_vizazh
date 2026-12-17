package kg.venera.crm.catalog;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService catalog;

    @GetMapping("/services")
    List<CatalogService.ServiceView> services() {
        return catalog.services(true);
    }

    @GetMapping("/employees")
    List<CatalogService.EmployeeView> employees() {
        return catalog.employees(true);
    }
}
