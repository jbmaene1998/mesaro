import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it } from "vitest";

import { AnalyticsConsentBanner } from "@/components/analytics/AnalyticsConsentBanner";
import { I18nProvider } from "@/i18n";
import { trackEvent, ANALYTICS_EVENTS } from "@/lib/analytics";

describe("AnalyticsConsentBanner", () => {
  beforeEach(() => {
    localStorage.removeItem("mesaro.analyticsConsent");
    window.dataLayer = [];
  });

  it("offers reject and accept with the same prominence and no pre-ticked choice", async () => {
    const user = userEvent.setup();
    render(
      <I18nProvider>
        <MemoryRouter>
          <AnalyticsConsentBanner />
        </MemoryRouter>
      </I18nProvider>
    );

    expect(screen.queryByRole("checkbox")).not.toBeInTheDocument();
    const reject = screen.getByRole("button", { name: "Reject" });
    const accept = screen.getByRole("button", { name: "Accept" });
    expect(reject.className).toBe(accept.className);
    expect(screen.getByRole("link", { name: "Cookie notice" })).toHaveAttribute("href", "/cookies");
    expect(trackEvent(ANALYTICS_EVENTS.PAGE_VIEW, { page: "home" })).toBe(false);

    await user.click(reject);
    expect(localStorage.getItem("mesaro.analyticsConsent")).toBe("denied");
    expect(trackEvent(ANALYTICS_EVENTS.PAGE_VIEW, { page: "home" })).toBe(false);
  });
});
