import { useMemo, useState, type FormEvent } from "react";
import { motion } from "framer-motion";
import { Send, TrendingUp, Store, Info } from "lucide-react";
import { toast } from "sonner";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { ListingStatusBadge } from "@/components/ui/StatusBadge";
import { Skeleton } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { telemetryService } from "@/services/telemetry";
import { matchingService } from "@/services/matching";
import { formatEnergy, formatDateTime, formatPricePerUnit } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";

export default function ProsumerSellPage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const latestQuery = useApiQuery(() => telemetryService.latest(prosumerId), [prosumerId]);
  const listingsQuery = useApiQuery(() => matchingService.listings(), []);

  const myListings = useMemo(
    () => (listingsQuery.data ?? []).filter((l) => l.sellerId === prosumerId),
    [listingsQuery.data, prosumerId]
  );

  const surplus = latestQuery.data ? Math.max(latestQuery.data.netSurplus, 0) : 0;

  const [energyAmount, setEnergyAmount] = useState("");
  const [pricePerUnit, setPricePerUnit] = useState("");
  const [errors, setErrors] = useState<{ energyAmount?: string; pricePerUnit?: string; form?: string }>({});
  const [submitting, setSubmitting] = useState(false);

  function validate(): boolean {
    const next: typeof errors = {};
    const amount = Number(energyAmount);
    const price = Number(pricePerUnit);
    if (!energyAmount || Number.isNaN(amount) || amount <= 0) next.energyAmount = "Enter a positive energy amount (kWh)";
    if (!pricePerUnit || Number.isNaN(price) || price <= 0) next.pricePerUnit = "Enter a positive price per kWh";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!validate()) return;
    setSubmitting(true);
    try {
      await matchingService.createListing({
        sellerId: prosumerId,
        energyAmount: Number(energyAmount),
        pricePerUnit: Number(pricePerUnit),
      });
      toast.success("Listing created — your surplus is now on the marketplace");
      setEnergyAmount("");
      setPricePerUnit("");
      setErrors({});
      listingsQuery.refetch();
      latestQuery.refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "Failed to create listing" });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <RoleShell title="Sell Energy">
      <div className="space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">List surplus energy</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">
            Put your generated surplus up for sale on the EcoGrid marketplace
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
          <Card className="lg:col-span-2">
            <CardHeader>
              <div>
                <CardTitle>List surplus energy</CardTitle>
                <CardDescription>
                  {latestQuery.loading
                    ? "Checking your latest surplus…"
                    : `You currently have ${formatEnergy(surplus)} surplus available to list`}
                </CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              <form onSubmit={handleSubmit} className="space-y-4">
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <div>
                    <Label htmlFor="energyAmount">Energy amount (kWh)</Label>
                    <Input
                      id="energyAmount"
                      type="number"
                      step="0.01"
                      min="0"
                      value={energyAmount}
                      onChange={(e) => setEnergyAmount(e.target.value)}
                      error={errors.energyAmount}
                      placeholder="e.g. 10.0"
                    />
                    <FieldError>{errors.energyAmount}</FieldError>
                  </div>
                  <div>
                    <Label htmlFor="pricePerUnit">Price per kWh (₹)</Label>
                    <Input
                      id="pricePerUnit"
                      type="number"
                      step="0.01"
                      min="0"
                      value={pricePerUnit}
                      onChange={(e) => setPricePerUnit(e.target.value)}
                      error={errors.pricePerUnit}
                      placeholder="e.g. 6.50"
                    />
                    <FieldError>{errors.pricePerUnit}</FieldError>
                  </div>
                </div>
                <FieldError>{errors.form}</FieldError>
                <Button type="submit" loading={submitting}>
                  <Send className="h-4 w-4" />
                  Create listing
                </Button>
              </form>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <TrendingUp className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />
                Available surplus
              </CardTitle>
            </CardHeader>
            <CardContent>
              {latestQuery.loading ? (
                <Skeleton className="h-8 w-24" />
              ) : (
                <p className="text-2xl font-bold text-graphite-900 dark:text-white">{formatEnergy(surplus)}</p>
              )}
              <p className="mt-2 flex items-start gap-1.5 text-xs text-graphite-500 dark:text-graphite-400">
                <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                Based on your most recent meter reading. You can list any amount — listings aren't capped to your
                current surplus.
              </p>
            </CardContent>
          </Card>
        </div>

        <Card>
          <CardHeader>
            <div>
              <CardTitle className="flex items-center gap-2">
                <Store className="h-4 w-4" />
                Your active listings
              </CardTitle>
              <CardDescription>Listings you currently have live on the marketplace</CardDescription>
            </div>
          </CardHeader>
          <CardContent className="p-0">
            {listingsQuery.error && !listingsQuery.loading ? (
              <ErrorState message={listingsQuery.error} onRetry={listingsQuery.refetch} />
            ) : listingsQuery.loading ? (
              <div className="space-y-3 p-5">
                {Array.from({ length: 3 }).map((_, i) => (
                  <Skeleton key={i} className="h-10 w-full" />
                ))}
              </div>
            ) : myListings.length === 0 ? (
              <EmptyState icon={Store} title="No active listings" description="Listings you create above will appear here." />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                      <th className="px-5 py-3 font-medium">Listing ID</th>
                      <th className="px-5 py-3 font-medium">Energy amount</th>
                      <th className="px-5 py-3 font-medium">Available</th>
                      <th className="px-5 py-3 font-medium">Price/kWh</th>
                      <th className="px-5 py-3 font-medium">Status</th>
                      <th className="px-5 py-3 font-medium">Created</th>
                    </tr>
                  </thead>
                  <tbody>
                    {myListings.map((l) => (
                      <motion.tr
                        key={l.listingId}
                        initial={{ opacity: 0 }}
                        animate={{ opacity: 1 }}
                        className="border-b border-graphite-50 last:border-0 dark:border-graphite-800/60"
                      >
                        <td className="px-5 py-3 font-medium text-graphite-900 dark:text-graphite-100">#{l.listingId}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatEnergy(l.energyAmount)}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatEnergy(l.availableAmount)}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatPricePerUnit(l.pricePerUnit)}</td>
                        <td className="px-5 py-3"><ListingStatusBadge status={l.status} /></td>
                        <td className="px-5 py-3 text-graphite-500 dark:text-graphite-400">{formatDateTime(l.createdAt)}</td>
                      </motion.tr>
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
