#!/usr/bin/env bash
# 50 клиентов одновременно записываются к одному мастеру на одно время.
# Нужна база с тестовыми данными. Подключение: PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE.
set -euo pipefail
N=${1:-50}; LOG=$(mktemp); START="2030-01-05 14:00+06"
attempt() {
  psql -X -q -v ON_ERROR_STOP=1 2>&1 <<SQL || true
BEGIN;
SELECT pg_sleep(GREATEST(0, $GO - extract(epoch FROM clock_timestamp()))) \g /dev/null
WITH b AS (INSERT INTO bookings (customer_id, request_key, comment)
           SELECT min(id), gen_random_uuid(), 'race-test' FROM customers RETURNING id)
INSERT INTO booking_items (booking_id, service_id, employee_id, start_at, end_at, price_from, price_to)
SELECT b.id, s.id, es.employee_id, '$START', '$START'::timestamptz + interval '90 min', s.price_from, s.price_to
FROM b, services s JOIN employee_services es ON es.service_id = s.id WHERE s.name = 'Свадебный макияж';
COMMIT;
SQL
}
export -f attempt; export START; export GO=$(( $(date +%s) + 3 ))  # общий момент старта
seq "$N" | xargs -P "$N" -I{} bash -c attempt > "$LOG"
created=$(psql -XAt -c "SELECT count(*) FROM bookings WHERE comment = 'race-test'")
rejected=$(grep -cE 'no_double_booking|deadlock detected' "$LOG" || true)
psql -Xq -c "DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE comment='race-test')" \
         -c "DELETE FROM bookings WHERE comment='race-test'"
echo "Запросов: $N, создано записей: $created, отклонено: $rejected"
[ "$created" = 1 ] && [ "$rejected" = $((N - 1)) ] && echo "ТЕСТ ПРОЙДЕН" || { echo "ТЕСТ НЕ ПРОЙДЕН"; sort "$LOG" | uniq -c | head; exit 1; }
