package kg.venera.crm;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/** Проверяет API целиком: HTTP, права, правила салона и ограничения PostgreSQL. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class BookingApiTest {
    private static EmbeddedPostgres db;
    private static FakeLlm llm;
    private static FakeTelegram tg;
    private static final ZoneId ZONE = ZoneId.of("Asia/Bishkek");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) throws IOException {
        db = EmbeddedPostgres.start();
        r.add("spring.datasource.url", () -> db.getJdbcUrl("postgres", "postgres"));
        r.add("spring.datasource.username", () -> "postgres");
        llm = new FakeLlm();
        r.add("ai.base-url", llm::url);
        r.add("ai.api-key", () -> "test-key");
        r.add("ai.messages-per-hour", () -> "5");
        tg = new FakeTelegram();
        r.add("telegram.api-url", tg::url);
        r.add("telegram.token", () -> "TEST");
        r.add("telegram.salon-chat-id", () -> "-100");
        r.add("telegram.poll-seconds", () -> "1");
    }

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate sql;

    record Response(int status, Object body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> map() {
            return (Map<String, Object>) body;
        }

        List<?> list() {
            return (List<?>) body;
        }
    }

    Response call(HttpMethod method, String path, String token, Object body) {
        var request = RestClient.create("http://localhost:" + port).method(method).uri(path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.body(body);
        return request.exchange((q, s) -> {
            Object b = null;
            if (s.getHeaders().getContentType() != null) b = s.bodyTo(Object.class);
            return new Response(s.getStatusCode().value(), b);
        });
    }

    String login(String email) {
        var r = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", email, "password", "demo12345"));
        assertThat(r.status).isEqualTo(200);
        return (String) r.map().get("token");
    }

    String newClient() {
        var r = call(HttpMethod.POST, "/api/auth/register", null, Map.of("email", UUID.randomUUID() + "@test.kg",
                "password", "password123", "name", "Клиент", "phone", "+996 555 123 456"));
        assertThat(r.status).isEqualTo(201);
        return (String) r.map().get("token");
    }

    long id(String table, String name) {
        return sql.queryForObject("select id from " + table + " where name = ?", Long.class, name);
    }

    /** Следующий вторник: рабочий день, который ещё не наступил. */
    static LocalDate tuesday() {
        return LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.TUESDAY));
    }

    static String at(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(ZONE).toInstant().toString();
    }

    Map<String, Object> booking(String startAt) {
        return new HashMap<>(Map.of("serviceId", id("services", "Свадебный макияж"), "employeeId", id("employees", "Айпери"),
                "startAt", startAt, "requestKey", UUID.randomUUID().toString()));
    }

    Response book(String token, String startAt) {
        return call(HttpMethod.POST, "/api/bookings", token, booking(startAt));
    }

    @BeforeEach
    void clean() {
        sql.execute("truncate booking_items, bookings, notifications, time_off restart identity cascade");
    }

    @Test
    void fiftyClientsOneSlotOneBooking() throws Exception {
        var tokens = new ArrayList<String>();
        for (int i = 0; i < 50; i++) tokens.add(newClient());
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(50)) {
            var results = tokens.stream().map(t -> pool.submit(() -> {
                start.await();
                return book(t, at(tuesday(), 14, 0));
            })).toList();
            start.countDown();
            int created = 0, taken = 0;
            for (var f : results) {
                var r = f.get(60, TimeUnit.SECONDS);
                if (r.status == 201) created++;
                if (r.status == 409) {
                    taken++;
                    assertThat((List<?>) r.map().get("alternatives")).isNotEmpty();
                }
            }
            assertThat(created).isEqualTo(1);
            assertThat(taken).isEqualTo(49);
        }
        assertThat(sql.queryForObject("select count(*) from bookings", Integer.class)).isEqualTo(1);
    }

    @org.junit.jupiter.api.RepeatedTest(5)
    void doubleClickCreatesOneBooking() throws Exception {
        var token = newClient();
        var body = booking(at(tuesday(), 14, 0));
        try (var pool = Executors.newFixedThreadPool(5)) {
            Callable<Response> click = () -> call(HttpMethod.POST, "/api/bookings", token, body);
            var results = pool.invokeAll(Collections.nCopies(5, click));
            var ids = new HashSet<>();
            for (var f : results) {
                assertThat(f.get().status).isEqualTo(201);
                ids.add(f.get().map().get("id"));
            }
            assertThat(ids).hasSize(1);
        }
    }

    @Test
    void cancelledTimeBecomesFree() {
        var token = newClient();
        var id = book(token, at(tuesday(), 14, 0)).map().get("id");
        assertThat(book(newClient(), at(tuesday(), 14, 0)).status).isEqualTo(409);
        assertThat(call(HttpMethod.PATCH, "/api/bookings/" + id + "/cancel", token, null).status).isEqualTo(200);
        assertThat(book(newClient(), at(tuesday(), 14, 0)).status).isEqualTo(201);
    }

    @Test
    void rescheduleMovesBooking() {
        var token = newClient();
        var id = book(token, at(tuesday(), 14, 0)).map().get("id");
        book(newClient(), at(tuesday(), 17, 0));
        var path = "/api/bookings/" + id + "/reschedule";
        assertThat(call(HttpMethod.PATCH, path, token, Map.of("startAt", at(tuesday(), 16, 30))).status).isEqualTo(409);
        // Новое время частично совпадает со старым временем этой же записи: так можно
        assertThat(call(HttpMethod.PATCH, path, token, Map.of("startAt", at(tuesday(), 14, 30))).status).isEqualTo(200);
        assertThat(call(HttpMethod.GET, "/api/bookings/my", token, null).list()).hasSize(1);
    }

    @Test
    void breakDayOffAndWrongTimeAreRejected() {
        var token = newClient();
        assertThat(book(token, at(tuesday(), 12, 30)).status).isEqualTo(409);             // заходит на перерыв
        assertThat(book(token, at(tuesday().minusDays(1), 14, 0)).status).isEqualTo(409); // понедельник, выходной
        assertThat(book(token, at(tuesday(), 14, 7)).status).isEqualTo(409);              // не по сетке
        assertThat(book(token, at(tuesday().minusDays(14), 14, 0)).status).isEqualTo(409); // прошлое
        var admin = login("admin@demo.test");
        var day = Map.of("from", tuesday().toString(), "to", tuesday().toString(), "reason", "Отпуск");
        assertThat(call(HttpMethod.POST, "/api/admin/employees/" + id("employees", "Айпери") + "/time-off", admin, day).status).isEqualTo(201);
        assertThat(book(token, at(tuesday(), 14, 0)).status).isEqualTo(409);
    }

    @Test
    void strangersCannotSeeOrChangeBooking() {
        var id = book(newClient(), at(tuesday(), 14, 0)).map().get("id");
        var stranger = newClient();
        assertThat(call(HttpMethod.PATCH, "/api/bookings/" + id + "/cancel", stranger, null).status).isEqualTo(404);
        assertThat(call(HttpMethod.GET, "/api/bookings/" + id + "/slots?date=" + tuesday(), stranger, null).status).isEqualTo(404);
        assertThat(call(HttpMethod.GET, "/api/bookings/my", stranger, null).list()).isEmpty();
        assertThat(call(HttpMethod.PATCH, "/api/bookings/" + id + "/cancel", login("aiperi@demo.test"), null).status).isEqualTo(404);
    }

    @Test
    void adminAreaIsClosedForOthers() {
        for (var path : List.of("/api/admin/services", "/api/admin/customers", "/api/admin/bookings?from=2030-01-01&to=2030-01-02")) {
            assertThat(call(HttpMethod.GET, path, null, null).status).isEqualTo(401);
            assertThat(call(HttpMethod.GET, path, newClient(), null).status).isEqualTo(403);
            assertThat(call(HttpMethod.GET, path, login("aiperi@demo.test"), null).status).isEqualTo(403);
            assertThat(call(HttpMethod.GET, path, login("admin@demo.test"), null).status).isEqualTo(200);
        }
        assertThat(book(null, at(tuesday(), 14, 0)).status).isEqualTo(401);
        assertThat(book("fake.token.value", at(tuesday(), 14, 0)).status).isEqualTo(401);
    }

    @Test
    void masterSeesOnlyOwnBookingsWithoutPhone() {
        book(newClient(), at(tuesday(), 14, 0));
        var mine = call(HttpMethod.GET, "/api/bookings/my", login("aiperi@demo.test"), null).list();
        assertThat(mine).hasSize(1);
        assertThat((Map<?, ?>) mine.getFirst()).extracting(m -> m.get("phone")).isNull();
        assertThat(call(HttpMethod.GET, "/api/bookings/my", login("meerim@demo.test"), null).list()).isEmpty();
        assertThat(call(HttpMethod.GET, "/api/notifications", login("aiperi@demo.test"), null).list()).hasSize(1);
    }

    @Test
    void adminBooksByPhoneAndChangesStatus() {
        var admin = login("admin@demo.test");
        var r = call(HttpMethod.POST, "/api/admin/bookings", admin,
                Map.of("booking", booking(at(tuesday(), 14, 0)), "name", "Гульнара", "phone", "0555 111 222"));
        assertThat(r.status).isEqualTo(201);
        assertThat(r.map().get("status")).isEqualTo("CONFIRMED");
        var path = "/api/admin/bookings/" + r.map().get("id") + "/status";
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("status", "COMPLETED")).status).isEqualTo(409); // время не наступило
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("status", "CANCELLED")).status).isEqualTo(200);
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("status", "CONFIRMED")).status).isEqualTo(409);
    }

    @Test
    void lateCancellationIsClosedForClient() {
        var token = newClient();
        var id = book(token, at(tuesday(), 14, 0)).map().get("id");
        sql.update("update booking_items set start_at = now() + interval '2 hours', end_at = now() + interval '3 hours' where booking_id = ?", id);
        assertThat(call(HttpMethod.PATCH, "/api/bookings/" + id + "/cancel", token, null).status).isEqualTo(409);
    }

    @Test
    void priceChangeDoesNotAffectOldBooking() {
        var token = newClient();
        book(token, at(tuesday(), 14, 0));
        savePrice(5000);
        assertThat(mine(token).get("priceFrom")).isEqualTo(3000);
        savePrice(3000);
    }

    Map<?, ?> mine(String token) {
        return (Map<?, ?>) call(HttpMethod.GET, "/api/bookings/my", token, null).list().getFirst();
    }

    void savePrice(int price) {
        var body = Map.of("name", "Айпери", "specialization", "Визажист", "active", true, "byRequest", false,
                "offers", List.of(Map.of("serviceId", id("services", "Свадебный макияж"), "priceFrom", price, "priceTo", price)));
        assertThat(call(HttpMethod.PUT, "/api/admin/employees/" + id("employees", "Айпери"), login("admin@demo.test"), body).status).isEqualTo(200);
    }

    @Test
    void earlyTimeCostsMore() {
        var token = newClient();
        assertThat(book(token, at(tuesday(), 4, 30)).status).isEqualTo(409); // раньше 5:00 нельзя
        var id = book(token, at(tuesday(), 7, 0)).map().get("id");
        assertThat(mine(token).get("priceFrom")).isEqualTo(3200);
        var path = "/api/bookings/" + id + "/reschedule";
        assertThat(call(HttpMethod.PATCH, path, token, Map.of("startAt", at(tuesday(), 6, 30))).map().get("priceTo")).isEqualTo(3500);
        assertThat(call(HttpMethod.PATCH, path, token, Map.of("startAt", at(tuesday(), 10, 0))).map().get("priceFrom")).isEqualTo(3000);
    }

    @Test
    void hairHasOpenPriceAndNoEarlyTime() {
        var body = booking(at(tuesday(), 14, 0));
        body.put("serviceId", id("services", "Укладка"));
        body.put("employeeId", id("employees", "Мээрим"));
        var r = call(HttpMethod.POST, "/api/bookings", newClient(), body);
        assertThat(r.map().get("priceFrom")).isEqualTo(1000);
        assertThat(r.map().get("priceTo")).isNull();
        body.put("startAt", at(tuesday(), 7, 0));
        body.put("requestKey", UUID.randomUUID().toString());
        assertThat(call(HttpMethod.POST, "/api/bookings", newClient(), body).status).isEqualTo(409);
    }

    @Test
    void masterByRequestIsBookedOnlyByAdmin() {
        var body = booking(at(tuesday(), 20, 0));
        body.put("employeeId", id("employees", "Венера"));
        assertThat(call(HttpMethod.POST, "/api/bookings", newClient(), body).status).isEqualTo(409);
        var r = call(HttpMethod.POST, "/api/admin/bookings", login("admin@demo.test"), Map.of("booking", body, "name", "Гульнара", "phone", "0555 111 222"));
        assertThat(r.status).isEqualTo(201);
        assertThat(r.map().get("priceFrom")).isEqualTo(5000);
    }

    Response upload(String token, byte[] file, boolean consent) {
        var form = new org.springframework.util.LinkedMultiValueMap<String, Object>();
        form.add("photo", new org.springframework.core.io.ByteArrayResource(file) {
            @Override
            public String getFilename() {
                return "../../photo.jpg";
            }
        });
        form.add("employeeId", id("employees", "Айпери"));
        form.add("serviceId", id("services", "Свадебный макияж"));
        form.add("consent", consent);
        return call(HttpMethod.POST, "/api/admin/portfolio", token, form);
    }

    int imageStatus(Object id) {
        return RestClient.create("http://localhost:" + port).get().uri("/api/portfolio/" + id + "/image")
                .exchange((q, s) -> s.getStatusCode().value());
    }

    @Test
    void photoIsPublishedOnlyWithConsent() throws IOException {
        var admin = login("admin@demo.test");
        var png = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(40, 50, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", png);
        assertThat(upload(newClient(), png.toByteArray(), true).status).isEqualTo(403);
        assertThat(upload(admin, "это не картинка".getBytes(), true).status).isEqualTo(400);
        var id = upload(admin, png.toByteArray(), false).map().get("id");
        assertThat(imageStatus(id)).isEqualTo(404);
        assertThat(call(HttpMethod.GET, "/api/portfolio", null, null).list()).isEmpty();
        var path = "/api/admin/portfolio/" + id;
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("visible", true, "consent", false)).status).isEqualTo(400);
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("visible", true, "consent", true)).status).isEqualTo(200);
        assertThat(imageStatus(id)).isEqualTo(200);
        assertThat(call(HttpMethod.DELETE, path, admin, null).status).isEqualTo(204);
        assertThat(imageStatus(id)).isEqualTo(404);
    }

    @Test
    void scheduleCanBeSavedTwice() {
        var admin = login("admin@demo.test");
        var path = "/api/admin/employees/" + id("employees", "Мээрим") + "/schedule";
        var days = List.of(Map.of("weekday", 2, "start", "09:00", "end", "15:00"));
        assertThat(call(HttpMethod.PUT, path, admin, days).status).isEqualTo(200);
        assertThat(call(HttpMethod.PUT, path, admin, days).status).isEqualTo(200);
        assertThat(call(HttpMethod.GET, path, admin, null).list()).hasSize(1);
        var bad = List.of(Map.of("weekday", 2, "start", "15:00", "end", "09:00"));
        assertThat(call(HttpMethod.PUT, path, admin, bad).status).isEqualTo(400);
    }

    @Test
    void passwordGuessingIsLimited() {
        var body = Map.of("email", "nobody@test.kg", "password", "wrong-password");
        for (int i = 0; i < 10; i++) assertThat(call(HttpMethod.POST, "/api/auth/login", null, body).status).isEqualTo(401);
        assertThat(call(HttpMethod.POST, "/api/auth/login", null, body).status).isEqualTo(429);
    }

    // ---------- AI-помощник: вместо настоящей модели отвечает FakeLlm по сценарию ----------

    Response ask(String token) {
        return call(HttpMethod.POST, "/api/assistant/messages", token,
                Map.of("messages", List.of(Map.of("role", "user", "text", "Свадебный макияж у Айпери"))));
    }

    String prepare(int hour) {
        return FakeLlm.toolCall("prepare_booking", "{\\\"service_id\\\":%d,\\\"employee_id\\\":%d,\\\"date\\\":\\\"%s\\\",\\\"time\\\":\\\"%02d:00\\\"}"
                .formatted(id("services", "Свадебный макияж"), id("employees", "Айпери"), tuesday(), hour));
    }

    @Test
    void assistantPreparesButDoesNotCreateBooking() {
        llm.script(prepare(14), FakeLlm.text("Проверьте карточку"));
        var r = ask(newClient());
        assertThat(r.status).isEqualTo(200);
        var draft = (Map<?, ?>) r.map().get("draft");
        assertThat(draft.get("startAt")).isEqualTo(at(tuesday(), 14, 0));
        assertThat(draft.get("priceFrom")).isEqualTo(3000); // цена из базы
        assertThat(sql.queryForObject("select count(*) from bookings", Integer.class)).isZero();
        assertThat(llm.requests.getLast()).contains("signature-123"); // служебные данные Gemini вернулись модели
        assertThat(llm.requests.getFirst()).contains("3000 сом").contains("ТОЛЬКО через WhatsApp");
    }

    @Test
    void assistantCannotOfferTakenTime() {
        book(newClient(), at(tuesday(), 14, 0));
        llm.script(prepare(14), FakeLlm.text("Это время занято"));
        var r = ask(newClient());
        assertThat(r.map().get("draft")).isNull();
        assertThat(llm.requests.getLast()).contains("Это время недоступно").contains("15:30");
    }

    @Test
    void assistantSurvivesBadModelAnswers() {
        llm.script(FakeLlm.toolCall("delete_everything", "{}"), FakeLlm.toolCall("get_free_time", "не json"),
                FakeLlm.toolCall("get_free_time", "{\\\"service_id\\\":999,\\\"date\\\":\\\"2030-01-01\\\"}"), FakeLlm.text("Уточните услугу"));
        assertThat(ask(newClient()).map().get("text")).isEqualTo("Уточните услугу");
        llm.script(Collections.nCopies(10, FakeLlm.toolCall("get_free_time", "{}")).toArray(String[]::new));
        assertThat(ask(newClient()).status).isEqualTo(503); // цикл остановлен
        llm.script(); // сервис AI отвечает ошибкой
        assertThat(ask(newClient()).status).isEqualTo(503);
        assertThat(book(newClient(), at(tuesday(), 14, 0)).status).isEqualTo(201); // обычная запись работает
    }

    @Test
    void assistantMessagesAreLimited() {
        var token = newClient();
        for (int i = 0; i < 5; i++) {
            llm.script(FakeLlm.text("Здравствуйте"));
            assertThat(ask(token).status).isEqualTo(200);
        }
        assertThat(ask(token).status).isEqualTo(429);
    }

    // ---------- Telegram ----------

    static void waitFor(java.util.function.BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) Thread.sleep(100);
        assertThat(condition.getAsBoolean()).isTrue();
    }

    @Test
    void telegramGetsBookingNotifications() throws Exception {
        var token = newClient();
        assertThat(call(HttpMethod.GET, "/api/telegram", token, null).map().get("linked")).isEqualTo(false);
        var url = (String) call(HttpMethod.POST, "/api/telegram/link", token, null).map().get("url");
        assertThat(url).startsWith("https://t.me/venera_test_bot?start=");
        tg.message(555, "/start " + url.substring(url.indexOf('=') + 1));
        waitFor(() -> Boolean.TRUE.equals(call(HttpMethod.GET, "/api/telegram", token, null).map().get("linked")));
        waitFor(() -> tg.sentTo(555, "Готово"));

        book(token, at(tuesday(), 14, 0));
        waitFor(() -> tg.sentTo(555, "3000 сом"));
        waitFor(() -> tg.sentTo(-100, "+996 555 123 456")); // салон видит телефон клиента

        tg.message(777, "/start чужой-код");
        waitFor(() -> tg.sentTo(777, "Ссылка устарела"));
        assertThat(call(HttpMethod.DELETE, "/api/telegram/link", token, null).status).isEqualTo(204);
        assertThat(call(HttpMethod.GET, "/api/telegram", token, null).map().get("linked")).isEqualTo(false);
    }
}
