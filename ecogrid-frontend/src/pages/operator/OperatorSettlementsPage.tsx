import { useState } from "react";
import { motion } from "framer-motion";
import { toast } from "sonner";
import { ShieldCheck, BadgeCheck, RotateCcw, ChevronLeft, ChevronRight } from "lucide-react";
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

const STATUS_OPTIONS: { value: SettlementStatus | "ALL"; label: string }[] = [
  { value: "ALL", label: "All statuses" },
  { value: "PENDING", label: "Pending" },
  { value: "SETTLED", label: "Settled" },
  { value: "FAILED", label: "Failed" },
];

const PAGE_SIZE = 20;

export default function OperatorSettlementsPage() {
  const [statusFilter, setStatusFilter] = useState<SettlementStatus | "ALL">("ALL");
  const [page, setPage] = useState(0);
  const { data, loading, error, refetch } = useApiQuery(
    () => settlementService.list(page, PAGE_SIZE, statusFilter === "ALL" ? undefined : statusFilter),
    [page, statusFilter]
  );
  const [pendingRetry, setPendingRetry] = useState<Settlement | null>(null);
  const [actionLoading, setActionLoading] = useState(false);
  const [verifyingId, setVerifyingId] = useState<string | number | null>(null);

  const settlements = data?.content ?? [];

  async function handleVerify(settlement: Settlement) {
    setVerifyingId(settlement.settlementId);
    try {
      const result = await settlementService.verify(settlement.settlementId);
      if (result.verified) {
        toast.success(`Settlement #${settlement.settlementId} verified — hash matches`);
      } else {
        toast.error(`Settlement #${settlement.settlementId} FAILED verification — hash mismatch`);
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
    setActionLoading(true);
    try {
      await settlementService.retry(pendingRetry.settlementId);
      toast.success(`Settlement #${pendingRetry.settlementId} retried`);
      setPendingRetry(null);
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not retry settlement");
    } finally {
      setActionLoading(false);
    }
  }

  function changeStatusFilter(value: SettlementStatus | "ALL") {
    setStatusFilter(value);
    setPage(0);
  }

  return (
    <RoleShell title="Settlements">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Settlement ledger</CardTitle>
                <CardDescription>Verify settlement hashes and retry failed or stuck settlements.</CardDescription>
              </div>
              <div className="w-44 shrink-0">
                <Select value={statusFilter} onChange={(e) => changeStatusFilter(e.target.value as SettlementStatus | "ALL")}>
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

              {!loading && !error && settlements.length === 0 && (
                <EmptyState icon={ShieldCheck} title="No settlements found" description="Settlements matching this filter will appear here." />
              )}

              {!loading && !error && settlements.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-800 text-xs uppercase tracking-wide text-graphite-500">
                        <th className="px-5 py-3 font-medium">Settlement ID</th>
                        <th className="px-5 py-3 font-medium">Trade ID</th>
                        <th className="px-5 py-3 font-medium">Amount</th>
                        <th className="px-5 py-3 font-medium">Status</th>
                        <th className="px-5 py-3 font-medium">Hash</th>
                        <th className="px-5 py-3 font-medium">Completed</th>
                        <th className="px-5 py-3 font-medium text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {settlements.map((s) => (
                        <motion.tr key={s.settlementId} initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="border-b border-graphite-800/60 last:border-0">
                          <td className="px-5 py-3 font-mono text-graphite-200">#{s.settlementId}</td>
                          <td className="px-5 py-3 font-mono text-graphite-300">#{s.tradeId}</td>
                          <td className="px-5 py-3 font-mono text-graphite-200">{formatCurrency(s.transferAmount)}</td>
                          <td className="px-5 py-3">
                            <SettlementStatusBadge status={s.settlementStatus} />
                          </td>
                          <td className="px-5 py-3 font-mono text-xs text-graphite-400">{truncateHash(s.transactionHash)}</td>
                          <td className="px-5 py-3 text-graphite-400">{s.completedAt ? formatDateTime(s.completedAt) : "—"}</td>
                          <td className="px-5 py-3">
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
                                  <RotateCcw className="h-3.5 w-3.5" />
                                  Retry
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

        {data && data.totalPages > 1 && (
          <div className="flex items-center justify-between">
            <p className="text-xs text-graphite-500">
              Showing {settlements.length} of {data.totalElements} settlements
            </p>
            <div className="flex items-center gap-2">
              <Button variant="outline" size="sm" onClick={() => setPage((p) => Math.max(0, p - 1))} disabled={page === 0}>
                <ChevronLeft className="h-3.5 w-3.5" />
                Previous
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setPage((p) => Math.min((data.totalPages ?? 1) - 1, p + 1))}
                disabled={page >= data.totalPages - 1}
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>
        )}
      </div>

      <ConfirmDialog
        open={pendingRetry !== null}
        onClose={() => setPendingRetry(null)}
        onConfirm={confirmRetry}
        title="Retry settlement?"
        description={
          pendingRetry
            ? `Settlement #${pendingRetry.settlementId} for trade #${pendingRetry.tradeId} will be re-attempted.`
            : ""
        }
        confirmLabel="Retry settlement"
        loading={actionLoading}
      />
    </RoleShell>
  );
}
