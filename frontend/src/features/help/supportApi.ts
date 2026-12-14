import { apiClient } from "@/api/client";
import type { ApiResponse } from "@/api/types";

export const SUPPORT_CATEGORIES = [
  "GETTING_STARTED",
  "BOOKING",
  "RESERVATIONS",
  "BILLING",
  "PRIVACY",
  "OTHER"
] as const;

export type SupportCategory = (typeof SUPPORT_CATEGORIES)[number];

export interface SupportRequestBody {
  subject: string;
  category: SupportCategory;
  message: string;
}

export async function submitSupportRequest(body: SupportRequestBody) {
  const { data } = await apiClient.post<ApiResponse<null>>("/support", body);
  if (!data.success) {
    throw new Error(data.message ?? "Unable to send support request");
  }
}
