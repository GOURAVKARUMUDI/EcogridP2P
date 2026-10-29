import { motion } from "framer-motion";
import { Link } from "react-router-dom";
import {
  Zap,
  ShieldCheck,
  Network,
  ArrowRight,
  Gauge,
  Store,
  ArrowLeftRight,
  CheckCircle2,
  Lock,
  KeyRound,
  Server,
} from "lucide-react";
import { PublicHeader } from "@/components/layout/PublicHeader";
import { Footer } from "@/components/layout/Footer";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { NetworkVisualization } from "@/components/marketing/NetworkVisualization";

const STATS = [
  { label: "Microgrid nodes", value: "128" },
  { label: "kWh traded (demo)", value: "4,820" },
  { label: "Avg. clearing price", value: "₹6.10/kWh" },
  { label: "Settlement integrity", value: "SHA-256" },
];

const HOW_IT_WORKS = [
  {
    icon: Gauge,
    title: "Meter telemetry",
    description: "Minute-level generation and consumption readings stream in from every prosumer's grid node.",
  },
  {
    icon: Store,
    title: "List surplus",
    description: "Prosumers publish surplus energy to the marketplace at a price they choose.",
  },
  {
    icon: ArrowLeftRight,
    title: "Automated matching",
    description: "A real clearing algorithm matches buy orders to the cheapest eligible listings.",
  },
  {
    icon: ShieldCheck,
    title: "Verified settlement",
    description: "Trades settle with a SHA-256 transaction hash — a cryptographically verifiable micro-ledger.",
  },
];

const MARKETPLACE_PREVIEW = [
  { seller: "NODE-NLR-014", amount: "10.0 kWh", price: "₹6.00/kWh", status: "Active" },
  { seller: "NODE-NLR-007", amount: "8.0 kWh", price: "₹5.75/kWh", status: "Active" },
  { seller: "NODE-NLR-022", amount: "5.0 kWh", price: "₹6.50/kWh", status: "Partially filled" },
];

const SECURITY_POINTS = [
  { icon: KeyRound, title: "JWT authentication", description: "Every protected request carries a signed, expiring JWT verified at the Gateway." },
  { icon: Lock, title: "BCrypt password hashing", description: "Passwords are never stored in plaintext and never returned by any API." },
  { icon: Server, title: "Gateway-enforced boundary", description: "One hardened entry point validates every request before it reaches a microservice." },
];

