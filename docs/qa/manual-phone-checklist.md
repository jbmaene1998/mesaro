# Manual phone checklist (staging, later)

About 15 steps for the founder on his own phone. Do not run this until the build under test is on staging. Use a synthetic guest (`QA Guest`, `qa.guest@example.com`, `+32000000000`). Do not type a real name, email, or phone. Do not put Stripe keys in staging config.

Restaurant: the staging demo slug from the environment, not a customer.

1. On mobile data, open the marketing home page. The cookie banner is visible. Do not accept yet. The page text is readable without horizontal scrolling.
2. Decline analytics. Reload. The choice sticks.
3. Switch the site language to NL, then FR, then ES, then back to EN. Buttons and headings change. Accents in FR and ES are still visible (see #86 on the booking form, and #116 on the owner dashboard and signup, if they are not).
4. Open the public booking page `/r/<slug>` in EN.
5. Pick tomorrow, party size 2, and a lunch or dinner time. The slot list is tappable (about 44px). No console error is required for this checklist; if the browser offers one, note it.
6. Enter the synthetic guest and confirm. The confirmation screen shows the code. Leave the tab open.
7. From the confirmation, cancel with the link or button on that page (see #85 if the cancel path is missing).
8. In a second tab, sign in as the owner (`/login`). Open the dashboard and pull to refresh. The cancelled booking is not an active cover.
9. Add a manual walk-in for tonight with the same synthetic name. Seat it, then complete it.
10. Open the timeline. The first visible hour is the service (lunch or dinner), not midnight (see #96 if it is midnight).
11. Open vacations and add a closure for a date next month. On the phone, open the public page for that date. It is closed.
12. Open Settings, then Billing. Confirm the plan line is €49.99 per restaurant per month. Do not subscribe with a real card. Stop if Stripe asks for a live key.
13. Open the embed snippet page and, if a preview exists, check it in the phone width.
14. Sign out. The dashboard URL redirects to login.
15. Write the date, phone model, OS, and any step that failed into the onboarding ticket. Do not attach screenshots that show a real guest.

Physical devices were not used in the 13 December automated pass. This list is the substitute for that.
