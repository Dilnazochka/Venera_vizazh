package kg.venera.crm.portfolio;

import kg.venera.crm.catalog.EmployeeRepository;
import kg.venera.crm.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PortfolioController {
    private final PortfolioRepository portfolio;
    private final EmployeeRepository employees;
    private final PhotoStorage photos;

    public record View(long id, long employeeId, long serviceId, String description, boolean visible) {
        static View of(PortfolioItem p) {
            return new View(p.getId(), p.getEmployeeId(), p.getServiceId(), p.getDescription(), p.isVisible());
        }
    }

    public record PublishRequest(boolean visible, boolean consent) {
    }

    @GetMapping("/portfolio")
    List<View> published() {
        return portfolio.findByVisibleTrueOrderById().stream().map(View::of).toList();
    }

    /** Неопубликованное фото по этой ссылке получить нельзя. */
    @GetMapping(value = "/portfolio/{id}/image", produces = MediaType.IMAGE_JPEG_VALUE)
    byte[] image(@PathVariable long id) throws IOException {
        var item = find(id);
        if (!item.isVisible()) throw ApiException.notFound("Фото не найдено");
        return photos.load(item.getImage());
    }

    @GetMapping("/admin/portfolio")
    List<View> all() {
        return portfolio.findAllByOrderById().stream().map(View::of).toList();
    }

    @GetMapping(value = "/admin/portfolio/{id}/image", produces = MediaType.IMAGE_JPEG_VALUE)
    byte[] anyImage(@PathVariable long id) throws IOException {
        return photos.load(find(id).getImage());
    }

    @PostMapping("/admin/portfolio")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public View add(@RequestParam MultipartFile photo, @RequestParam long employeeId, @RequestParam long serviceId,
                    @RequestParam(defaultValue = "false") boolean consent) throws IOException {
        var master = employees.findById(employeeId).orElseThrow(() -> ApiException.notFound("Мастер не найден"));
        if (!master.getPrices().containsKey(serviceId)) throw ApiException.badRequest("Этот мастер не выполняет выбранную услугу");
        var item = new PortfolioItem();
        item.setEmployeeId(employeeId);
        item.setServiceId(serviceId);
        item.setImage(photos.save(photo.getBytes()));
        item.setClientConsent(consent);
        item.setVisible(consent);
        return View.of(portfolio.save(item));
    }

    @PatchMapping("/admin/portfolio/{id}")
    @Transactional
    public View publish(@PathVariable long id, @RequestBody PublishRequest r) {
        if (r.visible && !r.consent) throw ApiException.badRequest("Для публикации нужно согласие человека на фото");
        var item = find(id);
        if (r.visible) item.setClientConsent(true);
        item.setVisible(r.visible);
        return View.of(portfolio.save(item));
    }

    @DeleteMapping("/admin/portfolio/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) throws IOException {
        var item = find(id);
        portfolio.delete(item);
        photos.delete(item.getImage());
    }

    private PortfolioItem find(long id) {
        return portfolio.findById(id).orElseThrow(() -> ApiException.notFound("Фото не найдено"));
    }
}
