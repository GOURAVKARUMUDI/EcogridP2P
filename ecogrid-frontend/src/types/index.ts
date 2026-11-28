// Mirrors the DTOs exposed by each backend microservice through the API
// Gateway. Kept as plain types (not generated) so the contract is easy to
// read alongside docs/api-specification.md during a viva.

export type Role = "ADMIN" | "PROSUMER" | "BUYER" | "OPERATOR";
export type ProsumerStatus = "ACTIVE" | "SUSPENDED" | "DEACTIVATED";

/** Roles a person can self-register as. ADMIN/OPERATOR are provisioned by an existing ADMIN. */
export const SELF_REGISTERABLE_ROLES: Role[] = ["PROSUMER", "BUYER"];

export interface Prosumer {
  prosumerId: string | number;
  name: string;
  email: string;
  gridNodeId: string;
  role: Role;
  status: ProsumerStatus;
  createdAt: string;
  updatedAt: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresAt: string;
  prosumer: Prosumer;
}

export interface RegisterPayload {
  name: string;
  email: string;
  password: string;
  gridNodeId: string;
  accountType: Role;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface UpdateProsumerPayload {
  name: string;
  gridNodeId: string;
}

export interface UpdateStatusPayload {
  status: ProsumerStatus;
}

export type CreateUserPayload = RegisterPayload;

export type AuditEventType =
  | "LOGIN_SUCCESS"
  | "LOGIN_FAILURE"
  | "REGISTER"
  | "USER_ACTIVATED"
  | "USER_DEACTIVATED"
  | "USER_CREATED_BY_ADMIN"
  | "USER_DELETED_BY_ADMIN"
  | "USER_UPDATED";

export interface AuditLog {
  auditId: string | number;
  eventType: AuditEventType;
  actorEmail: string | null;
  actorProsumerId: string | number | null;
  targetType: string | null;
  targetId: string | null;
  details: string | null;
  createdAt: string;
}

export interface TelemetryReading {
  readingId: string | number;
  prosumerId: string | number;
  energyGenerated: number;
  energyConsumed: number;
  netSurplus: number;
  recordedAt: string;
}

export interface TelemetrySubmitPayload {
  prosumerId: string | number;
  energyGenerated: number;
  energyConsumed: number;
}

export type ListingStatus = "ACTIVE" | "PARTIALLY_FILLED" | "FILLED" | "CANCELLED";

export interface Listing {
  listingId: string | number;
  sellerId: string | number;
  energyAmount: number;
  availableAmount: number;
  pricePerUnit: number;
  status: ListingStatus;
  createdAt: string;
}

export interface CreateListingPayload {
  sellerId: string | number;
  energyAmount: number;
  pricePerUnit: number;
}

export type TradeStatus = "MATCHED" | "TRANSFER" | "SETTLING" | "SETTLED" | "CANCELLED";

export interface Trade {
  tradeId: string | number;
  listingId: string | number;
  sellerId: string | number;
  buyerId: string | number;
  energyAmount: number;
  clearingPrice: number;
  tradeStatus: TradeStatus;
  createdAt: string;
  updatedAt: string;
}

export interface MatchPayload {
  buyerId: string | number;
  energyAmount: number;
  maxPrice: number;
}

export type RecommendationStrategy = "LOWEST_COST" | "BEST_AVAILABILITY" | "BALANCED";

export interface EnergyRecommendationRequest {
  buyerId: string | number;
  energyAmount: number;
  maxPricePerUnit?: number;
  maxTotalBudget?: number;
  strategy: RecommendationStrategy;
}

export interface RecommendedAllocation {
  listingId: string;
  sellerId: string;
  allocatedEnergy: number;
  availableEnergyAtQuote: number;
  pricePerUnit: number;
  estimatedCost: number;
  listingCreatedAt: string;
  selectionScore: number;
  reason: string;
}

export interface EnergyRecommendationResponse {
  recommendationId: string;
  generatedAt: string;
  strategy: RecommendationStrategy;
  requestedEnergy: number;
  recommendedEnergy: number;
  unfulfilledEnergy: number;
  fulfillmentPercentage: number;
  estimatedTotalCost: number;
  weightedAveragePrice: number;
  currency: string;
  fullyFulfilled: boolean;
  allocations: RecommendedAllocation[];
  explanations: string[];
  warnings: string[];
}

export interface ExecuteRecommendationItem {
  listingId: string;
  energyAmount: number;
  expectedPricePerUnit: number;
}

export interface ExecuteRecommendationRequest {
  buyerId: string | number;
  maxTotalBudget?: number;
  items: ExecuteRecommendationItem[];
}

export interface ExecuteRecommendationResponse {
  executionCount: number;
  totalMatchedEnergy: number;
  totalEstimatedCost: number;
  currency: string;
  trades: Trade[];
}

export type SettlementStatus = "PENDING" | "PROCESSING" | "SETTLED" | "FAILED";

export interface Settlement {
  settlementId: string | number;
  tradeId: string | number;
  transferAmount: number;
  settlementStatus: SettlementStatus;
  transactionHash: string;
  completedAt: string;
}

export interface SettlementPayload {
  tradeId: string | number;
}

export interface VerifyResult {
  settlementId: string | number;
  verified: boolean;
  storedHash: string;
  recomputedHash: string;
}

export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

/** Live per-instance health as reported by the Gateway's Eureka + actuator probe (ADMIN/OPERATOR only). */
export interface ServiceHealthEntry {
  serviceName: string;
  instanceId: string;
  uri: string;
  status: "UP" | "DOWN";
  responseTimeMs: number;
  checkedAt: string;
}

export interface ServiceHealthSummary {
  checkedAt: string;
  upCount: number;
  downCount: number;
  services: ServiceHealthEntry[];
}

/** Derived (not a separate backend entity) grid-node status used across the Admin/Operator consoles. */
export type GridNodeStatus = "ONLINE" | "WARNING" | "OFFLINE";

export interface GridNodeSummary {
  gridNodeId: string;
  ownerProsumerId: string | number;
  ownerName: string;
  ownerRole: Role;
  ownerStatus: ProsumerStatus;
  status: GridNodeStatus;
  lastReadingAt: string | null;
  lastGenerated: number | null;
  lastConsumed: number | null;
}

/** Simulated wallet — demo INR balance, no real payment account. */
export interface Wallet {
  walletId: string;
  ownerId: string;
  balance: number;
  currency: string;
  simulated: boolean;
  updatedAt: string;
}

export type WalletTransactionType = "DEPOSIT" | "DEBIT" | "CREDIT";

export interface WalletTransaction {
  transactionId: string;
  type: WalletTransactionType;
  amount: number;
  balanceAfter: number;
  tradeId: string | null;
  settlementId: string | null;
  description: string | null;
  createdAt: string;
}
