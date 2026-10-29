import { useMemo, useState } from "react";
import { motion } from "framer-motion";
import { Store, Search } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Input } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { ListingStatusBadge } from "@/components/ui/StatusBadge";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { formatDateTime, formatEnergy, formatPricePerUnit } from "@/utils/format";

type SortKey = "newest" | "price-asc" | "price-desc" | "available-desc";

export default function AdminListingsPage() {
  const { data: listings, loading, error, refetch } = useApiQuery(() => matchingService.listings(), []);
  const [search, setSearch] = useState("");
  const [sort, setSort] = useState<SortKey>("newest");

  const filteredSorted = useMemo(() => {
    if (!listings) return [];
    const term = search.trim().toLowerCase();
    let result = listings;
    if (term) {
      result = result.filter(
        (l) => String(l.listingId).includes(term) || String(l.sellerId).includes(term)
      );
    }
    result = [...result];
    switch (sort) {
      case "price-asc":
        result.sort((a, b) => a.pricePerUnit - b.pricePerUnit);
        break;
      case "price-desc":
        result.sort((a, b) => b.pricePerUnit - a.pricePerUnit);
        break;
      case "available-desc":
        result.sort((a, b) => b.availableAmount - a.availableAmount);
        break;
      case "newest":
      default:
        result.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
        break;
    }
    return result;
  }, [listings, search, sort]);

  return (
    <RoleShell title="Energy Listings">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Marketplace listings</CardTitle>
                <CardDescription>
                  The matching service only exposes active and partially-filled listings — there is no admin
                  endpoint for listings that have already been fully filled or cancelled, so this view is not a
                  full historical ledger.
                </CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center">
                <div className="relative flex-1">
                  <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-graphite-400" />
                  <Input
                    className="pl-9"
                    placeholder="Search by listing ID or seller ID"
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                  />
                </div>
                <div className="w-full sm:w-56">
                  <Select value={sort} onChange={(e) => setSort(e.target.value as SortKey)}>
                    <option value="newest">Newest first</option>
                    <option value="price-asc">Price: low to high</option>
                    <option value="price-desc">Price: high to low</option>
                    <option value="available-desc">Available: most first</option>
                  </Select>
                </div>
              </div>

              {loading && (
                <div className="-mx-5">
                  {Array.from({ length: 6 }).map((_, i) => (
                    <SkeletonRow key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && filteredSorted.length === 0 && (
                <EmptyState icon={Store} title="No listings found" description="Try a different search term." />
              )}

              {!loading && !error && filteredSorted.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                        <th className="pb-3 pr-4 font-medium">Listing ID</th>
                        <th className="pb-3 pr-4 font-medium">Seller ID</th>
                        <th className="pb-3 pr-4 font-medium">Energy Amount</th>
                        <th className="pb-3 pr-4 font-medium">Available</th>
                        <th className="pb-3 pr-4 font-medium">Price / kWh</th>
                        <th className="pb-3 pr-4 font-medium">Status</th>
                        <th className="pb-3 pr-4 font-medium">Created</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredSorted.map((l) => (
                        <tr key={l.listingId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                          <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-graphite-100">#{l.listingId}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">#{l.sellerId}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatEnergy(l.energyAmount)}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatEnergy(l.availableAmount)}</td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatPricePerUnit(l.pricePerUnit)}</td>
                          <td className="py-3 pr-4">
                            <ListingStatusBadge status={l.status} />
                          </td>
                          <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">{formatDateTime(l.createdAt)}</td>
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
    </RoleShell>
  );
}
