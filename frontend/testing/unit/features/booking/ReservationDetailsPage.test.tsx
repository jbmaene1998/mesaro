import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it, vi, beforeEach } from "vitest";

import { ReservationDetailsPage } from "@/features/booking/ReservationDetailsPage";

const getReservationByCode = vi.fn();
const cancelReservation = vi.fn();
const changeReservation = vi.fn();

vi.mock("@/features/booking/api", () => ({
  getReservationByCode: (...args: unknown[]) => getReservationByCode(...args),
  cancelReservation: (...args: unknown[]) => cancelReservation(...args),
  changeReservation: (...args: unknown[]) => changeReservation(...args)
}));

vi.mock("@/features/booking/components/ReservationStatusCard", () => ({
  ReservationStatusCard: () => <div>Reservation status</div>
}));

vi.mock("@/i18n", () => ({
  useI18n: () => ({ locale: "en" })
}));

function renderPage(initialEntry: string | { pathname: string; search?: string; state?: unknown }) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false }
    }
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry as never]}>
        <Routes>
          <Route path="/r/:slug/reservation/:code" element={<ReservationDetailsPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

beforeEach(() => {
  getReservationByCode.mockReset();
  cancelReservation.mockReset();
  changeReservation.mockReset();
  sessionStorage.clear();
  getReservationByCode.mockResolvedValue({
    confirmationCode: "RES-1",
    partySize: 2,
    date: "2026-03-01",
    time: "12:00",
    timezone: "UTC",
    status: "CONFIRMED",
    shiftName: "Lunch",
    tableLabels: ["T1"]
  });
});

describe("ReservationDetailsPage token resolution", () => {
  it("uses navigation-state token first", async () => {
    renderPage({ pathname: "/r/test/reservation/RES-1", state: { cancelToken: "nav-token" } });

    await waitFor(() => {
      expect(getReservationByCode).toHaveBeenCalledWith("RES-1", "nav-token");
    });
  });

  it("falls back to sessionStorage token", async () => {
    sessionStorage.setItem("booking.cancelToken.RES-1", "stored-token");
    renderPage("/r/test/reservation/RES-1");

    await waitFor(() => {
      expect(getReservationByCode).toHaveBeenCalledWith("RES-1", "stored-token");
    });
  });

  it("falls back to legacy query token", async () => {
    renderPage("/r/test/reservation/RES-1?cancelToken=legacy-token");

    await waitFor(() => {
      expect(getReservationByCode).toHaveBeenCalledWith("RES-1", "legacy-token");
    });
  });

  it("changes date, time, and party size with the same token", async () => {
    const user = userEvent.setup();
    changeReservation.mockResolvedValue({
      confirmationCode: "RES-1",
      partySize: 4,
      date: "2026-03-02",
      time: "18:30:00",
      timezone: "UTC",
      status: "CONFIRMED",
      shiftName: "Dinner",
      tableLabels: ["T1"]
    });
    renderPage("/r/test/reservation/RES-1?cancelToken=legacy-token");

    await screen.findByRole("heading", { name: "Change date, time, or party size" });
    await user.clear(screen.getByLabelText("Date"));
    await user.type(screen.getByLabelText("Date"), "2026-03-02");
    await user.clear(screen.getByLabelText("Time"));
    await user.type(screen.getByLabelText("Time"), "18:30");
    await user.clear(screen.getByLabelText("Party size"));
    await user.type(screen.getByLabelText("Party size"), "4");
    await user.click(screen.getByRole("button", { name: "Save change" }));

    await waitFor(() => {
      expect(changeReservation).toHaveBeenCalledWith("RES-1", "legacy-token", {
        date: "2026-03-02",
        time: "18:30",
        partySize: 4
      });
    });
  });

  it("accepts email-style token query param", async () => {
    renderPage("/r/test/reservation/RES-1?token=email-token");

    await waitFor(() => {
      expect(getReservationByCode).toHaveBeenCalledWith("RES-1", "email-token");
    });
  });
});
