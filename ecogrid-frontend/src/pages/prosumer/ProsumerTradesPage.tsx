import { useEffect, useMemo, useState } from "react";
import { useSearchParams, useNavigate, Link } from "react-router-dom";
import { motion } from "framer-motion";
import { ArrowLeftRight, Check, Truck, ShieldCheck, XCircle, Zap, IndianRupee, User2, ArrowRight } from "lucide-react";
import { toast } from "sonner";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { TradeStatusBadge } from "@/components/ui/StatusBadge";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { cn } from "@/utils/cn";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { formatEnergy, formatCurrency, formatPricePerUnit, formatDateTime } from "@/utils/format";
import type { Trade, TradeStatus } from "@/types";
import type { NormalizedApiError } from "@/services/api";

const STAGES: { status: TradeStatus; label: string; icon: typeof Check }[] = [
  { status: "MATCHED", label: "Matched", icon: Check },
  { status: "TRANSFER", label: "Energy transfer", icon: Truck },
  { status: "SETTLED", label: "Settled", icon: ShieldCheck },
];

function stageIndex(status: TradeStatus): number {
  const i = STAGES.findIndex((s) => s.status === status);
  return i === -1 ? (status === "CANCELLED" ? -1 : 0) : i;
}

function DetailStat({ label, value, icon: Icon }: { label: string; value: string; icon: typeof Zap }) {
  return (
    <div className="rounded-lg border border-graphite-100 p-3 dark:border-graphite-800">
      <p className="flex items-center gap-1.5 text-[11px] font-medium uppercase tracking-wide text-graphite-400">
        <Icon className="h-3 w-3" />
        {label}
      </p>
      <p className="mt-1 text-sm font-semibold text-graphite-900 dark:text-graphite-100">{value}</p>
    </div>
  );
}

