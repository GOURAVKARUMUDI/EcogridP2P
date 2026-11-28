import { useEffect, useMemo, useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { motion } from "framer-motion";
import { Search, ShoppingCart, Zap, IndianRupee, Gauge, Wallet, Radio, Sparkles } from "lucide-react";
import { toast } from "sonner";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Dialog } from "@/components/ui/Dialog";
import { ListingStatusBadge } from "@/components/ui/StatusBadge";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { StatCard } from "@/components/dashboard/StatCard";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { matchingService } from "@/services/matching";
import { telemetryService } from "@/services/telemetry";
import { formatEnergy, formatPricePerUnit, formatCurrency, formatDateTime } from "@/utils/format";
import type { Listing } from "@/types";
import type { NormalizedApiError } from "@/services/api";

type SortKey = "price-asc" | "price-desc" | "newest" | "amount-desc";

export default function BuyerMarketplacePage() {
  const { prosumer } = useAuth();
  const buyerId = prosumer?.prosumerId ?? 0;
  const navigate = useNavigate();

  const listingsQuery = useApiQuery(() => matchingService.listings(), []);
  const tradesQuery = useApiQuery(() => matchingService.trades({ mine: true }), []);
  const telemetryQuery = useApiQuery(() => telemetryService.latest(buyerId), [buyerId]);

  const [search, setSearch] = useState("");
  const [sortKey, setSortKey] = useState<SortKey>("price-asc");
  const [buyListing, setBuyListing] = useState<Listing | null>(null);

  const stats = useMemo(() => {
    const trades = tradesQuery.data ?? [];
    const totalPurchased = trades.reduce((sum, t) => sum + t.energyAmount, 0);
    const activeOrders = trades.filter((t) => t.tradeStatus === "MATCHED" || t.tradeStatus === "TRANSFER").length;
    const avgPrice = trades.length > 0 ? trades.reduce((sum, t) => sum + t.clearingPrice, 0) / trades.length : null;
    const today = new Date().toDateString();
    const todaySpend = trades
      .filter((t) => new Date(t.updatedAt).toDateString() === today)
      .reduce((sum, t) => sum + t.energyAmount * t.clearingPrice, 0);
    return { totalPurchased, activeOrders, avgPrice, todaySpend };
  }, [tradesQuery.data]);

  const filtered = useMemo(() => {
    const listings = listingsQuery.data ?? [];
    let result = listings.filter((l) => l.status === "ACTIVE" || l.status === "PARTIALLY_FILLED");
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      result = result.filter((l) => String(l.sellerId).includes(q) || String(l.listingId).includes(q));
    }
    switch (sortKey) {
      case "price-asc":
        return [...result].sort((a, b) => a.pricePerUnit - b.pricePerUnit);
      case "price-desc":
        return [...result].sort((a, b) => b.pricePerUnit - a.pricePerUnit);
      case "amount-desc":
        return [...result].sort((a, b) => b.availableAmount - a.availableAmount);
      case "newest":
        return [...result].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
    }
  }, [listingsQuery.data, search, sortKey]);

  function handleTraded(tradeId: string | number) {
    setBuyListing(null);
    toast.success(`Trade #${tradeId} matched — track it under Active Trades`);
    listingsQuery.refetch();
    tradesQuery.refetch();
    navigate(`/buyer/trades?tradeId=${tradeId}`);
  }

  return (
    <RoleShell title="Marketplace">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <StatCard
          label="Current demand"
          value={telemetryQuery.data ? formatEnergy(telemetryQuery.data.energyConsumed) : "—"}
          icon={Gauge}
          accent="cyan"
          index={0}
        />
        <StatCard
          label="Total energy purchased"
          value={formatEnergy(stats.totalPurchased)}
          icon={Zap}
          accent="amber"
          index={1}
        />
        <StatCard
          label="Active orders"
          value={String(stats.activeOrders)}
          icon={ShoppingCart}
          accent="amber"
          index={2}
        />
        <StatCard
          label="Avg purchase price"
          value={stats.avgPrice !== null ? formatPricePerUnit(stats.avgPrice) : "—"}
          icon={IndianRupee}
          accent="emerald"
          index={3}
        />
        <StatCard
          label="Today's spending"
          value={formatCurrency(stats.todaySpend)}
          icon={Wallet}
          accent="graphite"
          index={4}
        />
      </div>

      <motion.div
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3, delay: 0.2 }}
        className="mt-4 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs font-medium text-emerald-700 dark:border-emerald-500/20 dark:bg-emerald-500/10 dark:text-emerald-400"
      >
        <span className="flex items-center gap-2">
          <Radio className="h-3.5 w-3.5" />
          Grid status: Stable
        </span>
        <button
          type="button"
          onClick={() => navigate("/buyer/optimizer")}
          className="inline-flex items-center gap-1.5 rounded-md bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white transition hover:bg-emerald-700"
        >
          <Sparkles className="h-3.5 w-3.5" />
          Try Smart Energy Optimizer
        </button>
      </motion.div>

      <div className="mt-6 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-base font-semibold text-graphite-900 dark:text-white">Browse listings</h2>
          <p className="text-xs text-graphite-500 dark:text-graphite-400">
            Active energy listings available for purchase right now.
          </p>
        </div>
        <div className="flex flex-col gap-2 sm:flex-row">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-graphite-400" />
            <Input
              placeholder="Search by listing or seller ID"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="pl-9 sm:w-64"
            />
          </div>
          <Select value={sortKey} onChange={(e) => setSortKey(e.target.value as SortKey)} className="sm:w-48">
            <option value="price-asc">Price: low to high</option>
            <option value="price-desc">Price: high to low</option>
            <option value="amount-desc">Most available</option>
            <option value="newest">Newest first</option>
          </Select>
        </div>
      </div>

      <div className="mt-4">
        {listingsQuery.loading ? (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({ length: 6 }).map((_, i) => (
              <SkeletonCard key={i} />
            ))}
          </div>
        ) : listingsQuery.error ? (
          <ErrorState message={listingsQuery.error} onRetry={listingsQuery.refetch} />
        ) : filtered && filtered.length > 0 ? (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {filtered.map((listing, i) => (
              <motion.div
                key={listing.listingId}
                initial={{ opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.25, delay: i * 0.03 }}
              >
                <Card className="flex h-full flex-col">
                  <CardContent className="flex flex-1 flex-col gap-3">
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-semibold text-graphite-900 dark:text-white">
                        Listing #{listing.listingId}
                      </span>
                      <ListingStatusBadge status={listing.status} />
                    </div>
                    <p className="text-xs text-graphite-500 dark:text-graphite-400">Seller #{listing.sellerId}</p>
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-graphite-500 dark:text-graphite-400">Available</span>
                      <span className="font-medium text-graphite-900 dark:text-white">
                        {formatEnergy(listing.availableAmount)}
                      </span>
                    </div>
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-graphite-500 dark:text-graphite-400">Price</span>
                      <span className="font-medium text-graphite-900 dark:text-white">
                        {formatPricePerUnit(listing.pricePerUnit)}
                      </span>
                    </div>
                    <p className="text-[11px] text-graphite-400">Listed {formatDateTime(listing.createdAt)}</p>
                    <Button className="mt-auto" onClick={() => setBuyListing(listing)}>
                      <ShoppingCart className="h-4 w-4" />
                      Buy energy
                    </Button>
                  </CardContent>
                </Card>
              </motion.div>
            ))}
          </div>
        ) : (
          <Card>
            <EmptyState
              icon={ShoppingCart}
              title="No listings available"
              description="There are no active energy listings matching your search right now."
            />
          </Card>
        )}
      </div>

      <BuyDialog listing={buyListing} onClose={() => setBuyListing(null)} buyerId={buyerId} onTraded={handleTraded} />
    </RoleShell>
  );
}

