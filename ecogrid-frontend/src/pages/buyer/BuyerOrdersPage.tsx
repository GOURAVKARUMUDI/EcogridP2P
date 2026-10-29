import { useMemo } from "react";
import { useNavigate } from "react-router-dom";
import { ClipboardList, Eye } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { TradeStatusBadge } from "@/components/ui/StatusBadge";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { formatEnergy, formatPricePerUnit, formatCurrency, formatDateTime } from "@/utils/format";

export default function BuyerOrdersPage() {
  const navigate = useNavigate();
  const tradesQuery = useApiQuery(() => matchingService.trades({ mine: true }), []);

  const orders = useMemo(() => {
    const trades = tradesQuery.data ?? [];
    return [...trades].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
  }, [tradesQuery.data]);

  return (
    <RoleShell title="My Orders">
      <Card>
        <div className="border-b border-graphite-100 p-5 dark:border-graphite-800">
          <h2 className="text-sm font-semibold text-graphite-900 dark:text-white">Order history</h2>
          <p className="mt-1 text-xs text-graphite-500 dark:text-graphite-400">
            Every purchase you've made on the marketplace, newest first.
          </p>
        </div>

        {tradesQuery.loading ? (
          <div>
            {Array.from({ length: 5 }).map((_, i) => (
              <SkeletonRow key={i} />
            ))}
          </div>
        ) : tradesQuery.error ? (
          <ErrorState message={tradesQuery.error} onRetry={tradesQuery.refetch} />
        ) : orders.length === 0 ? (
          <EmptyState
            icon={ClipboardList}
            title="No orders yet"
            description="Purchases you make on the marketplace will show up here."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                  <th className="px-5 py-3 font-medium">Trade ID</th>
                  <th className="px-5 py-3 font-medium">Energy</th>
                  <th className="px-5 py-3 font-medium">Price</th>
                  <th className="px-5 py-3 font-medium">Total</th>
                  <th className="px-5 py-3 font-medium">Status</th>
                  <th className="px-5 py-3 font-medium">Created</th>
                  <th className="px-5 py-3 font-medium">Updated</th>
                  <th className="px-5 py-3 font-medium text-right">Action</th>
                </tr>
              </thead>
              <tbody>
                {orders.map((trade) => (
                  <tr
                    key={trade.tradeId}
                    className="border-b border-graphite-50 last:border-0 hover:bg-graphite-50/60 dark:border-graphite-800/60 dark:hover:bg-graphite-800/40"
                  >
                    <td className="px-5 py-3 font-medium text-graphite-900 dark:text-white">#{trade.tradeId}</td>
                    <td className="px-5 py-3 text-graphite-700 dark:text-graphite-300">
                      {formatEnergy(trade.energyAmount)}
                    </td>
                    <td className="px-5 py-3 text-graphite-700 dark:text-graphite-300">
                      {formatPricePerUnit(trade.clearingPrice)}
                    </td>
                    <td className="px-5 py-3 font-medium text-graphite-900 dark:text-white">
                      {formatCurrency(trade.energyAmount * trade.clearingPrice)}
                    </td>
                    <td className="px-5 py-3">
                      <TradeStatusBadge status={trade.tradeStatus} />
                    </td>
                    <td className="px-5 py-3 text-xs text-graphite-500 dark:text-graphite-400">
                      {formatDateTime(trade.createdAt)}
                    </td>
                    <td className="px-5 py-3 text-xs text-graphite-500 dark:text-graphite-400">
                      {formatDateTime(trade.updatedAt)}
                    </td>
                    <td className="px-5 py-3 text-right">
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => navigate(`/buyer/trades?tradeId=${trade.tradeId}`)}
                      >
                        <Eye className="h-3.5 w-3.5" />
                        View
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
