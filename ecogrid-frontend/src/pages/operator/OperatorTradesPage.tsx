import { useState } from "react";
import { motion } from "framer-motion";
import { toast } from "sonner";
import { ArrowLeftRight, CheckCircle2, XCircle } from "lucide-react";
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
import { formatEnergy, formatPricePerUnit, formatDateTime } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { Trade, TradeStatus } from "@/types";

const STATUS_OPTIONS: { value: TradeStatus | "ALL"; label: string }[] = [
  { value: "ALL", label: "All statuses" },
  { value: "MATCHED", label: "Matched" },
  { value: "TRANSFER", label: "Transfer" },
  { value: "SETTLED", label: "Settled" },
  { value: "CANCELLED", label: "Cancelled" },
];

type PendingAction = { trade: Trade; nextStatus: "TRANSFER" | "CANCELLED" };

export default function OperatorTradesPage() {
  const [statusFilter, setStatusFilter] = useState<TradeStatus | "ALL">("ALL");
  const { data: trades, loading, error, refetch } = useApiQuery(
    () => matchingService.trades(statusFilter === "ALL" ? {} : { status: statusFilter }),
    [statusFilter]
  );
  const [pendingAction, setPendingAction] = useState<PendingAction | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  async function confirmAction() {
    if (!pendingAction) return;
    setActionLoading(true);
    try {
      await matchingService.updateTradeStatus(pendingAction.trade.tradeId, pendingAction.nextStatus);
      toast.success(
        pendingAction.nextStatus === "TRANSFER"
          ? `Trade #${pendingAction.trade.tradeId} marked as transferred`
          : `Trade #${pendingAction.trade.tradeId} cancelled`
      );
      setPendingAction(null);
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not update trade");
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
                <CardTitle>Platform-wide trades</CardTitle>
                <CardDescription>Advance or cancel trades on behalf of the platform, with confirmation.</CardDescription>
              </div>
              <div className="w-48 shrink-0">
                <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value as TradeStatus | "ALL")}>
                  {STATUS_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </Select>
              </div>
            </CardHeader>
            <CardContent className="p-0">
              {loading && (
                <div className="p-2">
                  {Array.from({ length: 6 }).map((_, i) => (
                    <SkeletonRow key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && trades && trades.length === 0 && (
                <EmptyState icon={ArrowLeftRight} title="No trades found" description="Trades matching this filter will appear here." />
              )}

              {!loading && !error && trades && trades.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-800 text-xs uppercase tracking-wide text-graphite-500">
                        <th className="px-5 py-3 font-medium">Trade ID</th>
                        <th className="px-5 py-3 font-medium">Seller</th>
                        <th className="px-5 py-3 font-medium">Buyer</th>
                        <th className="px-5 py-3 font-medium">Energy</th>
                        <th className="px-5 py-3 font-medium">Clearing price</th>
                        <th className="px-5 py-3 font-medium">Status</th>
                        <th className="px-5 py-3 font-medium">Updated</th>
                        <th className="px-5 py-3 font-medium text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {trades.map((trade) => (
                        <motion.tr key={trade.tradeId} initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="border-b border-graphite-800/60 last:border-0">
                          <td className="px-5 py-3 font-mono text-graphite-200">#{trade.tradeId}</td>
                          <td className="px-5 py-3 text-graphite-300">#{trade.sellerId}</td>
                          <td className="px-5 py-3 text-graphite-300">#{trade.buyerId}</td>
                          <td className="px-5 py-3 font-mono text-graphite-200">{formatEnergy(trade.energyAmount)}</td>
                          <td className="px-5 py-3 font-mono text-graphite-200">{formatPricePerUnit(trade.clearingPrice)}</td>
                          <td className="px-5 py-3">
                            <TradeStatusBadge status={trade.tradeStatus} />
                          </td>
                          <td className="px-5 py-3 text-graphite-400">{formatDateTime(trade.updatedAt)}</td>
                          <td className="px-5 py-3">
                            <div className="flex justify-end gap-2">
                              {trade.tradeStatus === "MATCHED" && (
                                <Button
                                  variant="outline"
                                  size="sm"
                                  onClick={() => setPendingAction({ trade, nextStatus: "TRANSFER" })}
                                >
                                  <CheckCircle2 className="h-3.5 w-3.5" />
                                  Mark transferred
                                </Button>
                              )}
                              {(trade.tradeStatus === "MATCHED" || trade.tradeStatus === "TRANSFER") && (
                                <Button
                                  variant="danger"
                                  size="sm"
                                  onClick={() => setPendingAction({ trade, nextStatus: "CANCELLED" })}
                                >
                                  <XCircle className="h-3.5 w-3.5" />
                                  Cancel
                                </Button>
                              )}
                            </div>
                          </td>
                        </motion.tr>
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
        open={pendingAction !== null}
        onClose={() => setPendingAction(null)}
        onConfirm={confirmAction}
        title={pendingAction?.nextStatus === "TRANSFER" ? "Mark trade as transferred?" : "Cancel trade?"}
        description={
          pendingAction
            ? pendingAction.nextStatus === "TRANSFER"
              ? `Trade #${pendingAction.trade.tradeId} will move to TRANSFER status, indicating the energy handoff is underway.`
              : `Trade #${pendingAction.trade.tradeId} will be cancelled and can no longer be settled.`
            : ""
        }
        confirmLabel={pendingAction?.nextStatus === "TRANSFER" ? "Mark transferred" : "Cancel trade"}
        confirmVariant={pendingAction?.nextStatus === "TRANSFER" ? "primary" : "danger"}
        loading={actionLoading}
      />
    </RoleShell>
  );
}
