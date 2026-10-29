import { api } from "./api";
import type { Settlement, SettlementPayload, VerifyResult, SettlementStatus, Page } from "@/types";

export const settlementService = {
  /** A party to the trade, or ADMIN/OPERATOR. */
  async settle(payload: SettlementPayload): Promise<Settlement> {
    const { data } = await api.post<Settlement>("/api/settlement", payload);
    return data;
  },

  /** ADMIN/OPERATOR only — the platform-wide settlement ledger, optionally filtered by status. */
  async list(page = 0, size = 50, status?: SettlementStatus): Promise<Page<Settlement>> {
    const { data } = await api.get<Page<Settlement>>("/api/settlement", { params: { page, size, status } });
    return data;
  },

  async getById(id: string | number): Promise<Settlement> {
    const { data } = await api.get<Settlement>(`/api/settlement/${id}`);
    return data;
  },

  async getByTradeId(tradeId: string | number): Promise<Settlement | null> {
    try {
      const { data } = await api.get<Settlement>(`/api/settlement/trade/${tradeId}`);
      return data;
    } catch {
      return null;
    }
  },

  async verify(id: string | number): Promise<VerifyResult> {
    const { data } = await api.get<VerifyResult>(`/api/settlement/${id}/verify`);
    return data;
  },

  /** ADMIN/OPERATOR only — retry a non-SETTLED settlement. */
  async retry(id: string | number): Promise<Settlement> {
    const { data } = await api.patch<Settlement>(`/api/settlement/${id}/retry`);
    return data;
  },
};
