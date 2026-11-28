import { Badge } from "./Badge";
import type { TradeStatus, ListingStatus, SettlementStatus, GridNodeStatus, ProsumerStatus, Role } from "@/types";

const TRADE_STYLES: Record<TradeStatus, { label: string; variant: "neutral" | "emerald" | "cyan" | "amber" | "rose" }> = {
  MATCHED: { label: "Matched", variant: "cyan" },
  TRANSFER: { label: "Transfer", variant: "amber" },
  SETTLING: { label: "Settling", variant: "amber" },
  SETTLED: { label: "Settled", variant: "emerald" },
  CANCELLED: { label: "Cancelled", variant: "rose" },
};

const LISTING_STYLES: Record<ListingStatus, { label: string; variant: "neutral" | "emerald" | "cyan" | "amber" | "rose" }> = {
  ACTIVE: { label: "Active", variant: "emerald" },
  PARTIALLY_FILLED: { label: "Partially filled", variant: "amber" },
  FILLED: { label: "Filled", variant: "neutral" },
  CANCELLED: { label: "Cancelled", variant: "rose" },
};

const SETTLEMENT_STYLES: Record<SettlementStatus, { label: string; variant: "neutral" | "emerald" | "cyan" | "amber" | "rose" }> = {
  PENDING: { label: "Pending", variant: "amber" },
  PROCESSING: { label: "Syncing", variant: "amber" },
  SETTLED: { label: "Settled", variant: "emerald" },
  FAILED: { label: "Failed", variant: "rose" },
};

export function TradeStatusBadge({ status }: { status: TradeStatus }) {
  const s = TRADE_STYLES[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

export function ListingStatusBadge({ status }: { status: ListingStatus }) {
  const s = LISTING_STYLES[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

export function SettlementStatusBadge({ status }: { status: SettlementStatus }) {
  const s = SETTLEMENT_STYLES[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

const GRID_NODE_STYLES: Record<GridNodeStatus, { label: string; variant: "neutral" | "emerald" | "cyan" | "amber" | "rose" }> = {
  ONLINE: { label: "Online", variant: "emerald" },
  WARNING: { label: "Warning", variant: "amber" },
  OFFLINE: { label: "Offline", variant: "rose" },
};

export function GridNodeStatusBadge({ status }: { status: GridNodeStatus }) {
  const s = GRID_NODE_STYLES[status];
  return (
    <Badge variant={s.variant} className="gap-1.5">
      <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
      {s.label}
    </Badge>
  );
}

const PROSUMER_STATUS_STYLES: Record<ProsumerStatus, { label: string; variant: "neutral" | "emerald" | "cyan" | "amber" | "rose" }> = {
  ACTIVE: { label: "Active", variant: "emerald" },
  SUSPENDED: { label: "Suspended", variant: "amber" },
  DEACTIVATED: { label: "Deactivated", variant: "rose" },
};

export function ProsumerStatusBadge({ status }: { status: ProsumerStatus }) {
  const s = PROSUMER_STATUS_STYLES[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

const ROLE_STYLES: Record<Role, { variant: "neutral" | "emerald" | "cyan" | "amber" | "rose" }> = {
  ADMIN: { variant: "cyan" },
  PROSUMER: { variant: "emerald" },
  BUYER: { variant: "amber" },
  OPERATOR: { variant: "neutral" },
};

export function RoleBadge({ role }: { role: Role }) {
  return <Badge variant={ROLE_STYLES[role].variant}>{role}</Badge>;
}
