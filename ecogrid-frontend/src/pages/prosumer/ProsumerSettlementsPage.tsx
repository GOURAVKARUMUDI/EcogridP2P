import { useEffect, useState, type FormEvent } from "react";
import { useSearchParams } from "react-router-dom";
import { motion } from "framer-motion";
import { ShieldCheck, Search, Copy, Check, X, Hash, FileCheck2, Info } from "lucide-react";
import { toast } from "sonner";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { SettlementStatusBadge } from "@/components/ui/StatusBadge";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { settlementService } from "@/services/settlement";
import { matchingService } from "@/services/matching";
import { formatCurrency, formatDateTime, truncateHash } from "@/utils/format";
import type { Settlement, VerifyResult } from "@/types";
import type { NormalizedApiError } from "@/services/api";

export default function ProsumerSettlementsPage() {
  const [searchParams] = useSearchParams();
  const [tradeId, setTradeId] = useState(searchParams.get("tradeId") ?? "");
  const [transferAmount, setTransferAmount] = useState("");
  const [errors, setErrors] = useState<{ tradeId?: string; transferAmount?: string; form?: string }>({});
  const [submitting, setSubmitting] = useState(false);
  const [records, setRecords] = useState<Settlement[]>([]);
  const [activeSettlement, setActiveSettlement] = useState<Settlement | null>(null);
  const [verifyResult, setVerifyResult] = useState<VerifyResult | null>(null);
  const [verifying, setVerifying] = useState(false);
  const [lookupLoading, setLookupLoading] = useState(false);

  useEffect(() => {
    const fromQuery = searchParams.get("tradeId");
    if (!fromQuery) return;
    setLookupLoading(true);
    settlementService
      .getByTradeId(Number(fromQuery))
      .then((existing) => {
        if (existing) {
          setActiveSettlement(existing);
          setRecords((prev) => (prev.some((r) => r.settlementId === existing.settlementId) ? prev : [existing, ...prev]));
        }
      })
      .finally(() => setLookupLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  function validate(): boolean {
    const next: typeof errors = {};
    const id = Number(tradeId);
    const amount = Number(transferAmount);
    if (!tradeId || Number.isNaN(id) || id <= 0) next.tradeId = "Enter a valid trade ID";
    if (!transferAmount || Number.isNaN(amount) || amount <= 0) next.transferAmount = "Enter a positive transfer amount (₹)";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSettle(e: FormEvent) {
    e.preventDefault();
    if (!validate()) return;
    setSubmitting(true);
    setVerifyResult(null);
    try {
      const trade = await matchingService.tradeById(Number(tradeId));
      if (trade.tradeStatus !== "TRANSFER" && trade.tradeStatus !== "SETTLED") {
        setErrors({
          form: `Trade #${trade.tradeId} is still ${trade.tradeStatus.toLowerCase()} — mark the energy transfer complete on the Trades page first.`,
        });
        setSubmitting(false);
        return;
      }
      const settlement = await settlementService.settle({ tradeId: Number(tradeId), transferAmount: Number(transferAmount) });
      setActiveSettlement(settlement);
      setRecords((prev) => [settlement, ...prev.filter((r) => r.settlementId !== settlement.settlementId)]);
      toast.success("Settlement recorded — transaction hash generated");
      setTransferAmount("");
      setErrors({});
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "Settlement failed" });
    } finally {
      setSubmitting(false);
    }
  }

  async function handleVerify(settlement: Settlement) {
    setVerifying(true);
    setVerifyResult(null);
    try {
      const result = await settlementService.verify(settlement.settlementId);
      setVerifyResult(result);
      toast[result.verified ? "success" : "error"](
        result.verified ? "Hash verified — record is intact" : "Hash mismatch — record may have been tampered with"
      );
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Verification failed");
    } finally {
      setVerifying(false);
    }
  }

  function copyHash(hash: string) {
    navigator.clipboard.writeText(hash).then(() => toast.success("Transaction hash copied"));
  }

  return (
    <RoleShell title="Settlements">
      <div className="space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">Settlements</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">
            Record a settlement transfer and verify its cryptographic integrity
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-5">
          <Card className="lg:col-span-2">
            <CardHeader>
              <div>
                <CardTitle>Settle a trade</CardTitle>
                <CardDescription>Enter a trade in TRANSFER status to record its settlement</CardDescription>
              </div>
            </CardHeader>
            <CardContent className="space-y-4">
              <form onSubmit={handleSettle} className="space-y-4">
                <div>
                  <Label htmlFor="tradeId">Trade ID</Label>
                  <Input
                    id="tradeId"
                    type="number"
                    min="1"
                    value={tradeId}
                    onChange={(e) => setTradeId(e.target.value)}
                    error={errors.tradeId}
                    placeholder="e.g. 42"
                  />
                  <FieldError>{errors.tradeId}</FieldError>
                </div>
                <div>
                  <Label htmlFor="transferAmount">Transfer amount (₹)</Label>
                  <Input
                    id="transferAmount"
                    type="number"
                    step="0.01"
                    min="0"
                    value={transferAmount}
                    onChange={(e) => setTransferAmount(e.target.value)}
                    error={errors.transferAmount}
                    placeholder="e.g. 65.00"
                  />
                  <FieldError>{errors.transferAmount}</FieldError>
                </div>
                <FieldError>{errors.form}</FieldError>
                <Button type="submit" className="w-full" loading={submitting}>
                  <Search className="h-4 w-4" />
                  Settle trade
                </Button>
              </form>

              <div className="flex items-start gap-2 rounded-lg border border-graphite-100 bg-graphite-50 p-3 text-xs text-graphite-500 dark:border-graphite-800 dark:bg-graphite-800/60 dark:text-graphite-400">
                <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                Settling calls the Settlement service, which records the transfer and computes a SHA-256 hash over
                the trade and transfer details — a cross-service integrity check independent of the Matching
                service's own trade record.
              </div>
            </CardContent>
          </Card>

          <Card className="lg:col-span-3">
            <CardHeader>
              <CardTitle>Settlement record</CardTitle>
            </CardHeader>
            <CardContent>
              {lookupLoading ? (
                <p className="text-sm text-graphite-500 dark:text-graphite-400">Looking up settlement…</p>
              ) : !activeSettlement ? (
                <EmptyState icon={ShieldCheck} title="No settlement yet" description="Settle a trade to see its record here." />
              ) : (
                <div className="space-y-5">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <p className="text-xs font-medium text-graphite-500 dark:text-graphite-400">Settlement #{activeSettlement.settlementId}</p>
                      <p className="text-sm text-graphite-600 dark:text-graphite-300">Trade #{activeSettlement.tradeId}</p>
                    </div>
                    <SettlementStatusBadge status={activeSettlement.settlementStatus} />
                  </div>

                  <div className="grid grid-cols-2 gap-3">
                    <div className="rounded-lg border border-graphite-100 p-3 dark:border-graphite-800">
                      <p className="text-[11px] font-medium uppercase tracking-wide text-graphite-400">Transfer amount</p>
                      <p className="mt-1 text-sm font-semibold text-graphite-900 dark:text-graphite-100">
                        {formatCurrency(activeSettlement.transferAmount)}
                      </p>
                    </div>
                    <div className="rounded-lg border border-graphite-100 p-3 dark:border-graphite-800">
                      <p className="text-[11px] font-medium uppercase tracking-wide text-graphite-400">Completed at</p>
                      <p className="mt-1 text-sm font-semibold text-graphite-900 dark:text-graphite-100">
                        {formatDateTime(activeSettlement.completedAt)}
                      </p>
                    </div>
                  </div>

                  <div>
                    <p className="mb-1.5 flex items-center gap-1.5 text-xs font-medium text-graphite-500 dark:text-graphite-400">
                      <Hash className="h-3.5 w-3.5" />
                      Transaction hash
                    </p>
                    <div className="flex items-center gap-2 rounded-lg bg-graphite-900 px-3 py-2.5 dark:bg-black/40">
                      <code className="flex-1 truncate text-xs text-emerald-400">{truncateHash(activeSettlement.transactionHash)}</code>
                      <button
                        onClick={() => copyHash(activeSettlement.transactionHash)}
                        className="shrink-0 rounded p-1 text-graphite-400 hover:bg-white/10 hover:text-white"
                        aria-label="Copy transaction hash"
                      >
                        <Copy className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>

                  <div className="border-t border-graphite-100 pt-4 dark:border-graphite-800">
                    <div className="flex items-center justify-between">
                      <p className="flex items-center gap-1.5 text-sm font-medium text-graphite-800 dark:text-graphite-200">
                        <FileCheck2 className="h-4 w-4" />
                        Verify transaction integrity
                      </p>
                      <Button size="sm" variant="outline" loading={verifying} onClick={() => handleVerify(activeSettlement)}>
                        Verify
                      </Button>
                    </div>

                    {verifyResult && (
                      <motion.div
                        initial={{ opacity: 0, y: 4 }}
                        animate={{ opacity: 1, y: 0 }}
                        className={
                          verifyResult.verified
                            ? "mt-3 space-y-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 dark:border-emerald-500/20 dark:bg-emerald-500/10"
                            : "mt-3 space-y-2 rounded-lg border border-rose-200 bg-rose-50 p-3 dark:border-rose-500/20 dark:bg-rose-500/10"
                        }
                      >
                        <p
                          className={
                            verifyResult.verified
                              ? "flex items-center gap-1.5 text-xs font-semibold text-emerald-700 dark:text-emerald-400"
                              : "flex items-center gap-1.5 text-xs font-semibold text-rose-700 dark:text-rose-400"
                          }
                        >
                          {verifyResult.verified ? <Check className="h-3.5 w-3.5" /> : <X className="h-3.5 w-3.5" />}
                          {verifyResult.verified ? "Verified — record is intact" : "Hash mismatch — possible tampering"}
                        </p>
                        <p className="truncate text-[11px] text-graphite-500 dark:text-graphite-400">
                          Stored: <span className="font-mono">{truncateHash(verifyResult.storedHash, 8)}</span>
                        </p>
                        <p className="truncate text-[11px] text-graphite-500 dark:text-graphite-400">
                          Recomputed: <span className="font-mono">{truncateHash(verifyResult.recomputedHash, 8)}</span>
                        </p>
                      </motion.div>
                    )}
                  </div>
                </div>
              )}
            </CardContent>
          </Card>
        </div>

        {records.length > 1 && (
          <Card>
            <CardHeader>
              <CardTitle>This session's settlements</CardTitle>
            </CardHeader>
            <CardContent className="p-0">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                      <th className="px-5 py-3 font-medium">Settlement</th>
                      <th className="px-5 py-3 font-medium">Trade</th>
                      <th className="px-5 py-3 font-medium">Amount</th>
                      <th className="px-5 py-3 font-medium">Status</th>
                      <th className="px-5 py-3 font-medium">Completed</th>
                    </tr>
                  </thead>
                  <tbody>
                    {records.map((r) => (
                      <tr key={r.settlementId} className="border-b border-graphite-50 last:border-0 dark:border-graphite-800/60">
                        <td className="px-5 py-3 font-medium text-graphite-900 dark:text-graphite-100">#{r.settlementId}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">#{r.tradeId}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatCurrency(r.transferAmount)}</td>
                        <td className="px-5 py-3"><SettlementStatusBadge status={r.settlementStatus} /></td>
                        <td className="px-5 py-3 text-graphite-500 dark:text-graphite-400">{formatDateTime(r.completedAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>
        )}
      </div>
    </RoleShell>
  );
}
