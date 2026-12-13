# Marketing landing

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

`/`.

The header wordmark (`alt="Mesaro"`) sits on cream at a readable size. Hero type is cream on a darkened photo. Axe reported 0 violations because it does not reliably score text on gradients and images.

Manual contrast: active nav “Home” is terracotta at 14px on cream, 3.82:1 (**2.1 AA** 1.4.3). “Start now” is white on a terracotta gradient, and the lighter gradient stop is only 3.08:1 against cream, so the label fails 4.5:1. Eyebrows are 11.5px terracotta. Large display prices at 48px may stay terracotta (3.82:1 passes the large-text threshold).

No skip link before the fix (**2.1 AA** 2.4.1). Keyboard order is logo, nav, language, log in, start. Reduced motion stops the CSS animations that were sampled. 320px reflow did not add a document scrollbar.

The colour-usage change moves small text and buttons to dark green and cream. Terracotta stays on the mark, icons, and large display type. The three hex values are unchanged.

Screenshot: [landing](../screenshots/landing-desktop.png).
