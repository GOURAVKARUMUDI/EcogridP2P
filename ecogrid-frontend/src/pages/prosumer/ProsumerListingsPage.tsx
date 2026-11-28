import { useMemo, useState } from "react";
import { toast } from "sonner";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import type { NormalizedApiError } from "@/services/api";
import type { Listing } from "@/types";
import { Link } from "react-router-dom";
import { motion } from "framer-motion";
import { Store, Info, Send } from "lucide-react";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { ListingStatusBadge } from "@/components/ui/StatusBadge";
import { Skeleton } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { formatEnergy, formatDateTime, formatPricePerUnit } from "@/utils/format";

export default function ProsumerListingsPage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const listingsQuery = useApiQuery(() => matchingService.sellerListings(prosumerId), [prosumerId]);
  const myListings = useMemo(
    () => [...(listingsQuery.data ?? [])].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()),
    [listingsQuery.data]
  );
  const [pendingCancel, setPendingCancel] = useState<Listing | null>(null);
  const [cancelling, setCancelling] = useState(false);

  async function confirmCancel() {
    if (!pendingCancel) return;
    setCancelling(true);
    try {
      await matchingService.cancelListing(pendingCancel.listingId);
      toast.success("Listing withdrawn");
      setPendingCancel(null);
      listingsQuery.refetch();
    } catch (err) {
      toast.error((err as NormalizedApiError).message || "Could not withdraw listing");
    } finally {
      setCancelling(false);
    }
  }

  return (
    <RoleShell title="My Listings">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">Your listings</h2>
            <p className="text-sm text-graphite-500 dark:text-graphite-400">Energy you've listed on the EcoGrid marketplace</p>
          </div>
          <Button asChild size="sm">
            <Link to="/prosumer/sell">
              <Send className="h-4 w-4" />
              Sell energy
            </Link>
          </Button>
        </div>

        <Card>
          <CardHeader>
            <div>
              <CardTitle className="flex items-center gap-2">
                <Store className="h-4 w-4" />
                Listings
              </CardTitle>
              <CardDescription className="flex items-start gap-1.5">
                <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                All your listings, including filled and withdrawn ones. Withdrawing keeps the record for trade history.
              </CardDescription>
            </div>
          </CardHeader>
          <CardContent className="p-0">
            {listingsQuery.error && !listingsQuery.loading ? (
              <ErrorState message={listingsQuery.error} onRetry={listingsQuery.refetch} />
            ) : listingsQuery.loading ? (
              <div className="space-y-3 p-5">
                {Array.from({ length: 4 }).map((_, i) => (
                  <Skeleton key={i} className="h-10 w-full" />
                ))}
              </div>
            ) : myListings.length === 0 ? (
              <EmptyState
                icon={Store}
                title="No listings yet"
                description="Create a listing to sell your surplus energy on the marketplace."
                action={
                  <Button asChild size="sm" variant="outline">
                    <Link to="/prosumer/sell">Sell energy</Link>
                  </Button>
                }
              />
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
                      <th className="px-5 py-3 font-medium"><span className="sr-only">Actions</span></th>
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
                        <td className="px-5 py-3 font-medium text-graphite-900 dark:text-graphite-100">#{String(l.listingId).slice(0, 8)}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatEnergy(l.energyAmount)}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatEnergy(l.availableAmount)}</td>
                        <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatPricePerUnit(l.pricePerUnit)}</td>
                        <td className="px-5 py-3"><ListingStatusBadge status={l.status} /></td>
                        <td className="px-5 py-3 text-graphite-500 dark:text-graphite-400">{formatDateTime(l.createdAt)}</td>
                        <td className="px-5 py-3 text-right">
                          {(l.status === "ACTIVE" || l.status === "PARTIALLY_FILLED") && (
                            <Button size="sm" variant="outline" onClick={() => setPendingCancel(l)}>
                              Withdraw
                            </Button>
                          )}
                        </td>
                      </motion.tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardContent>
        </Card>
      </div>
      <ConfirmDialog
        open={pendingCancel !== null}
        onClose={() => setPendingCancel(null)}
        onConfirm={confirmCancel}
        loading={cancelling}
        title="Withdraw listing?"
        description={
          pendingCancel
            ? `The unsold ${pendingCancel.availableAmount} kWh will be removed from the marketplace. Trades already matched are not affected.`
            : ""
        }
        confirmLabel="Withdraw listing"
      />
    </RoleShell>
  );
}