export default function LandingPage() {
  return (
    <div className="min-h-screen bg-white dark:bg-graphite-950">
      <PublicHeader />

      {/* Hero */}
      <section className="relative overflow-hidden border-b border-graphite-200 bg-grid-pattern dark:border-graphite-800">
        <div className="mx-auto grid max-w-7xl items-center gap-12 px-6 py-20 lg:grid-cols-2 lg:py-28">
          <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5 }}>
            <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-medium text-emerald-700 dark:border-emerald-500/20 dark:bg-emerald-500/10 dark:text-emerald-400">
              <Zap className="h-3 w-3" />
              Peer-to-peer renewable energy trading
            </span>
            <h1 className="mt-5 text-balance text-4xl font-extrabold leading-tight tracking-tight text-graphite-900 dark:text-white sm:text-5xl lg:text-6xl">
              Trade Clean Energy.<br />Power Local Communities.
            </h1>
            <p className="mt-5 max-w-lg text-balance text-lg text-graphite-600 dark:text-graphite-300">
              EcoGrid connects renewable energy producers and consumers through secure peer-to-peer
              energy trading — with a real order-matching engine and a cryptographically verifiable
              settlement ledger.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Button size="lg" asChild>
                <Link to="/register">
                  Get started <ArrowRight className="h-4 w-4" />
                </Link>
              </Button>
              <Button size="lg" variant="outline" asChild>
                <Link to="/login">Log in</Link>
              </Button>
            </div>
            <div className="mt-10 flex flex-wrap gap-x-8 gap-y-3 text-sm text-graphite-500 dark:text-graphite-400">
              <span className="flex items-center gap-1.5"><CheckCircle2 className="h-4 w-4 text-emerald-500" /> Eureka service discovery</span>
              <span className="flex items-center gap-1.5"><CheckCircle2 className="h-4 w-4 text-emerald-500" /> API Gateway routing</span>
              <span className="flex items-center gap-1.5"><CheckCircle2 className="h-4 w-4 text-emerald-500" /> JWT-secured endpoints</span>
            </div>
          </motion.div>

          <motion.div
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.6, delay: 0.2 }}
            className="flex justify-center"
          >
            <NetworkVisualization />
          </motion.div>
        </div>
      </section>

      {/* Stats */}
      <section className="border-b border-graphite-200 dark:border-graphite-800">
        <div className="mx-auto grid max-w-7xl grid-cols-2 gap-6 px-6 py-12 sm:grid-cols-4">
          {STATS.map((stat, i) => (
            <motion.div
              key={stat.label}
              initial={{ opacity: 0, y: 8 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.3, delay: i * 0.05 }}
              className="text-center sm:text-left"
            >
              <p className="text-2xl font-bold text-graphite-900 dark:text-white sm:text-3xl">{stat.value}</p>
              <p className="mt-1 text-xs font-medium text-graphite-500 dark:text-graphite-400">{stat.label}</p>
            </motion.div>
          ))}
        </div>
      </section>

      {/* How it works */}
      <section id="how-it-works" className="mx-auto max-w-7xl px-6 py-20">
        <div className="mb-12 max-w-2xl">
          <p className="text-xs font-semibold uppercase tracking-wide text-emerald-600 dark:text-emerald-400">How P2P trading works</p>
          <h2 className="mt-2 text-3xl font-bold tracking-tight text-graphite-900 dark:text-white">
            From meter reading to settled trade
          </h2>
        </div>
        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-4">
          {HOW_IT_WORKS.map((step, i) => (
            <motion.div
              key={step.title}
              initial={{ opacity: 0, y: 12 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.35, delay: i * 0.08 }}
            >
              <Card className="h-full p-6">
                <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600 dark:bg-emerald-500/10 dark:text-emerald-400">
                  <step.icon className="h-5 w-5" />
                </div>
                <p className="mt-4 text-xs font-semibold text-graphite-400">Step {i + 1}</p>
                <h3 className="mt-1 text-base font-semibold text-graphite-900 dark:text-white">{step.title}</h3>
                <p className="mt-2 text-sm text-graphite-500 dark:text-graphite-400">{step.description}</p>
              </Card>
            </motion.div>
          ))}
        </div>
      </section>

      {/* Marketplace preview */}
      <section id="marketplace-preview" className="border-y border-graphite-200 bg-graphite-50 dark:border-graphite-800 dark:bg-graphite-900/40">
        <div className="mx-auto max-w-7xl px-6 py-20">
          <div className="grid gap-12 lg:grid-cols-2 lg:items-center">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wide text-cyan-600 dark:text-cyan-400">Energy marketplace</p>
              <h2 className="mt-2 text-3xl font-bold tracking-tight text-graphite-900 dark:text-white">
                Browse live surplus listings
              </h2>
              <p className="mt-4 max-w-md text-graphite-600 dark:text-graphite-400">
                Every listing reflects a real seller's available surplus and price — filterable by
                price range, energy amount, and grid node status.
              </p>
              <Button className="mt-6" variant="outline" asChild>
                <Link to="/register">Explore the marketplace <ArrowRight className="h-4 w-4" /></Link>
              </Button>
            </div>

            <Card className="overflow-hidden">
              <div className="border-b border-graphite-100 px-5 py-4 dark:border-graphite-800">
                <p className="text-sm font-semibold text-graphite-900 dark:text-white">Active listings</p>
              </div>
              <div className="divide-y divide-graphite-100 dark:divide-graphite-800">
                {MARKETPLACE_PREVIEW.map((listing) => (
                  <div key={listing.seller} className="flex items-center justify-between px-5 py-4">
                    <div>
                      <p className="text-sm font-medium text-graphite-900 dark:text-white">{listing.seller}</p>
                      <p className="text-xs text-graphite-500 dark:text-graphite-400">{listing.amount} available</p>
                    </div>
                    <div className="text-right">
                      <p className="text-sm font-semibold text-emerald-600 dark:text-emerald-400">{listing.price}</p>
                      <p className="text-xs text-graphite-400">{listing.status}</p>
                    </div>
                  </div>
                ))}
              </div>
            </Card>
          </div>
        </div>
      </section>

      {/* Security */}
      <section id="security" className="mx-auto max-w-7xl px-6 py-20">
        <div className="mb-12 max-w-2xl">
          <p className="text-xs font-semibold uppercase tracking-wide text-emerald-600 dark:text-emerald-400">Security</p>
          <h2 className="mt-2 text-3xl font-bold tracking-tight text-graphite-900 dark:text-white">
            Built on a hardened trust boundary
          </h2>
        </div>
        <div className="grid gap-6 md:grid-cols-3">
          {SECURITY_POINTS.map((point, i) => (
            <motion.div
              key={point.title}
              initial={{ opacity: 0, y: 12 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.35, delay: i * 0.08 }}
            >
              <Card className="h-full p-6">
                <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-graphite-900 text-white dark:bg-white dark:text-graphite-900">
                  <point.icon className="h-5 w-5" />
                </div>
                <h3 className="mt-4 text-base font-semibold text-graphite-900 dark:text-white">{point.title}</h3>
                <p className="mt-2 text-sm text-graphite-500 dark:text-graphite-400">{point.description}</p>
              </Card>
            </motion.div>
          ))}
        </div>
      </section>

      {/* Microgrid */}
      <section id="microgrid" className="border-y border-graphite-200 bg-graphite-900 dark:border-graphite-800">
        <div className="mx-auto grid max-w-7xl items-center gap-12 px-6 py-20 lg:grid-cols-2">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-emerald-400">Microgrid architecture</p>
            <h2 className="mt-2 text-3xl font-bold tracking-tight text-white">
              Independently deployable services, one unified grid
            </h2>
            <p className="mt-4 max-w-md text-graphite-300">
              Prosumer, Telemetry, Matching, and Settlement services each own their data and scale
              independently — discovered dynamically through Eureka and routed through a single API
              Gateway with load balancing across instances.
            </p>
          </div>
          <div className="grid grid-cols-2 gap-4">
            {["Prosumer Service", "Telemetry Service", "Matching Service", "Settlement Service"].map((name) => (
              <div key={name} className="rounded-xl border border-white/10 bg-white/5 p-5">
                <Network className="h-5 w-5 text-emerald-400" />
                <p className="mt-3 text-sm font-medium text-white">{name}</p>
                <p className="mt-1 text-xs text-graphite-400">Registered · Healthy</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* CTA */}
      <section className="mx-auto max-w-4xl px-6 py-24 text-center">
        <h2 className="text-balance text-3xl font-bold tracking-tight text-graphite-900 dark:text-white sm:text-4xl">
          Join your local microgrid marketplace
        </h2>
        <p className="mx-auto mt-4 max-w-xl text-graphite-600 dark:text-graphite-400">
          Register as a prosumer or consumer and start trading verified renewable energy today.
        </p>
        <Button size="lg" className="mt-8" asChild>
          <Link to="/register">Create your account <ArrowRight className="h-4 w-4" /></Link>
        </Button>
      </section>

      <Footer />
    </div>
  );
}
