import { motion } from "framer-motion";
import { Settings, Info, KeyRound, ShieldAlert, FlaskConical, Wrench } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

const GATEWAY_ROUTES: { path: string; target: string }[] = [
  { path: "/api/auth/**", target: "lb://prosumer-service" },
  { path: "/api/prosumers/**", target: "lb://prosumer-service" },
  { path: "/api/telemetry/**", target: "lb://telemetry-service" },
  { path: "/api/matching/**", target: "lb://matching-service" },
  { path: "/api/settlement/**", target: "lb://settlement-service" },
  { path: "/api/wallet/**", target: "lb://settlement-service" },
  { path: "/api/admin/**", target: "api-gateway (local)" },
];

export default function AdminSystemConfigPage() {
  return (
    <RoleShell title="System Configuration">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <div className="flex items-start gap-3 rounded-xl border border-cyan-500/20 bg-cyan-500/5 px-4 py-3 text-sm text-cyan-700 dark:text-cyan-400">
            <Info className="mt-0.5 h-4 w-4 shrink-0" />
            <p>
              This is a <strong>read-only reference and operations summary</strong> — there is no backend endpoint
              to persist configuration changes, so nothing on this page is an editable settings form.
            </p>
          </div>
        </motion.div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.05 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>API Gateway</CardTitle>
                <CardDescription>The single point of contact this frontend talks to — every request is routed through it</CardDescription>
              </div>
              <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-cyan-50 text-cyan-600 dark:bg-cyan-500/10 dark:text-cyan-400">
                <Settings className="h-4 w-4" />
              </div>
            </CardHeader>
            <CardContent>
              <p className="text-xs font-medium uppercase tracking-wide text-graphite-400">Base URL</p>
              <p className="mt-1 rounded-lg bg-graphite-50 px-3 py-2 font-mono text-sm text-graphite-800 dark:bg-graphite-800 dark:text-graphite-200">
                {API_BASE_URL}
              </p>
            </CardContent>
          </Card>
        </motion.div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.1 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Gateway routes</CardTitle>
                <CardDescription>Each path is load-balanced to its Eureka-registered service instance</CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                      <th className="pb-3 pr-4 font-medium">Path</th>
                      <th className="pb-3 pr-4 font-medium">Target</th>
                    </tr>
                  </thead>
                  <tbody>
                    {GATEWAY_ROUTES.map((route) => (
                      <tr key={route.path} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                        <td className="py-2.5 pr-4 font-mono text-xs text-graphite-800 dark:text-graphite-200">{route.path}</td>
                        <td className="py-2.5 pr-4 font-mono text-xs text-graphite-500 dark:text-graphite-400">{route.target}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>
        </motion.div>

        <div className="grid gap-6 lg:grid-cols-2">
          <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.15 }}>
            <Card className="h-full">
              <CardHeader>
                <div>
                  <CardTitle>JWT signing</CardTitle>
                  <CardDescription>Authentication token configuration</CardDescription>
                </div>
                <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-cyan-50 text-cyan-600 dark:bg-cyan-500/10 dark:text-cyan-400">
                  <KeyRound className="h-4 w-4" />
                </div>
              </CardHeader>
              <CardContent className="space-y-1.5 text-sm text-graphite-600 dark:text-graphite-400">
                <p>Algorithm: <span className="font-medium text-graphite-900 dark:text-graphite-100">HS256</span></p>
                <p>Claims: <span className="font-mono text-xs">iss, aud, sub, prosumerId, role, iat, exp</span></p>
                <p>The signing secret is read from server-side environment configuration and is never exposed to the client.</p>
              </CardContent>
            </Card>
          </motion.div>

          <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.2 }}>
            <Card className="h-full">
              <CardHeader>
                <div>
                  <CardTitle>CORS policy</CardTitle>
                  <CardDescription>Cross-origin access configured at the Gateway</CardDescription>
                </div>
                <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400">
                  <ShieldAlert className="h-4 w-4" />
                </div>
              </CardHeader>
              <CardContent className="text-sm text-graphite-600 dark:text-graphite-400">
                <p>
                  In production, only the configured frontend origin is allowed — <code className="font-mono text-xs">*</code>{" "}
                  is never permitted. Allowed origins are set via <code className="font-mono text-xs">CORS_ALLOWED_ORIGINS</code>.
                </p>
              </CardContent>
            </Card>
          </motion.div>
        </div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.25 }}>
          <div className="flex items-start gap-3 rounded-xl border border-amber-500/20 bg-amber-500/5 px-4 py-3 text-sm text-amber-700 dark:text-amber-400">
            <FlaskConical className="mt-0.5 h-4 w-4 shrink-0" />
            <p>
              <strong>Demo mode:</strong> seed accounts (one per role) are DEMO DATA only, loaded for local/demo
              environments. They are never mixed with production data.
            </p>
          </div>
        </motion.div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Build info</CardTitle>
                <CardDescription>This frontend build</CardDescription>
              </div>
              <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-graphite-100 text-graphite-600 dark:bg-graphite-800 dark:text-graphite-300">
                <Wrench className="h-4 w-4" />
              </div>
            </CardHeader>
            <CardContent className="text-sm text-graphite-600 dark:text-graphite-400">
              <p>Mode: <span className="font-mono text-xs font-medium text-graphite-900 dark:text-graphite-100">{import.meta.env.MODE}</span></p>
            </CardContent>
          </Card>
        </motion.div>
      </div>
    </RoleShell>
  );
}
