-- У каждого мастера своя цена. price_to пустой значит «от ... сом»
ALTER TABLE employee_services ADD COLUMN price_from INT CHECK (price_from >= 0);
ALTER TABLE employee_services ADD COLUMN price_to INT CHECK (price_to >= price_from);
UPDATE employee_services es SET price_from = s.price_from, price_to = s.price_to FROM services s WHERE s.id = es.service_id;
ALTER TABLE employee_services ALTER COLUMN price_from SET NOT NULL;
ALTER TABLE services DROP COLUMN price_from, DROP COLUMN price_to;

ALTER TABLE employees ALTER COLUMN experience_years DROP NOT NULL, ALTER COLUMN experience_years DROP DEFAULT;
-- Мастер без расписания: записывается только по договорённости через администратора
ALTER TABLE employees ADD COLUMN by_request BOOLEAN NOT NULL DEFAULT FALSE;

-- Можно ли записаться раньше начала рабочего дня за доплату
ALTER TABLE service_categories ADD COLUMN early_booking BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE booking_items ALTER COLUMN price_to DROP NOT NULL;
-- Доплата за раннее время, уже входит в price_from и price_to
ALTER TABLE booking_items ADD COLUMN surcharge INT NOT NULL DEFAULT 0 CHECK (surcharge >= 0);
