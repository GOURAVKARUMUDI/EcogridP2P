import { useEffect, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { Receipt, ShieldCheck } from "lucide-react";
import { toast } from "sonner";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { SettlementStatusBadge } from "@/components/ui/StatusBadge";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { settlementService } from "@/services/settlement";
import { cn } from "@/utils/cn";
import { formatCurrency, formatDateTime, truncateHash } from "@/utils/format";
import type { Settlement, Trade } from "@/types";
import type { NormalizedApiError } from "@/services/api";

interface SettledTrade {
  trade: Trade;
  settlement: Settlement;
}

export default function BuyerTransactionsPage() {
  const [searchParams] = useSearchParams();
  const highlightTradeId = searchParams.get("tradeId");
  const rowRefs = useRef<Record<string | number, HTMLTableRowElement | null>>({});
  const [verifyingId, setVerifyingId] = useState<string | number | null>(null);

  const settledQuery = useApiQuery<SettledTrade[]>(async () => {
    const trades = await matchingService.trades({ mine: true });
    const pairs = await Promise.all(
      trades.map(async (trade) => {
        const settlement = await settlementService.getByTradeId(trade.tradeId);
        return settlement ? { trade, settlement } : null;
      })
    );
    return pairs
      .filter((p): p is SettledTrade => p !== null)
      .sort((a, b) => new Date(b.settlement.completedAt).getTime() - new Date(a.settlement.completedAt).getTime());
  }, []);

  useEffect(() => {
    if (!highlightTradeId || !settledQuery.data) return;
    const el = rowRefs.current[highlightTradeId];
    el?.scrollIntoView({ behavior: "smooth", block: "center" });
  }, [highlightTradeId, settledQuery.data]);

  async function handleVerify(settlementId: string | number) {
    setVerifyingId(settlementId);
    try {
      const result = await settlementService.verify(settlementId);
      if (result.verified) {
        toast.success(`Settlement #${settlementId} verified — hash matches`);
      } else {
        toast.error(`Settlement #${settlementId} mismatch — recomputed hash differs`);
      }
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not verify settlement");
    } finally {
      setVerifyingId(null);
    }
  }

  return (
    <RoleShell title="Transactions">
      <Card>
        <div className="border-b border-graphite-100 p-5 dark:border-graphite-800">
          <h2 className="text-sm font-semibold text-graphite-900 dark:text-white">Settled transactions</h2>
          <p className="mt-1 text-xs text-graphite-500 dark:text-graphite-400">
            Settlement records for your completed trades.
          </p>
        </div>

        {settledQuery.loading ? (
          <div>
            {Array.from({ length: 4 }).map((_, i) => (
              <SkeletonRow key={i} />
            ))}
          </div>
        ) : settledQuery.error ? (
          <ErrorState message={settledQuery.error} onRetry={settledQuery.refetch} />
        ) : !settledQuery.data || settledQuery.data.length === 0 ? (
          <EmptyState
            icon={Receipt}
            title="No transactions yet"
            description="Settlement records appear here once a trade you're party to has been settled."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                  <th className="px-5 py-3 font-medium">Settlement ID</th>
                  <th className="px-5 py-3 font-medium">Trade ID</th>
                  <th className="px-5 py-3 font-medium">Amount</th>
                  <th className="px-5 py-3 font-medium">Status</th>
                  <th className="px-5 py-3 font-medium">Hash</th>
                  <th className="px-5 py-3 font-medium">Completed</th>
                  <th className="px-5 py-3 font-medium text-right">Action</th>
                </tr>
              </thead>
              <tbody>
                {settledQuery.data.map(({ trade, settlement }) => (
                  <tr
                    key={settlement.settlementId}
                    ref={(el) => {
                      rowRefs.current[trade.tradeId] = el;
                    }}
                    className={cn(
                      "border-b border-graphite-50 last:border-0 dark:border-graphite-800/60",
                      highlightTradeId && String(highlightTradeId) === String(trade.tradeId)
                        ? "bg-amber-500/10"
                        : "hover:bg-graphite-50/60 dark:hover:bg-graphite-800/40"
                    )}
                  >
                    <td className="px-5 py-3 font-medium text-graphite-900 dark:text-white">
                      #{settlement.settlementId}
                    </td>
                    <td className="px-5 py-3 text-graphite-700 dark:text-graphite-300">#{trade.tradeId}</td>
                    <td className="px-5 py-3 font-medium text-graphite-900 dark:text-white">
                      {formatCurrency(settlement.transferAmount)}
                    </td>
                    <td className="px-5 py-3">
                      <SettlementStatusBadge status={settlement.settlementStatus} />
                    </td>
                    <td className="px-5 py-3 font-mono text-xs text-graphite-500 dark:text-graphite-400">
                      {truncateHash(settlement.transactionHash)}
                    </td>
                    <td className="px-5 py-3 text-xs text-graphite-500 dark:text-graphite-400">
                      {formatDateTime(settlement.completedAt)}
                    </td>
                    <td className="px-5 py-3 text-right">
                      <Button
                        variant="outline"
                        size="sm"
                        loading={verifyingId === settlement.settlementId}
                        onClick={() => handleVerify(settlement.settlementId)}
                      >
                        <ShieldCheck className="h-3.5 w-3.5" />
                        Verify
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </RoleShell>
  );
}
