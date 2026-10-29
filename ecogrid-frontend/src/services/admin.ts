import { api } from "./api";
import type { ServiceHealthSummary } from "@/types";

export const adminService = {
  /**
   * ADMIN/OPERATOR only. Answered directly by the API Gateway (not proxied
   * to a business service) — it asks Eureka which instances are registered,
   * then pings each instance's own /actuator/health in real time. See
   * api-gateway's AdminHealthController: nothing here is faked.
   */
  async serviceHealth(): Promise<ServiceHealthSummary> {
    const { data } = await api.get<ServiceHealthSummary>("/api/admin/services/health");
    return data;
  },
};
