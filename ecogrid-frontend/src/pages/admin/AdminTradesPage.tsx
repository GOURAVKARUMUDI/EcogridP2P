import { useState } from "react";
import { motion } from "framer-motion";
import { toast } from "sonner";
import { ArrowLeftRight, Ban } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Select } from "@/components/ui/Select";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { TradeStatusBadge } from "@/components/ui/StatusBadge";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { formatDateTime, formatEnergy, formatCurrency } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { Trade, TradeStatus } from "@/types";

const STATUS_OPTIONS: (TradeStatus | "ALL")[] = ["ALL", "MATCHED", "TRANSFER", "SETTLED", "CANCELLED"];

export default function AdminTradesPage() {
  const [statusFilter, setStatusFilter] = useState<TradeStatus | "ALL">("ALL");
  const {
    data: trades,
    loading,
    error,
    refetch,
  } = useApiQuery(
    () => matchingService.trades(statusFilter === "ALL" ? undefined : { status: statusFilter }),
    [statusFilter]
  );

  const [pendingTrade, setPendingTrade] = useState<Trade | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  async function confirmCancel() {
    if (!pendingTrade) return;
    setActionLoading(true);
    try {
      await matchingService.updateTradeStatus(pendingTrade.tradeId, "CANCELLED");
      toast.success(`Trade #${pendingTrade.tradeId} was cancelled`);
      setPendingTrade(null);
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not cancel trade");
    } finally {
      setActionLoading(false);
    }
  }

  return (
    <RoleShell title="Trades">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Platform trades</CardTitle>
                <CardDescription>Every matched trade across the marketplace, regardless of party</CardDescription>
              </div>
              <div className="w-44">
                <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value as TradeStatus | "ALL")}>
                  {STATUS_OPTIONS.map((s) => (
                    <option key={s} value={s}>
                      {s === "ALL" ? "All statuses" : s}
                    </option>
                  ))}
                </Select>
              </div>
            </CardHeader>
            <CardContent>
              {loading && (
                <div className="-mx-5">
                  {Array.from({ length: 6 }).map((_, i) => (
                    <SkeletonRow key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && trades && trades.length === 0 && (
                <EmptyState icon={ArrowLeftRight} title="No trades found" description="Try a different status filter." />
              )}

              {!loading && !error && trades && trades.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                        <th className="pb-3 pr-4 font-medium">Trade ID</th>
                        <th className="pb-3 pr-4 font-medium">Seller</th>
                        <th className="pb-3 pr-4 font-medium">Buyer</th>
                        <th className="pb-3 pr-4 font-medium">Energy</th>
                        <th className="pb-3 pr-4 font-medium">Clearing Price</th>
                        <th className="pb-3 pr-4 font-medium">Status</th>
                        <th className="pb-3 pr-4 font-medium">Updated</th>
                        <th className="pb-3 pr-4 font-medium text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {trades.map((t) => (
                        <tr key={t.tradeId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                          <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-graphite-100">#{t.tradeId}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">#{t.sellerId}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">#{t.buyerId}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatEnergy(t.energyAmount)}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatCurrency(t.clearingPrice)}</td>
                          <td className="py-3 pr-4">
                            <TradeStatusBadge status={t.tradeStatus} />
                          </td>
                          <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">{formatDateTime(t.updatedAt)}</td>
                          <td className="py-3 pr-4">
                            <div className="flex justify-end">
                              {(t.tradeStatus === "MATCHED" || t.tradeStatus === "TRANSFER") && (
                                <Button variant="danger" size="sm" onClick={() => setPendingTrade(t)}>
                                  <Ban className="h-3.5 w-3.5" />
                                  Cancel trade
                                </Button>
                              )}
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>

      <ConfirmDialog
        open={pendingTrade !== null}
        onClose={() => setPendingTrade(null)}
        onConfirm={confirmCancel}
        title="Cancel trade?"
        description={
          pendingTrade
            ? `Trade #${pendingTrade.tradeId} between seller #${pendingTrade.sellerId} and buyer #${pendingTrade.buyerId} will be cancelled immediately and can no longer proceed to settlement.`
            : ""
        }
        confirmLabel="Cancel trade"
        loading={actionLoading}
      />
    </RoleShell>
  );
}
