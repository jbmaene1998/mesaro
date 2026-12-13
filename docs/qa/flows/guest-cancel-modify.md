# Guest Cancel Modify

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Guest cancel with code plus cancel token is implemented. Guests cannot modify or reschedule; the FAQ says that is not available yet. The confirmation screen does not always expose the cancel link.

## Evidence

BookingFlowIntegrationTest covers cancel. The Playwright spec `Guest can cancel their reservation` failed on all five browsers: after the mocked cancel, "Reservation cancelled successfully" was not visible. Modify gap is already #84. Cancel link is already #85. Not refiled.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/84
