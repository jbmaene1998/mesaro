import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { GuestLayout } from "@/components/layout/GuestLayout";
import { I18nProvider } from "@/i18n";
import { DEFAULT_API_URL } from "@/lib/constants";
import { server } from "../../setup";

function renderLayout(path = "/r/demo-restaurant") {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false }
    }
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <I18nProvider>
        <MemoryRouter initialEntries={[path]}>
          <Routes>
            <Route element={<GuestLayout />}>
              <Route path="/r/:slug" element={<div>Booking</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </I18nProvider>
    </QueryClientProvider>
  );
}

describe("GuestLayout", () => {
  it("shows the restaurant name from the API instead of a title-cased slug", async () => {
    server.use(
      http.get(`${DEFAULT_API_URL}/availability`, () =>
        HttpResponse.json({
          success: true,
          data: {
            restaurantName: "Bonita Calle Larios",
            restaurantSlug: "demo-restaurant",
            timezone: "Europe/Brussels",
            locale: "es",
            slots: []
          },
          error: null,
          timestamp: new Date().toISOString()
        })
      )
    );

    renderLayout();

    expect(await screen.findByText("Bonita Calle Larios")).toBeInTheDocument();
    expect(screen.queryByText("Demo Restaurant")).not.toBeInTheDocument();
  });
});
