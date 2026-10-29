import { api } from "./api";
import type { Listing, CreateListingPayload, Trade, MatchPayload, TradeStatus } from "@/types";

export const matchingService = {
  /** PROSUMER (own sellerId) or ADMIN. */
  async createListing(payload: CreateListingPayload): Promise<Listing> {
    const { data } = await api.post<Listing>("/api/matching/list", payload);
    return data;
  },

  async listings(): Promise<Listing[]> {
    const { data } = await api.get<Listing[]>("/api/matching/listings");
    return data;
  },

  /** BUYER/PROSUMER (own buyerId) or ADMIN. */
  async match(payload: MatchPayload): Promise<Trade> {
    const { data } = await api.post<Trade>("/api/matching/match", payload);
    return data;
  },

  /**
   * `mine: true` restricts to the caller's own trades (as buyer or seller) —
   * used by Prosumer/Buyer dashboards. ADMIN/OPERATOR consoles omit it for
   * platform-wide visibility.
   */
  async trades(options?: { status?: TradeStatus; mine?: boolean }): Promise<Trade[]> {
    const { data } = await api.get<Trade[]>("/api/matching/trades", {
      params: { status: options?.status, mine: options?.mine ?? false },
    });
    return data;
  },

  async tradeById(id: string | number): Promise<Trade> {
    const { data } = await api.get<Trade>(`/api/matching/trades/${id}`);
    return data;
  },

  /** A party to the trade, or ADMIN/OPERATOR. */
  async updateTradeStatus(id: string | number, tradeStatus: TradeStatus): Promise<Trade> {
    const { data } = await api.patch<Trade>(`/api/matching/trades/${id}/status`, { tradeStatus });
    return data;
  },
};
