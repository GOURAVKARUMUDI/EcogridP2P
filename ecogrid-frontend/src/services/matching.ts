import { api } from "./api";
import type {
  Listing,
  CreateListingPayload,
  Trade,
  MatchPayload,
  TradeStatus,
  EnergyRecommendationRequest,
  EnergyRecommendationResponse,
  ExecuteRecommendationRequest,
  ExecuteRecommendationResponse,
} from "@/types";

export const matchingService = {
  /** PROSUMER (own sellerId) or ADMIN. */
  async createListing(payload: CreateListingPayload): Promise<Listing> {
    const { data } = await api.post<Listing>("/api/matching/list", payload);
    return data;
  },

  /** Open listings (ACTIVE and PARTIALLY_FILLED), cheapest first. */
  async listings(): Promise<Listing[]> {
    const { data } = await api.get<Listing[]>("/api/matching/listings");
    return data;
  },

  /** Every listing a seller published, any status (own sellerId, or ADMIN/OPERATOR). */
  async sellerListings(sellerId: string | number): Promise<Listing[]> {
    const { data } = await api.get<Listing[]>("/api/matching/listings", { params: { sellerId } });
    return data;
  },

  /** Owner or ADMIN/OPERATOR. Trades already matched keep their original price. */
  async updateListingPrice(id: string | number, pricePerUnit: number): Promise<Listing> {
    const { data } = await api.put<Listing>(`/api/matching/listings/${id}`, { pricePerUnit });
    return data;
  },

  /** Owner or ADMIN/OPERATOR. Withdraws the unsold remainder (soft delete). */
  async cancelListing(id: string | number): Promise<void> {
    await api.delete(`/api/matching/listings/${id}`);
  },

  /**
   * BUYER/PROSUMER (own buyerId) or ADMIN. The idempotency key makes a retried
   * submit (double click, network retry) return the same trade instead of a second one.
   */
  async match(payload: MatchPayload, idempotencyKey: string = crypto.randomUUID()): Promise<Trade> {
    const { data } = await api.post<Trade>("/api/matching/match", payload, {
      headers: { "Idempotency-Key": idempotencyKey },
    });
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

  /** EcoGrid Smart Energy Optimizer: deterministic multi-seller recommendation. */
  async recommendEnergy(payload: EnergyRecommendationRequest): Promise<EnergyRecommendationResponse> {
    const { data } = await api.post<EnergyRecommendationResponse>("/api/matching/recommendations/energy", payload);
    return data;
  },

  /** Atomically execute a recommended multi-seller allocation plan with idempotency protection. */
  async executeRecommendation(
    payload: ExecuteRecommendationRequest,
    idempotencyKey: string = crypto.randomUUID(),
  ): Promise<ExecuteRecommendationResponse> {
    const { data } = await api.post<ExecuteRecommendationResponse>("/api/matching/recommendations/execute", payload, {
      headers: { "Idempotency-Key": idempotencyKey },
    });
    return data;
  },
};
