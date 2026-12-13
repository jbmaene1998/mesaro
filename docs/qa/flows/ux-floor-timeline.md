# Floor and timeline

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

`/tables` and `/timeline`.

Floor cards show the table name, seats, and a status word beside the colour dot. Deuteranopia does not remove that word. **2.1 AA** 1.4.1 passes on the floor once the word is visible, which it was before this audit.

Timeline blocks used colour as the status, with white type on blue, green, gray, and red between 2.28:1 and 3.76:1 (**2.1 AA** 1.4.3 and 1.4.1). The date field had no label. `role="grid"` contained buttons that are not grid cells (`aria-required-children`, critical, **2.1 AA** 1.3.1). The non-colour change adds the status word, labels the date, and removes the invalid grid roles. The colour change uses dark text on light tints.

The grid is wider than an iPad portrait viewport. The page already offers a grouped list on a phone. That is acceptable if the status stays textual.

Screenshots: [floor](../screenshots/floor-desktop.png), [timeline](../screenshots/timeline-desktop.png).