export default function ProsumerTradesPage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const tradesQuery = useApiQuery(() => matchingService.trades({ mine: true }), []);
  const trades = useMemo(
    () => [...(tradesQuery.data ?? [])].sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()),
    [tradesQuery.data]
  );

  const [selectedId, setSelectedId] = useState<string | number | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  useEffect(() => {
    const fromQuery = searchParams.get("tradeId");
    if (fromQuery) setSelectedId(fromQuery);
    else if (!selectedId && trades.length > 0) setSelectedId(trades[0].tradeId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [trades.length]);

  const selectedTrade = trades.find((t) => String(t.tradeId) === String(selectedId)) ?? null;

  async function advanceStatus(trade: Trade, next: TradeStatus) {
    setActionLoading(true);
    try {
      await matchingService.updateTradeStatus(trade.tradeId, next);
      toast.success(next === "CANCELLED" ? "Trade cancelled" : `Trade advanced to ${next.toLowerCase()}`);
      tradesQuery.refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not update trade status");
    } finally {
      setActionLoading(false);
    }
  }

  const loading = tradesQuery.loading;
  const error = tradesQuery.error;

  return (
    <RoleShell title="My Trades">
      <div className="space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">My trades</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">Trades where you're the buyer or seller</p>
        </div>

        {error && !loading ? (
          <ErrorState message={error} onRetry={tradesQuery.refetch} />
        ) : (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <Card className="lg:col-span-1">
              <CardHeader>
                <CardTitle>Trades</CardTitle>
              </CardHeader>
              <CardContent className="p-0">
                {loading ? (
                  <div>
                    {Array.from({ length: 4 }).map((_, i) => (
                      <SkeletonRow key={i} />
                    ))}
                  </div>
                ) : trades.length === 0 ? (
                  <EmptyState
                    icon={ArrowLeftRight}
                    title="No trades yet"
                    description="Trades appear here once a listing you posted is matched with a buyer, or a purchase you make is matched."
                    action={
                      <Button asChild size="sm" variant="outline">
                        <Link to="/prosumer/listings">View my listings</Link>
                      </Button>
                    }
                  />
                ) : (
                  <ul className="max-h-[520px] overflow-y-auto">
                    {trades.map((t) => (
                      <li key={t.tradeId}>
                        <button
                          onClick={() => setSelectedId(t.tradeId)}
                          className={cn(
                            "flex w-full items-center justify-between gap-3 border-b border-graphite-50 px-5 py-3.5 text-left transition-colors last:border-0 dark:border-graphite-800/60",
                            selectedId === t.tradeId
                              ? "bg-emerald-50 dark:bg-emerald-500/10"
                              : "hover:bg-graphite-50 dark:hover:bg-graphite-800/60"
                          )}
                        >
                          <div className="min-w-0">
                            <p className="truncate text-sm font-medium text-graphite-900 dark:text-graphite-100">
                              Trade #{t.tradeId}
                              {t.sellerId === prosumerId && (
                                <span className="ml-2 rounded bg-graphite-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase text-graphite-500 dark:bg-graphite-800 dark:text-graphite-400">
                                  Selling
                                </span>
                              )}
                              {t.buyerId === prosumerId && (
                                <span className="ml-2 rounded bg-graphite-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase text-graphite-500 dark:bg-graphite-800 dark:text-graphite-400">
                                  Buying
                                </span>
                              )}
                            </p>
                            <p className="mt-0.5 text-xs text-graphite-500 dark:text-graphite-400">
                              {formatEnergy(t.energyAmount)} @ {formatCurrency(t.clearingPrice)}/kWh
                            </p>
                          </div>
                          <TradeStatusBadge status={t.tradeStatus} />
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </CardContent>
            </Card>

            <Card className="lg:col-span-2">
              <CardHeader>
                <CardTitle>Trade detail</CardTitle>
              </CardHeader>
              <CardContent>
                {loading ? (
                  <div className="space-y-4">
                    <SkeletonRow />
                    <SkeletonRow />
                  </div>
                ) : !selectedTrade ? (
                  <EmptyState icon={ArrowLeftRight} title="Select a trade" description="Choose a trade from the list to see its detail." />
                ) : (
                  <div className="space-y-6">
                    {selectedTrade.tradeStatus === "CANCELLED" ? (
                      <div className="flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-700 dark:border-rose-500/20 dark:bg-rose-500/10 dark:text-rose-400">
                        <XCircle className="h-4 w-4" />
                        This trade was cancelled
                      </div>
                    ) : (
                      <div className="flex items-center">
                        {STAGES.map((stage, i) => {
                          const current = stageIndex(selectedTrade.tradeStatus);
                          const reached = i <= current;
                          return (
                            <div key={stage.status} className="flex flex-1 items-center last:flex-none">
                              <div className="flex flex-col items-center gap-1.5">
                                <motion.div
                                  initial={{ scale: 0.8, opacity: 0 }}
                                  animate={{ scale: 1, opacity: 1 }}
                                  className={cn(
                                    "flex h-9 w-9 items-center justify-center rounded-full border-2",
                                    reached
                                      ? "border-emerald-500 bg-emerald-500 text-white"
                                      : "border-graphite-200 bg-white text-graphite-300 dark:border-graphite-700 dark:bg-graphite-900"
                                  )}
                                >
                                  <stage.icon className="h-4 w-4" />
                                </motion.div>
                                <span
                                  className={cn(
                                    "text-[11px] font-medium",
                                    reached ? "text-emerald-600 dark:text-emerald-400" : "text-graphite-400"
                                  )}
                                >
                                  {stage.label}
                                </span>
                              </div>
                              {i < STAGES.length - 1 && (
                                <div className="mx-2 h-0.5 flex-1 rounded-full bg-graphite-100 dark:bg-graphite-800">
                                  <motion.div
                                    initial={{ scaleX: 0 }}
                                    animate={{ scaleX: i < current ? 1 : 0 }}
                                    style={{ originX: 0 }}
                                    className="h-full rounded-full bg-emerald-500"
                                  />
                                </div>
                              )}
                            </div>
                          );
                        })}
                      </div>
                    )}

                    <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                      <DetailStat label="Energy" value={formatEnergy(selectedTrade.energyAmount)} icon={Zap} />
                      <DetailStat label="Clearing price" value={formatPricePerUnit(selectedTrade.clearingPrice)} icon={IndianRupee} />
                      <DetailStat label="Seller" value={selectedTrade.sellerId === prosumerId ? "You" : `#${selectedTrade.sellerId}`} icon={User2} />
                      <DetailStat label="Buyer" value={selectedTrade.buyerId === prosumerId ? "You" : `#${selectedTrade.buyerId}`} icon={User2} />
                    </div>

                    <div className="rounded-lg bg-graphite-50 p-4 dark:bg-graphite-800/60">
                      <p className="text-xs font-medium text-graphite-500 dark:text-graphite-400">Total value</p>
                      <p className="mt-1 text-xl font-bold text-graphite-900 dark:text-white">
                        {formatCurrency(selectedTrade.energyAmount * selectedTrade.clearingPrice)}
                      </p>
                      <p className="mt-1 text-xs text-graphite-400">Updated {formatDateTime(selectedTrade.updatedAt)}</p>
                    </div>

                    <div className="flex flex-wrap gap-3">
                      {selectedTrade.tradeStatus === "MATCHED" && (
                        <>
                          <Button loading={actionLoading} onClick={() => advanceStatus(selectedTrade, "TRANSFER")}>
                            <Truck className="h-4 w-4" />
                            Mark energy transferred
                          </Button>
                          <Button variant="outline" loading={actionLoading} onClick={() => advanceStatus(selectedTrade, "CANCELLED")}>
                            <XCircle className="h-4 w-4" />
                            Cancel trade
                          </Button>
                        </>
                      )}
                      {selectedTrade.tradeStatus === "TRANSFER" && (
                        <Button onClick={() => navigate(`/prosumer/settlements?tradeId=${selectedTrade.tradeId}`)}>
                          <ShieldCheck className="h-4 w-4" />
                          Proceed to settlement
                          <ArrowRight className="h-4 w-4" />
                        </Button>
                      )}
                      {selectedTrade.tradeStatus === "SETTLED" && (
                        <Button variant="outline" onClick={() => navigate(`/prosumer/settlements?tradeId=${selectedTrade.tradeId}`)}>
                          <ShieldCheck className="h-4 w-4" />
                          View settlement record
                        </Button>
                      )}
                    </div>
                  </div>
                )}
              </CardContent>
            </Card>
          </div>
        )}
      </div>
    </RoleShell>
  );
}
