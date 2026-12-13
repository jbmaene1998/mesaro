import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { SupportForm } from "@/features/help/SupportForm";
import { I18nProvider } from "@/i18n";
import { DEFAULT_API_URL } from "@/lib/constants";
import { setRestaurantId } from "@/stores/restaurant-session";
import { server } from "../../setup";

function renderForm() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } }
  });
  setRestaurantId("15");
  render(
    <QueryClientProvider client={queryClient}>
      <I18nProvider>
        <MemoryRouter>
          <SupportForm />
        </MemoryRouter>
      </I18nProvider>
    </QueryClientProvider>
  );
}

describe("SupportForm", () => {
  it("sends subject, category and message only, then confirms", async () => {
    const user = userEvent.setup();
    let body: Record<string, unknown> | null = null;
    let restaurantHeader: string | null = null;
    server.use(
      http.post(`${DEFAULT_API_URL}/support`, async ({ request }) => {
        body = (await request.json()) as Record<string, unknown>;
        restaurantHeader = request.headers.get("X-Restaurant-Id");
        return HttpResponse.json({ success: true, data: null, error: null, timestamp: new Date().toISOString() });
      })
    );
    renderForm();
    await user.type(screen.getByLabelText("Subject"), "Widget blank");
    await user.selectOptions(screen.getByLabelText("Category"), "BOOKING");
    await user.type(screen.getByLabelText("Message"), "The iframe stays blank.");
    await user.click(screen.getByRole("button", { name: "Send" }));

    expect(await screen.findByRole("status")).toHaveTextContent(/restaurant id and the app version/i);
    expect(body).toEqual({
      subject: "Widget blank",
      category: "BOOKING",
      message: "The iframe stays blank."
    });
    expect(restaurantHeader).toBe("15");
    expect(JSON.stringify(body)).not.toMatch(/guest/i);
  });

  it("shows the rate-limit error", async () => {
    const user = userEvent.setup();
    server.use(
      http.post(`${DEFAULT_API_URL}/support`, () =>
        HttpResponse.json(
          { success: false, error: { code: "RATE_LIMITED", message: "Too many requests, please wait" } },
          { status: 429 }
        )
      )
    );
    renderForm();
    await user.type(screen.getByLabelText("Subject"), "Again");
    await user.selectOptions(screen.getByLabelText("Category"), "OTHER");
    await user.type(screen.getByLabelText("Message"), "Hello");
    await user.click(screen.getByRole("button", { name: "Send" }));
    expect(await screen.findByRole("alert")).toHaveTextContent(/too many requests/i);
  });
});
