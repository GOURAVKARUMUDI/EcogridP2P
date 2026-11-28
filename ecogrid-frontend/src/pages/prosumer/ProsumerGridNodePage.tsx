import { MapPin, Mail, User2, Zap, Gauge, Clock } from "lucide-react";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { GridNodeStatusBadge, ProsumerStatusBadge, RoleBadge } from "@/components/ui/StatusBadge";
import { Skeleton } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { telemetryService } from "@/services/telemetry";
import { deriveGridNodeStatus } from "@/utils/gridNodes";
import { formatEnergy, formatDateTime } from "@/utils/format";

function ProfileRow({ label, value, icon: Icon }: { label: string; value: React.ReactNode; icon: typeof Zap }) {
  return (
    <div className="flex items-center justify-between gap-4 border-b border-graphite-50 py-3.5 last:border-0 dark:border-graphite-800/60">
      <span className="flex items-center gap-2 text-sm text-graphite-500 dark:text-graphite-400">
        <Icon className="h-4 w-4" />
        {label}
      </span>
      <span className="text-sm font-medium text-graphite-900 dark:text-graphite-100">{value}</span>
    </div>
  );
}

export default function ProsumerGridNodePage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const latestQuery = useApiQuery(() => telemetryService.latest(prosumerId), [prosumerId]);
  const latest = latestQuery.data;
  const status = deriveGridNodeStatus(latest?.recordedAt ?? null);

  return (
    <RoleShell title="My Grid Node">
      <div className="space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">My grid node</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">Your registered node and its live status</p>
        </div>

        {latestQuery.error && !latestQuery.loading ? (
          <ErrorState message={latestQuery.error} onRetry={latestQuery.refetch} />
        ) : (
          <Card className="mx-auto max-w-2xl">
            <CardHeader>
              <div className="flex w-full items-start justify-between gap-4">
                <div className="flex items-center gap-3">
                  <div className="flex h-11 w-11 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600 dark:bg-emerald-500/10 dark:text-emerald-400">
                    <MapPin className="h-5 w-5" />
                  </div>
                  <div>
                    <CardTitle className="text-base">{prosumer?.gridNodeId}</CardTitle>
                    <CardDescription>Grid node ID</CardDescription>
                  </div>
                </div>
                {latestQuery.loading ? <Skeleton className="h-6 w-20 rounded-full" /> : <GridNodeStatusBadge status={status} />}
              </div>
            </CardHeader>
            <CardContent>
              <div className="divide-y divide-graphite-50 dark:divide-graphite-800/60">
                <ProfileRow label="Owner" value={prosumer?.name} icon={User2} />
                <ProfileRow label="Email" value={prosumer?.email} icon={Mail} />
                <ProfileRow label="Role" value={prosumer ? <RoleBadge role={prosumer.role} /> : "—"} icon={User2} />
                <ProfileRow label="Account status" value={prosumer ? <ProsumerStatusBadge status={prosumer.status} /> : "—"} icon={User2} />
                <ProfileRow
                  label="Last reading"
                  value={latestQuery.loading ? <Skeleton className="h-4 w-24" /> : latest ? formatDateTime(latest.recordedAt) : "No readings yet"}
                  icon={Clock}
                />
                <ProfileRow
                  label="Latest generated"
                  value={latestQuery.loading ? <Skeleton className="h-4 w-16" /> : latest ? formatEnergy(latest.energyGenerated) : "—"}
                  icon={Zap}
                />
                <ProfileRow
                  label="Latest consumed"
                  value={latestQuery.loading ? <Skeleton className="h-4 w-16" /> : latest ? formatEnergy(latest.energyConsumed) : "—"}
                  icon={Gauge}
                />
              </div>
            </CardContent>
          </Card>
        )}
      </div>
    </RoleShell>
  );
}
