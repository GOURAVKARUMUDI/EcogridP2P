import { useEffect, useMemo, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { motion } from "framer-motion";
import { Check, Truck, ShieldCheck, Ban, ShoppingCart } from "lucide-react";
import { toast } from "sonner";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { TradeStatusBadge } from "@/components/ui/StatusBadge";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { cn } from "@/utils/cn";
import { formatEnergy, formatPricePerUnit, formatCurrency } from "@/utils/format";
import type { Trade, TradeStatus } from "@/types";
import type { NormalizedApiError } from "@/services/api";

const STEPS: { status: TradeStatus; label: string; icon: typeof Check }[] = [
  { status: "MATCHED", label: "Matched", icon: Check },
  { status: "TRANSFER", label: "Transfer", icon: Truck },
  { status: "SETTLED", label: "Settled", icon: ShieldCheck },
];

export default function BuyerTradesPage() {
  const { prosumer } = useAuth();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const tradesQuery = useApiQuery(() => matchingService.trades({ mine: true }), []);
  const [selectedId, setSelectedId] = useState<string | number | null>(null);
  const [updatingStatus, setUpdatingStatus] = useState<TradeStatus | null>(null);

  const trades = useMemo(() => {
    const data = tradesQuery.data ?? [];
    return [...data].sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime());
  }, [tradesQuery.data]);

  useEffect(() => {
    const fromQuery = searchParams.get("tradeId");
    if (fromQuery) {
      setSelectedId(fromQuery);
    } else if (!selectedId && trades.length > 0) {
      setSelectedId(trades[0].tradeId);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams, trades.length]);

  const selected = trades.find((t) => String(t.tradeId) === String(selectedId)) ?? null;

  function selectTrade(id: string | number) {
    setSelectedId(id);
    setSearchParams({ tradeId: String(id) });
  }

  async function advanceStatus(id: string | number, tradeStatus: TradeStatus) {
    setUpdatingStatus(tradeStatus);
    try {
      await matchingService.updateTradeStatus(id, tradeStatus);
      toast.success(
        tradeStatus === "CANCELLED" ? `Trade #${id} cancelled` : `Trade #${id} moved to ${tradeStatus.toLowerCase()}`
      );
      tradesQuery.refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not update trade status");
    } finally {
      setUpdatingStatus(null);
    }
  }

  return (
    <RoleShell title="Active Trades">
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-[minmax(0,360px)_1fr]">
        <Card className="flex max-h-[70vh] flex-col overflow-hidden">
          <div className="border-b border-graphite-100 p-4 dark:border-graphite-800">
            <h2 className="text-sm font-semibold text-graphite-900 dark:text-white">Your trades</h2>
            <p className="mt-1 text-xs text-graphite-500 dark:text-graphite-400">
              Select a trade to see its progress and next steps.
            </p>
          </div>
          <div className="flex-1 overflow-y-auto">
            {tradesQuery.loading ? (
              Array.from({ length: 4 }).map((_, i) => <SkeletonRow key={i} />)
            ) : tradesQuery.error ? (
              <ErrorState message={tradesQuery.error} onRetry={tradesQuery.refetch} />
            ) : trades.length === 0 ? (
              <EmptyState
                icon={ShoppingCart}
                title="No trades yet"
                description="Buy energy from the marketplace to see trades here."
              />
            ) : (
              trades.map((trade) => (
                <button
                  key={trade.tradeId}
                  onClick={() => selectTrade(trade.tradeId)}
                  className={cn(
                    "flex w-full flex-col gap-1.5 border-b border-graphite-50 p-4 text-left transition-colors last:border-0 dark:border-graphite-800/60",
                    selected?.tradeId === trade.tradeId
                      ? "bg-amber-500/10"
                      : "hover:bg-graphite-50 dark:hover:bg-graphite-800/40"
                  )}
                >
                  <div className="flex items-center justify-between">
                    <span className="text-sm font-medium text-graphite-900 dark:text-white">
                      Trade #{trade.tradeId}
                    </span>
                    <TradeStatusBadge status={trade.tradeStatus} />
                  </div>
                  <div className="flex items-center justify-between text-xs text-graphite-500 dark:text-graphite-400">
                    <span className="inline-flex items-center gap-1.5">
                      {trade.buyerId === prosumer?.prosumerId && (
                        <span className="rounded bg-amber-500/15 px-1.5 py-0.5 font-semibold text-amber-700 dark:text-amber-400">
                          Buying
                        </span>
                      )}
                      {formatEnergy(trade.energyAmount)} @ {formatPricePerUnit(trade.clearingPrice)}
                    </span>
                  </div>
                </button>
              ))
            )}
          </div>
        </Card>

        <Card className="min-h-[24rem]">
          {selected ? (
            <TradeDetail trade={selected} updatingStatus={updatingStatus} onAdvance={advanceStatus} navigate={navigate} />
          ) : (
            <EmptyState
              icon={ShoppingCart}
              title="No trade selected"
              description="Choose a trade from the list to view its details."
            />
          )}
        </Card>
      </div>
    </RoleShell>
  );
}

function TradeDetail({
  trade,
  updatingStatus,
  onAdvance,
  navigate,
}: {
  trade: Trade;
  updatingStatus: TradeStatus | null;
  onAdvance: (id: string | number, status: TradeStatus) => void;
  navigate: ReturnType<typeof useNavigate>;
}) {
  const currentIndex = STEPS.findIndex((s) => s.status === trade.tradeStatus);
  const totalValue = trade.energyAmount * trade.clearingPrice;

  return (
    <div className="p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-semibold text-graphite-900 dark:text-white">Trade #{trade.tradeId}</h2>
          <p className="text-xs text-graphite-500 dark:text-graphite-400">Listing #{trade.listingId}</p>
        </div>
        <TradeStatusBadge status={trade.tradeStatus} />
      </div>

      {trade.tradeStatus === "CANCELLED" ? (
        <div className="mt-6 flex items-center gap-3 rounded-lg border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-600 dark:text-rose-400">
          <Ban className="h-5 w-5 shrink-0" />
          This trade was cancelled and will not proceed further.
        </div>
      ) : (
        <div className="mt-6 flex items-center">
          {STEPS.map((step, i) => {
            const Icon = step.icon;
            const done = i <= currentIndex;
            return (
              <div key={step.status} className="flex flex-1 items-center last:flex-none">
                <div className="flex flex-col items-center gap-1.5">
                  <motion.div
                    initial={{ scale: 0.85, opacity: 0 }}
                    animate={{ scale: 1, opacity: 1 }}
                    transition={{ duration: 0.25, delay: i * 0.08 }}
                    className={cn(
                      "flex h-9 w-9 items-center justify-center rounded-full border-2",
                      done
                        ? "border-amber-500 bg-amber-500 text-white"
                        : "border-graphite-200 bg-white text-graphite-400 dark:border-graphite-700 dark:bg-graphite-900"
                    )}
                  >
                    <Icon className="h-4 w-4" />
                  </motion.div>
                  <span
                    className={cn(
                      "text-[11px] font-medium",
                      done ? "text-graphite-900 dark:text-white" : "text-graphite-400"
                    )}
                  >
                    {step.label}
                  </span>
                </div>
                {i < STEPS.length - 1 && (
                  <div className="mx-2 h-0.5 flex-1 rounded bg-graphite-100 dark:bg-graphite-800">
                    <motion.div
                      initial={{ width: 0 }}
                      animate={{ width: i < currentIndex ? "100%" : "0%" }}
                      transition={{ duration: 0.3 }}
                      className="h-0.5 rounded bg-amber-500"
                    />
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      <div className="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
        <DetailStat label="Energy" value={formatEnergy(trade.energyAmount)} />
        <DetailStat label="Clearing price" value={formatPricePerUnit(trade.clearingPrice)} />
        <DetailStat label="Seller" value={`#${trade.sellerId}`} />
        <DetailStat label="Buyer" value={`#${trade.buyerId}`} />
      </div>

      <div className="mt-4 rounded-lg border border-amber-500/30 bg-amber-500/10 px-4 py-3">
        <p className="text-xs font-medium text-amber-700 dark:text-amber-400">Total value</p>
        <p className="mt-1 text-xl font-bold text-graphite-900 dark:text-white">{formatCurrency(totalValue)}</p>
      </div>

      <div className="mt-6 flex flex-wrap gap-3">
        {trade.tradeStatus === "MATCHED" && (
          <>
            <Button loading={updatingStatus === "TRANSFER"} onClick={() => onAdvance(trade.tradeId, "TRANSFER")}>
              <Truck className="h-4 w-4" />
              Mark energy transferred
            </Button>
            <Button
              variant="danger"
              loading={updatingStatus === "CANCELLED"}
              onClick={() => onAdvance(trade.tradeId, "CANCELLED")}
            >
              Cancel trade
            </Button>
          </>
        )}
        {trade.tradeStatus === "TRANSFER" && (
          <Button onClick={() => navigate(`/buyer/transactions?tradeId=${trade.tradeId}`)}>
            <ShieldCheck className="h-4 w-4" />
            Proceed to settlement
          </Button>
        )}
        {trade.tradeStatus === "SETTLED" && (
          <Button variant="outline" onClick={() => navigate(`/buyer/transactions?tradeId=${trade.tradeId}`)}>
            View settlement record
          </Button>
        )}
      </div>
    </div>
  );
}

function DetailStat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border border-graphite-100 bg-graphite-50 p-3 dark:border-graphite-800 dark:bg-graphite-850">
      <p className="text-[11px] font-medium uppercase tracking-wide text-graphite-400">{label}</p>
      <p className="mt-1 text-sm font-semibold text-graphite-900 dark:text-white">{value}</p>
    </div>
  );
}
