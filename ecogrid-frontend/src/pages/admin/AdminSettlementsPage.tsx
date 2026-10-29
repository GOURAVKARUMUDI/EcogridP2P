import { useState } from "react";
import { motion } from "framer-motion";
import { toast } from "sonner";
import { ShieldCheck, ChevronLeft, ChevronRight, RefreshCw, BadgeCheck } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Select } from "@/components/ui/Select";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { SettlementStatusBadge } from "@/components/ui/StatusBadge";
import { useApiQuery } from "@/hooks/useApiQuery";
import { settlementService } from "@/services/settlement";
import { formatCurrency, formatDateTime, truncateHash } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { Settlement, SettlementStatus } from "@/types";

const STATUS_OPTIONS: (SettlementStatus | "ALL")[] = ["ALL", "PENDING", "SETTLED", "FAILED"];

export default function AdminSettlementsPage() {
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<SettlementStatus | "ALL">("ALL");
  const {
    data,
    loading,
    error,
    refetch,
  } = useApiQuery(
    () => settlementService.list(page, 20, statusFilter === "ALL" ? undefined : statusFilter),
    [page, statusFilter]
  );

  const [verifyingId, setVerifyingId] = useState<string | number | null>(null);
  const [pendingRetry, setPendingRetry] = useState<Settlement | null>(null);
  const [retryLoading, setRetryLoading] = useState(false);

  async function handleVerify(settlement: Settlement) {
    setVerifyingId(settlement.settlementId);
    try {
      const result = await settlementService.verify(settlement.settlementId);
      if (result.verified) {
        toast.success(`Settlement #${settlement.settlementId} hash verified — record is intact`);
      } else {
        toast.error(`Settlement #${settlement.settlementId} hash MISMATCH — record may have been tampered with`);
      }
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not verify settlement");
    } finally {
      setVerifyingId(null);
    }
  }

  async function confirmRetry() {
    if (!pendingRetry) return;
    setRetryLoading(true);
    try {
      await settlementService.retry(pendingRetry.settlementId);
      toast.success(`Settlement #${pendingRetry.settlementId} retry initiated`);
      setPendingRetry(null);
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not retry settlement");
    } finally {
      setRetryLoading(false);
    }
  }

  return (
    <RoleShell title="Settlements">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Settlement ledger</CardTitle>
                <CardDescription>The platform-wide micro-ledger of settled and pending trades</CardDescription>
              </div>
              <div className="w-40">
                <Select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value as SettlementStatus | "ALL"); setPage(0); }}>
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

              {!loading && !error && data && data.content.length === 0 && (
                <EmptyState icon={ShieldCheck} title="No settlements found" description="Try a different status filter." />
              )}

              {!loading && !error && data && data.content.length > 0 && (
                <>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                          <th className="pb-3 pr-4 font-medium">Settlement ID</th>
                          <th className="pb-3 pr-4 font-medium">Trade ID</th>
                          <th className="pb-3 pr-4 font-medium">Amount</th>
                          <th className="pb-3 pr-4 font-medium">Status</th>
                          <th className="pb-3 pr-4 font-medium">Hash</th>
                          <th className="pb-3 pr-4 font-medium">Completed</th>
                          <th className="pb-3 pr-4 font-medium text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {data.content.map((s) => (
                          <tr key={s.settlementId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                            <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-graphite-100">#{s.settlementId}</td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">#{s.tradeId}</td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatCurrency(s.transferAmount)}</td>
                            <td className="py-3 pr-4">
                              <SettlementStatusBadge status={s.settlementStatus} />
                            </td>
                            <td className="py-3 pr-4 font-mono text-xs text-graphite-500 dark:text-graphite-400">
                              {s.transactionHash ? truncateHash(s.transactionHash) : "—"}
                            </td>
                            <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">
                              {s.completedAt ? formatDateTime(s.completedAt) : "—"}
                            </td>
                            <td className="py-3 pr-4">
                              <div className="flex justify-end gap-2">
                                <Button
                                  variant="outline"
                                  size="sm"
                                  loading={verifyingId === s.settlementId}
                                  onClick={() => handleVerify(s)}
                                >
                                  <BadgeCheck className="h-3.5 w-3.5" />
                                  Verify
                                </Button>
                                {s.settlementStatus !== "SETTLED" && (
                                  <Button variant="danger" size="sm" onClick={() => setPendingRetry(s)}>
                                    <RefreshCw className="h-3.5 w-3.5" />
                                    Retry
                                  </Button>
                                )}
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  <div className="mt-4 flex items-center justify-between text-xs text-graphite-500 dark:text-graphite-400">
                    <span>
                      Page {data.number + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} total settlements
                    </span>
                    <div className="flex gap-2">
                      <Button variant="outline" size="sm" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                        <ChevronLeft className="h-3.5 w-3.5" />
                        Previous
                      </Button>
                      <Button variant="outline" size="sm" disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>
                        Next
                        <ChevronRight className="h-3.5 w-3.5" />
                      </Button>
                    </div>
                  </div>
                </>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>

      <ConfirmDialog
        open={pendingRetry !== null}
        onClose={() => setPendingRetry(null)}
        onConfirm={confirmRetry}
        title="Retry settlement?"
        description={
          pendingRetry
            ? `Settlement #${pendingRetry.settlementId} for trade #${pendingRetry.tradeId} will be re-attempted immediately.`
            : ""
        }
        confirmLabel="Retry settlement"
        loading={retryLoading}
      />
    </RoleShell>
  );
}
