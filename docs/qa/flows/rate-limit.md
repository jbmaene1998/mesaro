# Rate Limit

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Holds, auth, and other groups have token buckets. HTTP 429 is produced when the limiter is on. The test profile and CI set it off because one JVM shares the bucket across the suite.

## Evidence

RateLimitFilterTest (5), RateLimiterTest (7), TokenBucketTest (5), RateLimitPropertiesValidationTest (3).

## Linked issues

None
