import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it, vi } from "vitest";

import { ConfirmReservationPage } from "@/features/booking/ConfirmReservationPage";

vi.mock("@/features/booking/api", () => ({
  getRestaurantBySlug: vi.fn().mockResolvedValue({ name: "Demo Bistro" }),
  confirmHold: vi.fn()
}));

vi.mock("@/features/booking/hooks/useHoldTimer", () => ({
  useHoldTimer: () => ({ isExpired: false, isWarning: false, formattedTime: "02:00" })
}));

vi.mock("@/i18n", () => ({
  useI18n: () => ({
    locale: "en",
    t: (key: string) =>
      ({
        "marketing.legalNav": "Legal",
        "marketing.privacy": "Privacy",
        "marketing.terms": "Terms",
        "marketing.dpa": "DPA",
        "marketing.cookies": "Cookies",
        "marketing.legalNotice": "Legal notice"
      })[key] ?? key
  })
}));

vi.mock("@/lib/toast", () => ({
  showApiError: vi.fn()
}));

describe("ConfirmReservationPage", () => {
  it("shows the privacy notice next to submit", async () => {
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={["/r/demo/confirm/hold-1"]}>
          <Routes>
            <Route path="/r/:slug/confirm/:holdToken" element={<ConfirmReservationPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    );

    const privacy = await screen.findByRole("link", { name: "Privacy notice" });
    expect(privacy).toHaveAttribute("href", "/privacy");
    expect(screen.getByRole("button", { name: "Confirm Reservation" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Legal notice" })).toHaveAttribute("href", "/legal");
  });
});
