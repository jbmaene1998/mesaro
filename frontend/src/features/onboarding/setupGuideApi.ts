import { apiClient } from "@/api/client";
import type { ApiResponse } from "@/api/types";

import type { OnboardingGuideStatus } from "@/features/onboarding/setupGuide";

export async function getOnboardingGuide(restaurantId: string): Promise<OnboardingGuideStatus> {
  const { data } = await apiClient.get<ApiResponse<OnboardingGuideStatus>>(
    `/restaurants/${restaurantId}/onboarding-guide`
  );
  if (!data.success || data.data == null) {
    throw new Error(data.message ?? "Unable to load setup guide");
  }
  return data.data;
}
