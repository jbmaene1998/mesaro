import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it, vi } from "vitest";

import { RegisterPage } from "@/features/auth/RegisterPage";

const register = vi.fn();

vi.mock("@/hooks/use-auth", () => ({
  useAuth: () => ({
    isAuthenticated: false,
    restaurants: [],
    register
  })
}));

vi.mock("@/i18n", () => ({
  useI18n: () => ({
    locale: "en",
    t: (key: string) =>
      ({
        "register.title": "Create your account",
        "register.subtitle": "Create your owner account first.",
        "register.yourName": "Your name",
        "register.ownerNamePlaceholder": "Alex",
        "register.workEmail": "Work email",
        "register.workEmailPlaceholder": "you@example.com",
        "register.password": "Password",
        "register.minimumEightCharacters": "Minimum 8 characters",
        "register.phoneOptional": "Phone",
        "register.phonePlaceholder": "+32",
        "register.acceptPrefix": "I accept the",
        "register.termsLink": "terms",
        "register.acceptAnd": "and",
        "register.privacyLink": "privacy policy",
        "register.termsRequired": "Accept the terms and privacy policy to create an account.",
        "register.createAccount": "Create account",
        "register.creatingAccount": "Creating account...",
        "register.alreadyInvited": "Already invited?",
        "register.logInHere": "Log in here",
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

describe("RegisterPage terms acceptance", () => {
  it("requires an unchecked terms checkbox and links the legal pages", async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <RegisterPage />
      </MemoryRouter>
    );

    const checkbox = screen.getByRole("checkbox");
    expect(checkbox).not.toBeChecked();
    expect(screen.getByRole("button", { name: "Create account" })).toBeDisabled();
    expect(screen.getByRole("link", { name: "terms" })).toHaveAttribute("href", "/terms");
    expect(screen.getByRole("link", { name: "privacy policy" })).toHaveAttribute("href", "/privacy");
    expect(screen.getByRole("link", { name: "DPA" })).toHaveAttribute("href", "/dpa");
    expect(screen.getByRole("link", { name: "Legal notice" })).toHaveAttribute("href", "/legal");

    await user.type(screen.getByLabelText("Your name"), "Alex Example");
    await user.type(screen.getByLabelText("Work email"), "owner@example.com");
    await user.type(screen.getByLabelText("Password"), "secret123");
    await user.click(screen.getByRole("button", { name: "Create account" }));
    expect(register).not.toHaveBeenCalled();

    await user.click(checkbox);
    await user.click(screen.getByRole("button", { name: "Create account" }));
    expect(register).toHaveBeenCalledWith(expect.objectContaining({ acceptedTerms: true, email: "owner@example.com" }));
  });
});
