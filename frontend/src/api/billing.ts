import { apiClient } from './client';
import type { ApiResponse, AppError } from './types';

// ---------------------------------------------------------------------------
// Types
// ---------------------------------------------------------------------------

export type SubscriptionStatus =
  | 'TRIALING'
  | 'ACTIVE'
  | 'PAST_DUE'
  | 'CANCELED'
  | 'UNPAID'
  | 'PAUSED';

export interface BillingStatusResponse {
  status: SubscriptionStatus;
  trialEndsAt: string | null;       // ISO-8601 UTC
  stripeCustomerId: string | null;
  stripeSubscriptionId: string | null;
  accessAllowed: boolean;
  currentQuantity: number;
  activeRestaurantCount: number;
  /** When set, a cancelled subscription keeps access until this instant. */
  billingAccessUntil?: string | null;
}

export interface CheckoutSessionResponse {
  url: string;
}

export interface PortalSessionResponse {
  url: string;
}

export type VatValidationStatus = 'NONE' | 'PENDING' | 'VALID' | 'INVALID' | 'UNAVAILABLE';
export type TaxTreatment = 'SPANISH_IVA' | 'REVERSE_CHARGE' | 'OUT_OF_SCOPE';

export interface OwnerTaxProfile {
  country: string | null;
  legalName: string | null;
  addressLine: string | null;
  city: string | null;
  postalCode: string | null;
  vatNumber: string | null;
  vatValidationStatus: VatValidationStatus;
  taxTreatment: TaxTreatment;
  priceIncludesVat: boolean;
  netCents: number;
  vatCents: number;
  grossCents: number;
  reverseChargeMention: string | null;
  complete: boolean;
  requireEuVatNumber: boolean;
}

export interface OwnerTaxProfileUpdate {
  country: string;
  legalName: string;
  addressLine: string;
  city: string;
  postalCode: string;
  vatNumber?: string;
}

function unwrapResponse<T>(response: ApiResponse<T>) {
  if (response.success && response.data !== null) {
    return response.data;
  }

  const appError: AppError = {
    status: 400,
    code: response.error?.code ?? 'UNKNOWN',
    message: response.error?.message ?? response.message ?? 'Request failed',
    field: response.error?.field,
    timestamp: response.timestamp,
  };

  throw appError;
}

// ---------------------------------------------------------------------------
// API calls
// ---------------------------------------------------------------------------

export const billingApi = {
  /**
   * Returns the current billing status for the given restaurant.
   */
  getStatus: async (restaurantId: string | number): Promise<BillingStatusResponse> => {
    const res = await apiClient.get<ApiResponse<BillingStatusResponse>>(
      `/restaurants/${restaurantId}/billing/status`,
    );
    return unwrapResponse(res.data);
  },

  /**
   * Creates a Stripe Checkout Session for subscription sign-up.
   * Redirect the browser to the returned URL immediately.
   *
   * @example
   * const { url } = await billingApi.createCheckoutSession(restaurantId);
   * window.location.href = url;
   */
  createCheckoutSession: async (restaurantId: string | number): Promise<CheckoutSessionResponse> => {
    const res = await apiClient.post<ApiResponse<CheckoutSessionResponse>>(
      `/restaurants/${restaurantId}/billing/checkout-session`,
    );
    return unwrapResponse(res.data);
  },

  /**
   * Creates a Stripe Billing Portal session for self-service management.
   * Redirect the browser to the returned URL immediately.
   *
   * @example
   * const { url } = await billingApi.createPortalSession(restaurantId);
   * window.location.href = url;
   */
  createPortalSession: async (restaurantId: string | number): Promise<PortalSessionResponse> => {
    const res = await apiClient.post<ApiResponse<PortalSessionResponse>>(
      `/restaurants/${restaurantId}/billing/portal-session`,
    );
    return unwrapResponse(res.data);
  },

  /**
   * Updates Stripe subscription quantity (restaurant capacity) for the owner.
   */
  updateQuantity: async (
    restaurantId: string | number,
    quantity: number,
  ): Promise<BillingStatusResponse> => {
    const res = await apiClient.post<ApiResponse<BillingStatusResponse>>(
      `/restaurants/${restaurantId}/billing/quantity`,
      { quantity },
    );
    return unwrapResponse(res.data);
  },

  /**
   * Confirms a Stripe Checkout session after redirect (webhook fallback).
   */
  getTaxProfile: async (restaurantId: string | number): Promise<OwnerTaxProfile> => {
    const res = await apiClient.get<ApiResponse<OwnerTaxProfile>>(
      `/restaurants/${restaurantId}/billing/tax-profile`,
    );
    return unwrapResponse(res.data);
  },

  updateTaxProfile: async (
    restaurantId: string | number,
    payload: OwnerTaxProfileUpdate,
  ): Promise<OwnerTaxProfile> => {
    const res = await apiClient.put<ApiResponse<OwnerTaxProfile>>(
      `/restaurants/${restaurantId}/billing/tax-profile`,
      payload,
    );
    return unwrapResponse(res.data);
  },

  confirmCheckout: async (sessionId: string): Promise<void> => {
    const res = await apiClient.post<ApiResponse<null>>(
      `/billing/checkout/confirm`,
      null,
      { params: { session_id: sessionId } },
    );
    if (!res.data.success) {
      unwrapResponse(res.data);
    }
  },
};
