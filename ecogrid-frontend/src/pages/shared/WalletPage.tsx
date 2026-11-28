import { useState, type FormEvent } from "react";
import { Wallet as WalletIcon, Info, ArrowDownLeft, ArrowUpRight, PlusCircle } from "lucide-react";
import { toast } from "sonner";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Badge } from "@/components/ui/Badge";
import { Skeleton } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useApiQuery } from "@/hooks/useApiQuery";
import { walletService } from "@/services/wallet";
import { formatCurrency, formatDateTime } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { WalletTransactionType } from "@/types";

const TYPE_STYLE: Record<WalletTransactionType, { label: string; variant: "emerald" | "rose" | "cyan" }> = {
  DEPOSIT: { label: "Deposit", variant: "cyan" },
  CREDIT: { label: "Received", variant: "emerald" },
  DEBIT: { label: "Paid", variant: "rose" },
};

/**
 * Simulated wallet shared by PROSUMER and BUYER. Balances are demo money:
 * settling a trade debits the buyer and credits the seller on the server.
 */
export default function WalletPage() {
  const balanceQuery = useApiQuery(() => walletService.balance(), []);
  const ledgerQuery = useApiQuery(() => walletService.transactions(0, 25), []);
  const [amount, setAmount] = useState("");
  const [error, setError] = useState<string | undefined>();
  const [submitting, setSubmitting] = useState(false);

  async function handleDeposit(e: FormEvent) {
    e.preventDefault();
    const value = Number(amount);
    if (!amount || Number.isNaN(value) || value < 1 || value > 100000) {
      setError("Enter an amount between ₹1 and ₹1,00,000");
      return;
    }
    setError(undefined);
    setSubmitting(true);
    try {
      await walletService.deposit(value);
      toast.success(`Added ${formatCurrency(value)} (simulated)`);
      setAmount("");
      balanceQuery.refetch();
      ledgerQuery.refetch();
    } catch (err) {
      setError((err as NormalizedApiError).message || "Deposit failed");
    } finally {
      setSubmitting(false);
    }
  }

  const rows = ledgerQuery.data?.content ?? [];

  return (
    <RoleShell title="Wallet">
      <div className="space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">Wallet</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">
            Your simulated EcoGrid balance and every payment in or out
          </p>
        </div>

        <div className="flex items-start gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800 dark:border-amber-500/20 dark:bg-amber-500/10 dark:text-amber-300">
          <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
          Simulated money for demonstration. No bank or payment provider is connected, and trades do not move
          physical electricity.
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <WalletIcon className="h-4 w-4" />
                Balance
              </CardTitle>
            </CardHeader>
            <CardContent>
              {balanceQuery.error && !balanceQuery.loading ? (
                <ErrorState message={balanceQuery.error} onRetry={balanceQuery.refetch} />
              ) : balanceQuery.loading || !balanceQuery.data ? (
                <Skeleton className="h-9 w-40" />
              ) : (
                <p className="text-3xl font-semibold text-graphite-900 dark:text-white">
                  {formatCurrency(balanceQuery.data.balance)}
                </p>
              )}
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader>
              <div>
                <CardTitle>Add funds</CardTitle>
                <CardDescription>Top up before buying. Settling a trade charges kWh × price.</CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              <form onSubmit={handleDeposit} className="flex flex-col gap-3 sm:flex-row sm:items-start">
                <div className="flex-1">
                  <Label htmlFor="depositAmount" className="sr-only">Amount (₹)</Label>
                  <Input
                    id="depositAmount"
                    type="number"
                    step="0.01"
                    min="1"
                    max="100000"
                    value={amount}
                    onChange={(e) => setAmount(e.target.value)}
                    placeholder="Amount in ₹, e.g. 500"
                    error={error}
                  />
                  <FieldError>{error}</FieldError>
                </div>
                <Button type="submit" loading={submitting}>
                  <PlusCircle className="h-4 w-4" />
                  Add simulated funds
                </Button>
              </form>
            </CardContent>
          </Card>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Ledger</CardTitle>
          </CardHeader>
          <CardContent className="p-0">
            {ledgerQuery.error && !ledgerQuery.loading ? (
              <ErrorState message={ledgerQuery.error} onRetry={ledgerQuery.refetch} />
            ) : ledgerQuery.loading ? (
              <div className="space-y-3 p-5">
                {Array.from({ length: 4 }).map((_, i) => (
                  <Skeleton key={i} className="h-10 w-full" />
                ))}
              </div>
            ) : rows.length === 0 ? (
              <EmptyState icon={WalletIcon} title="No wallet activity yet" description="Deposits and trade payments appear here." />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                      <th className="px-5 py-3 font-medium">When</th>
                      <th className="px-5 py-3 font-medium">Type</th>
                      <th className="px-5 py-3 font-medium">Amount</th>
                      <th className="px-5 py-3 font-medium">Balance after</th>
                      <th className="px-5 py-3 font-medium">Details</th>
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((tx) => (
                      <tr key={tx.transactionId} className="border-b border-graphite-50 last:border-0 dark:border-graphite-800/60">
                        <td className="px-5 py-3 text-graphite-500 dark:text-graphite-400">{formatDateTime(tx.createdAt)}</td>
                        <td className="px-5 py-3">
                          <Badge variant={TYPE_STYLE[tx.type].variant}>{TYPE_STYLE[tx.type].label}</Badge>
                        </td>
                        <td className="px-5 py-3 font-medium text-graphite-900 dark:text-graphite-100">
                          <span className="inline-flex items-center gap-1">
                            {tx.type === "DEBIT" ? <ArrowUpRight className="h-3.5 w-3.5 text-rose-500" /> : <ArrowDownLeft className="h-3.5 w-3.5 text-emerald-500" />}
                            {tx.type === "DEBIT" ? "−" : "+"}
                            {formatCurrency(tx.amount)}
                          </span>
                        </td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatCurrency(tx.balanceAfter)}</td>
                        <td className="px-5 py-3 text-graphite-500 dark:text-graphite-400">
                          {tx.description}
                          {tx.tradeId && <span className="ml-1 font-mono text-xs">· trade {String(tx.tradeId).slice(0, 8)}</span>}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardContent>
        </Card>
      </div>
    </RoleShell>
  );
}
