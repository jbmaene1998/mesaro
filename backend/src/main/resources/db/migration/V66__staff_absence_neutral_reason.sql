-- Staff absence must not store health data.
-- Existing SICK rows become ABSENT (neutral). LEAVE is an additional neutral option.
-- Rows are updated before the check constraint is replaced, so no value is dropped.

UPDATE vacation
SET reason = 'ABSENT',
    updated_at = (NOW() AT TIME ZONE 'UTC')
WHERE type = 'STAFF_VACATION'
  AND reason = 'SICK';

ALTER TABLE vacation DROP CONSTRAINT vacation_reason_valid;

ALTER TABLE vacation ADD CONSTRAINT vacation_reason_valid CHECK (
    (type = 'RESTAURANT_CLOSURE' AND reason IN ('HOLIDAY', 'MAINTENANCE', 'PRIVATE', 'OTHER')) OR
    (type = 'STAFF_VACATION' AND reason IN ('VACATION', 'ABSENT', 'LEAVE', 'PERSONAL', 'OTHER'))
);

COMMENT ON COLUMN vacation.reason IS
    'Closure: HOLIDAY/MAINTENANCE/PRIVATE/OTHER, Staff absence: VACATION/ABSENT/LEAVE/PERSONAL/OTHER';