function BuyDialog({
  listing,
  onClose,
  buyerId,
  onTraded,
}: {
  listing: Listing | null;
  onClose: () => void;
  buyerId: string | number;
  onTraded: (tradeId: string | number) => void;
}) {
  const [amount, setAmount] = useState("");
  const [maxPrice, setMaxPrice] = useState("");
  const [errors, setErrors] = useState<{ amount?: string; maxPrice?: string; form?: string }>({});
  const [submitting, setSubmitting] = useState(false);
  // One key per opened order: retrying the same submit returns the same trade, never a second one.
  const [orderKey, setOrderKey] = useState(() => crypto.randomUUID());

  useEffect(() => {
    if (listing) {
      setOrderKey(crypto.randomUUID());
      setAmount(String(listing.availableAmount));
      setMaxPrice(String(listing.pricePerUnit));
      setErrors({});
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [listing?.listingId]);

  function validate(): boolean {
    const next: typeof errors = {};
    const a = Number(amount);
    const p = Number(maxPrice);
    if (!amount || Number.isNaN(a) || a <= 0) next.amount = "Enter a positive energy amount";
    if (!maxPrice || Number.isNaN(p) || p <= 0) next.maxPrice = "Enter a positive max price";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!validate()) return;
    setSubmitting(true);
    try {
      const trade = await matchingService.match({ buyerId, energyAmount: Number(amount), maxPrice: Number(maxPrice) }, orderKey);
      onTraded(trade.tradeId);
      setOrderKey(crypto.randomUUID());
      setAmount("");
      setMaxPrice("");
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "No matching listing could be found at that price" });
      toast.error(apiError.message || "Purchase failed");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Dialog
      open={Boolean(listing)}
      onClose={onClose}
      title={listing ? `Buy from listing #${listing.listingId}` : "Buy energy"}
      description="We'll match you against the best available price up to your limit."
    >
      <form onSubmit={handleSubmit} noValidate>
        <div className="mb-4">
          <Label>Energy amount (kWh)</Label>
          <Input
            type="number"
            step="0.01"
            min="0"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            error={errors.amount}
          />
          <FieldError>{errors.amount}</FieldError>
        </div>
        <div className="mb-4">
          <Label>Max price per kWh</Label>
          <Input
            type="number"
            step="0.01"
            min="0"
            value={maxPrice}
            onChange={(e) => setMaxPrice(e.target.value)}
            error={errors.maxPrice}
          />
          <FieldError>{errors.maxPrice}</FieldError>
        </div>
        <div className="mb-4 rounded-lg border border-amber-500/30 bg-amber-500/10 px-3 py-2.5 text-xs text-amber-700 dark:text-amber-400">
          The matching engine finds the cheapest available listing at or below your max price — you may pay less
          than this listing's rate.
        </div>
        {errors.form && (
          <div className="mb-4 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2.5 text-sm text-rose-600 dark:text-rose-400">
            {errors.form}
          </div>
        )}
        <Button type="submit" className="w-full" loading={submitting}>
          Confirm purchase
        </Button>
      </form>
    </Dialog>
  );
}
