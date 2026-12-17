-- ТЕСТОВЫЕ данные: мастера, цены и аккаунты придуманы. Заменить данными салона.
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

INSERT INTO service_categories (name) VALUES ('Макияж'), ('Причёски и укладки');

INSERT INTO services (category_id, name, description, price_from, price_to, duration_min)
SELECT c.id, t.name, t.descr, t.p1, t.p2, t.dur
FROM (VALUES ('Макияж', 'Дневной макияж', 'Лёгкий макияж на каждый день', 1500, 1500, 60),
             ('Макияж', 'Вечерний макияж', 'Выразительный макияж для праздника', 2000, 2500, 75),
             ('Макияж', 'Свадебный макияж', 'Стойкий макияж для невесты', 3000, 3000, 90),
             ('Причёски и укладки', 'Укладка', 'Укладка феном или плойкой', 1000, 1500, 45),
             ('Причёски и укладки', 'Вечерняя причёска', 'Причёска для торжества', 2000, 2500, 90)
     ) AS t(cat, name, descr, p1, p2, dur)
JOIN service_categories c ON c.name = t.cat;

INSERT INTO employee_services
SELECT e.id, s.id FROM employees e JOIN services s ON TRUE JOIN service_categories c ON c.id = s.category_id
WHERE (e.name = 'Айпери' AND c.name = 'Макияж') OR (e.name = 'Мээрим' AND c.name = 'Причёски и укладки');

-- Вторник - воскресенье, 10:00-19:00, перерыв 13:00-14:00
INSERT INTO work_schedules (employee_id, weekday, start_time, end_time, break_start, break_end)
SELECT e.id, d, '10:00', '19:00', '13:00', '14:00' FROM employees e, generate_series(2, 7) d;
