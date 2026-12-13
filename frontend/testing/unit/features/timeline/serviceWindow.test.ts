import { describe, expect, it } from "vitest";

import { earliestServiceStartMinutes, scrollLeftForServiceStart } from "@/features/timeline/serviceWindow";

describe("timeline service window", () => {
  it("opens at the earliest shift, not midnight", () => {
    expect(
      earliestServiceStartMinutes([
        { startTime: "18:00" },
        { startTime: "11:30:00" }
      ])
    ).toBe(11 * 60 + 30);
  });

  it("returns null when there is no service window", () => {
    expect(earliestServiceStartMinutes([])).toBeNull();
  });

  it("scrolls the grid to that start", () => {
    const left = scrollLeftForServiceStart(11 * 60 + 30, 30, 56, 168);
    expect(left).toBeGreaterThan(0);
    expect(scrollLeftForServiceStart(0, 30, 56, 168)).toBe(144);
  });
});
