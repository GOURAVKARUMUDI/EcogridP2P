import { Zap } from "lucide-react";

export function Footer() {
  return (
    <footer className="border-t border-graphite-200 bg-white dark:border-graphite-800 dark:bg-graphite-950">
      <div className="mx-auto max-w-7xl px-6 py-12">
        <div className="grid gap-10 md:grid-cols-4">
          <div>
            <div className="flex items-center gap-2">
              <div className="flex h-7 w-7 items-center justify-center rounded-lg bg-emerald-600 text-white">
                <Zap className="h-3.5 w-3.5" fill="currentColor" />
              </div>
              <span className="text-sm font-bold text-graphite-900 dark:text-white">EcoGrid</span>
            </div>
            <p className="mt-3 max-w-xs text-sm text-graphite-500 dark:text-graphite-400">
              Trade clean energy. Power local communities.
            </p>
          </div>

          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-graphite-400">Platform</p>
            <ul className="mt-3 space-y-2 text-sm text-graphite-600 dark:text-graphite-400">
              <li><a href="#how-it-works" className="hover:text-emerald-600">How it works</a></li>
              <li><a href="#marketplace-preview" className="hover:text-emerald-600">Marketplace</a></li>
              <li><a href="#security" className="hover:text-emerald-600">Security</a></li>
            </ul>
          </div>

          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-graphite-400">Architecture</p>
            <ul className="mt-3 space-y-2 text-sm text-graphite-600 dark:text-graphite-400">
              <li>Spring Boot microservices</li>
              <li>Netflix Eureka discovery</li>
              <li>Spring Cloud Gateway</li>
              <li>JWT authentication</li>
            </ul>
          </div>

          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-graphite-400">Academic project</p>
            <p className="mt-3 text-sm text-graphite-600 dark:text-graphite-400">
              EcoGrid is an academic demonstration of a decentralized renewable-energy P2P trading platform.
              Trade and settlement data shown in demo mode is illustrative, not real market activity.
            </p>
          </div>
        </div>

        <div className="mt-10 border-t border-graphite-100 pt-6 text-xs text-graphite-400 dark:border-graphite-800">
          © {new Date().getFullYear()} EcoGrid P2P. Academic enterprise architecture demonstration.
        </div>
      </div>
    </footer>
  );
}
