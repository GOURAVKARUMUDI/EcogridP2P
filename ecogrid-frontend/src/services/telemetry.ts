import { api } from "./api";
import type { TelemetryReading, TelemetrySubmitPayload, Page } from "@/types";

export const telemetryService = {
  /** Own prosumerId, or ADMIN/OPERATOR on behalf of any node. */
  async submit(payload: TelemetrySubmitPayload): Promise<TelemetryReading> {
    const { data } = await api.post<TelemetryReading>("/api/telemetry", payload);
    return data;
  },

  /** Owner, ADMIN, or OPERATOR. */
  async history(prosumerId: string | number, page = 0, size = 50): Promise<Page<TelemetryReading>> {
    const { data } = await api.get<Page<TelemetryReading>>(`/api/telemetry/${prosumerId}`, {
      params: { page, size },
    });
    return data;
  },

  /** Owner, ADMIN, or OPERATOR. */
  async latest(prosumerId: string | number): Promise<TelemetryReading | null> {
    try {
      const { data } = await api.get<TelemetryReading>(`/api/telemetry/${prosumerId}/latest`);
      return data;
    } catch {
      return null;
    }
  },

  /** ADMIN/OPERATOR only — platform-wide live telemetry feed. */
  async allReadings(page = 0, size = 100): Promise<Page<TelemetryReading>> {
    const { data } = await api.get<Page<TelemetryReading>>("/api/telemetry", { params: { page, size } });
    return data;
  },
};
