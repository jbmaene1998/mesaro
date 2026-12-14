import { describe, expect, it } from "vitest";

import { buildSetupGuideSteps, type OnboardingGuideStatus } from "@/features/onboarding/setupGuide";

const base: OnboardingGuideStatus = {
  vatVerified: false,
  emailVerified: true,
  shiftsConfigured: true,
  tablesConfigured: false,
  bookingSurfaceSeen: false,
  testBookingRecorded: true,
  restaurantSlug: "north",
  bookingEnabled: true
};

describe("buildSetupGuideSteps", () => {
  it("follows stored account facts and keeps unconfirmed help as a placeholder", () => {
    const steps = buildSetupGuideSteps(base, "en");
    expect(steps.map((step) => step.id)).toEqual([
      "vat",
      "email",
      "shifts",
      "tables",
      "booking",
      "test-booking"
    ]);
    expect(steps.find((step) => step.id === "vat")?.complete).toBe(false);
    expect(steps.find((step) => step.id === "vat")?.help).toBe("PLACEHOLDER: content from Support");
    expect(steps.find((step) => step.id === "email")?.complete).toBe(true);
    expect(steps.find((step) => step.id === "email")?.help).toBe("PLACEHOLDER: content from Support");
    expect(steps.find((step) => step.id === "tables")?.complete).toBe(false);
    expect(steps.find((step) => step.id === "test-booking")?.linkTo).toBe("/r/north");
    expect(steps.find((step) => step.id === "booking")?.linkTo).toBe("/settings#booking-share");
  });

  it("sends the test booking to settings until online booking is on", () => {
    const steps = buildSetupGuideSteps({ ...base, bookingEnabled: false }, "nl");
    expect(steps.find((step) => step.id === "test-booking")?.linkTo).toBe("/settings");
  });
});
