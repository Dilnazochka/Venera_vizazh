-- Данные для автотестов. Не зависят от настоящего прайса салона.
CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO users (email, password_hash, role)
SELECT e, crypt('demo12345', gen_salt('bf', 10)), r
FROM (VALUES ('admin@demo.test', 'ADMIN'), ('aiperi@demo.test', 'MASTER'),
             ('meerim@demo.test', 'MASTER'), ('client@demo.test', 'CLIENT')) AS t(e, r);

INSERT INTO customers (user_id, name, phone)
SELECT id, 'Тестовый клиент', '+996 000 000 000' FROM users WHERE email = 'client@demo.test';

INSERT INTO employees (user_id, name, specialization, experience_years)
SELECT u.id, t.name, t.spec, t.years
FROM (VALUES ('aiperi@demo.test', 'Айпери', 'Визажист', 5),
             ('meerim@demo.test', 'Мээрим', 'Парикмахер-стилист', 7)) AS t(email, name, spec, years)
JOIN users u ON u.email = t.email;

INSERT INTO service_categories (name, early_booking) VALUES ('Макияж', TRUE), ('Причёски и укладки', FALSE);

INSERT INTO services (category_id, name, description, duration_min)
SELECT c.id, t.name, '', t.dur
FROM (VALUES ('Макияж', 'Свадебный макияж', 90), ('Причёски и укладки', 'Укладка', 45)) AS t(cat, name, dur)
JOIN service_categories c ON c.name = t.cat;

INSERT INTO employee_services (employee_id, service_id, price_from, price_to)
SELECT e.id, s.id, p.price_from, p.price_to
FROM (VALUES ('Айпери', 'Свадебный макияж', 3000, 3000), ('Мээрим', 'Укладка', 1000, NULL)) AS p(master, service, price_from, price_to)
JOIN employees e ON e.name = p.master JOIN services s ON s.name = p.service;

INSERT INTO employees (name, specialization, by_request) VALUES ('Венера', 'Топ-мастер', TRUE);
INSERT INTO employee_services SELECT e.id, s.id, 5000, 5000 FROM employees e, services s WHERE e.name = 'Венера' AND s.name = 'Свадебный макияж';

-- Вторник - воскресенье, 10:00-19:00, перерыв 13:00-14:00
INSERT INTO work_schedules (employee_id, weekday, start_time, end_time, break_start, break_end)
SELECT e.id, d, '10:00', '19:00', '13:00', '14:00' FROM employees e, generate_series(2, 7) d;
