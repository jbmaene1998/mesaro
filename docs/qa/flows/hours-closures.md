# Hours Closures

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Shifts carry start, end, last reservation, and max covers. Closures remove dates from guest availability. Overnight shifts are modelled (`Shift.isOvernight`). DST gap behaviour is in the DST flow.

## Evidence

VacationControllerTest, VacationServiceTest, ShiftCapacityServiceTest on the failsafe/surefire run.

## Linked issues

None
