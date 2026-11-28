import { useState, type ReactNode } from "react";
import { NavLink, useNavigate } from "react-router-dom";
import { Moon, Sun, LogOut, ChevronDown, User, Zap, ShieldCheck, Radar, Menu, X } from "lucide-react";
import { cn } from "@/utils/cn";
import { useAuth } from "@/context/AuthContext";
import { useTheme } from "@/context/ThemeContext";
import { initials } from "@/utils/format";
import { NAV_BY_ROLE } from "@/config/nav";
import type { Role } from "@/types";

/**
 * One shell, four looks. This is deliberately a single component rather than
 * four copy-pasted layouts: the nav items, accent color, background
 * treatment, and role badge all key off `role`, so a PROSUMER and a BUYER
 * signing in land on visibly different consoles (different nav, different
 * accent, dark "control room" for OPERATOR vs light "marketplace" for
 * BUYER) without four near-identical files to keep in sync.
 */
interface RoleTheme {
  badge: string;
  tagline: string;
  dark: boolean;
  gridBg: boolean;
  brandIcon: typeof Zap;
  activeClass: string;
  brandBgClass: string;
  badgeClass: string;
  ringClass: string;
}

const ROLE_THEME: Record<Role, RoleTheme> = {
  ADMIN: {
    badge: "Admin Console",
    tagline: "Enterprise control center",
    dark: true,
    gridBg: false,
    brandIcon: ShieldCheck,
    activeClass: "bg-cyan-500/15 text-cyan-300",
    brandBgClass: "bg-cyan-600",
    badgeClass: "border-cyan-500/30 bg-cyan-500/10 text-cyan-300",
    ringClass: "focus-visible:ring-cyan-500",
  },
  OPERATOR: {
    badge: "Operator Control Room",
    tagline: "Live grid operations",
    dark: true,
    gridBg: true,
    brandIcon: Radar,
    activeClass: "bg-cyan-500/15 text-cyan-300",
    brandBgClass: "bg-cyan-600",
    badgeClass: "border-cyan-500/30 bg-cyan-500/10 text-cyan-300",
    ringClass: "focus-visible:ring-cyan-500",
  },
  PROSUMER: {
    badge: "Prosumer",
    tagline: "Personal energy management",
    dark: false,
    gridBg: false,
    brandIcon: Zap,
    activeClass: "bg-emerald-50 text-emerald-700 dark:bg-emerald-500/10 dark:text-emerald-400",
    brandBgClass: "bg-emerald-600",
    badgeClass: "border-emerald-200 bg-emerald-50 text-emerald-700 dark:border-emerald-500/20 dark:bg-emerald-500/10 dark:text-emerald-400",
    ringClass: "focus-visible:ring-emerald-500",
  },
  BUYER: {
    badge: "Energy Marketplace",
    tagline: "Buy clean energy, directly",
    dark: false,
    gridBg: false,
    brandIcon: Zap,
    activeClass: "bg-amber-500/10 text-amber-700 dark:text-amber-400",
    brandBgClass: "bg-amber-500",
    badgeClass: "border-amber-500/30 bg-amber-500/10 text-amber-700 dark:text-amber-400",
    ringClass: "focus-visible:ring-amber-500",
  },
};

export function RoleShell({ title, children }: { title: string; children: ReactNode }) {
  const { prosumer, logout } = useAuth();
  const role = prosumer?.role ?? "PROSUMER";
  const theme = ROLE_THEME[role];
  const navItems = NAV_BY_ROLE[role];
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const { theme: colorMode, toggleTheme } = useTheme();

  function handleLogout(e?: React.MouseEvent) {
    if (e) {
      e.preventDefault();
      e.stopPropagation();
    }
    setMenuOpen(false);
    logout();
    navigate("/login", { replace: true });
  }

  return (
    <div className={cn("flex min-h-screen", theme.dark ? "bg-graphite-950" : "bg-graphite-50 dark:bg-graphite-950")}>
      {theme.gridBg && <div className="pointer-events-none fixed inset-0 bg-grid-pattern opacity-[0.06]" />}

      {mobileNavOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-black/50 backdrop-blur-xs" onClick={() => setMobileNavOpen(false)} />
          <aside
            className={cn(
              "relative z-10 flex w-64 max-w-[80vw] flex-col border-r shadow-xl",
              theme.dark ? "border-graphite-800 bg-graphite-900" : "border-graphite-200 bg-white dark:border-graphite-800 dark:bg-graphite-900"
            )}
          >
            <div className={cn("flex h-16 items-center justify-between border-b px-4", theme.dark ? "border-graphite-800" : "border-graphite-200 dark:border-graphite-800")}>
              <div className="flex items-center gap-2 min-w-0">
                <div className={cn("flex h-8 w-8 items-center justify-center rounded-lg text-white", theme.brandBgClass)}>
                  <theme.brandIcon className="h-4 w-4" />
                </div>
                <span className={cn("truncate text-sm font-bold", theme.dark ? "text-white" : "text-graphite-900 dark:text-white")}>
                  EcoGrid
                </span>
              </div>
              <button
                type="button"
                onClick={() => setMobileNavOpen(false)}
                aria-label="Close navigation menu"
                className={cn(
                  "flex h-8 w-8 items-center justify-center rounded-lg",
                  theme.dark ? "text-graphite-400 hover:bg-graphite-800" : "text-graphite-500 hover:bg-graphite-100 dark:text-graphite-400 dark:hover:bg-graphite-800"
                )}
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
              {navItems.map(({ to, label, icon: Icon }) => (
                <NavLink
                  key={to}
                  to={to}
                  onClick={() => setMobileNavOpen(false)}
                  className={({ isActive }) =>
                    cn(
                      "flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors",
                      isActive
                        ? theme.activeClass
                        : theme.dark
                        ? "text-graphite-400 hover:bg-graphite-800 hover:text-graphite-100"
                        : "text-graphite-600 hover:bg-graphite-100 hover:text-graphite-900 dark:text-graphite-400 dark:hover:bg-graphite-800 dark:hover:text-graphite-100"
                    )
                  }
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span className="truncate">{label}</span>
                </NavLink>
              ))}
            </nav>
            <div className={cn("border-t p-3", theme.dark ? "border-graphite-800" : "border-graphite-200 dark:border-graphite-800")}>
              <button
                type="button"
                onClick={handleLogout}
                className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium text-rose-600 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-500/10"
              >
                <LogOut className="h-4 w-4 shrink-0" />
                <span>Log out</span>
              </button>
            </div>
          </aside>
        </div>
      )}

      <aside
        className={cn(
          "relative hidden w-64 shrink-0 flex-col border-r lg:flex",
          theme.dark ? "border-graphite-800 bg-graphite-900" : "border-graphite-200 bg-white dark:border-graphite-800 dark:bg-graphite-900"
        )}
      >
        <div className={cn("flex h-16 items-center gap-2 border-b px-6", theme.dark ? "border-graphite-800" : "border-graphite-200 dark:border-graphite-800")}>
          <div className={cn("flex h-8 w-8 items-center justify-center rounded-lg text-white", theme.brandBgClass)}>
            <theme.brandIcon className="h-4 w-4" />
          </div>
          <div className="min-w-0">
            <span className={cn("block truncate text-sm font-bold leading-tight tracking-tight", theme.dark ? "text-white" : "text-graphite-900 dark:text-white")}>
              EcoGrid
            </span>
            <span className={cn("block truncate text-[10px] font-medium uppercase tracking-wider", theme.dark ? "text-graphite-500" : "text-graphite-400")}>
              {theme.badge}
            </span>
          </div>
        </div>

        <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-5">
          {navItems.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                cn(
                  "flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors",
                  isActive
                    ? theme.activeClass
                    : theme.dark
                    ? "text-graphite-400 hover:bg-graphite-800 hover:text-graphite-100"
                    : "text-graphite-600 hover:bg-graphite-100 hover:text-graphite-900 dark:text-graphite-400 dark:hover:bg-graphite-800 dark:hover:text-graphite-100"
                )
              }
            >
              <Icon className="h-4 w-4 shrink-0" />
              <span className="truncate">{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className={cn("border-t p-3 space-y-2", theme.dark ? "border-graphite-800" : "border-graphite-200 dark:border-graphite-800")}>
          <button
            type="button"
            onClick={handleLogout}
            className={cn(
              "flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors",
              "text-rose-600 hover:bg-rose-50 hover:text-rose-700 dark:text-rose-400 dark:hover:bg-rose-500/10 dark:hover:text-rose-300"
            )}
            title="Log out of EcoGrid"
            aria-label="Log out"
          >
            <LogOut className="h-4 w-4 shrink-0" />
            <span className="truncate">Log out</span>
          </button>
          <div className={cn("flex items-center gap-2 rounded-lg border px-3 py-2 text-xs font-medium", theme.badgeClass)}>
            <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
            {theme.tagline}
          </div>
        </div>
      </aside>

      <div className="relative flex min-w-0 flex-1 flex-col">
        <header
          className={cn(
            "relative z-30 flex h-16 items-center justify-between border-b px-4 backdrop-blur-sm sm:px-6",
            theme.dark ? "border-graphite-800 bg-graphite-900/80" : "border-graphite-200 bg-white/80 dark:border-graphite-800 dark:bg-graphite-900/80"
          )}
        >
          <div className="flex min-w-0 items-center gap-2">
            <button
              type="button"
              onClick={() => setMobileNavOpen(true)}
              aria-label="Open navigation menu"
              className={cn(
                "flex h-9 w-9 items-center justify-center rounded-lg lg:hidden focus-visible:outline-none focus-visible:ring-2",
                theme.ringClass,
                theme.dark ? "text-graphite-300 hover:bg-graphite-800" : "text-graphite-600 hover:bg-graphite-100 dark:text-graphite-300 dark:hover:bg-graphite-800"
              )}
            >
              <Menu className="h-5 w-5" />
            </button>
            <h1 className={cn("truncate text-base font-semibold sm:text-lg", theme.dark ? "text-white" : "text-graphite-900 dark:text-white")}>{title}</h1>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={toggleTheme}
              aria-label="Toggle theme"
              className={cn(
                "flex h-9 w-9 items-center justify-center rounded-lg focus-visible:outline-none focus-visible:ring-2",
                theme.ringClass,
                theme.dark ? "text-graphite-400 hover:bg-graphite-800" : "text-graphite-500 hover:bg-graphite-100 dark:text-graphite-400 dark:hover:bg-graphite-800"
              )}
            >
              {colorMode === "dark" ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>

            <div className="relative">
              <button
                type="button"
                onClick={() => setMenuOpen((v) => !v)}
                className={cn(
                  "flex items-center gap-2 rounded-lg py-1.5 pl-1.5 pr-2.5",
                  theme.dark ? "hover:bg-graphite-800" : "hover:bg-graphite-100 dark:hover:bg-graphite-800"
                )}
                aria-label="User menu"
              >
                <div className={cn("flex h-7 w-7 items-center justify-center rounded-full text-xs font-semibold text-white", theme.brandBgClass)}>
                  {prosumer ? initials(prosumer.name) : <User className="h-3.5 w-3.5" />}
                </div>
                <span className={cn("hidden text-sm font-medium sm:inline", theme.dark ? "text-graphite-200" : "text-graphite-700 dark:text-graphite-200")}>
                  {prosumer?.name ?? "Account"}
                </span>
                <ChevronDown className="h-3.5 w-3.5 text-graphite-400" />
              </button>

              {menuOpen && (
                <>
                  <div className="fixed inset-0 z-10" onClick={() => setMenuOpen(false)} />
                  <div className="absolute right-0 top-full z-20 mt-2 w-60 rounded-lg border border-graphite-200 bg-white p-1.5 shadow-lg dark:border-graphite-700 dark:bg-graphite-850">
                    <div className="border-b border-graphite-100 px-3 py-2 dark:border-graphite-700">
                      <p className="truncate text-sm font-medium text-graphite-900 dark:text-graphite-100">{prosumer?.email}</p>
                      <p className="mt-0.5 flex items-center gap-1.5 text-xs text-graphite-500 dark:text-graphite-400">
                        <span className="rounded bg-graphite-100 px-1.5 py-0.5 font-semibold uppercase tracking-wide dark:bg-graphite-800">{role}</span>
                        {prosumer?.gridNodeId}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={handleLogout}
                      className="mt-1 flex w-full items-center gap-2 rounded-md px-3 py-2 text-sm text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-500/10"
                      aria-label="Log out"
                    >
                      <LogOut className="h-4 w-4" />
                      Log out
                    </button>
                  </div>
                </>
              )}
            </div>
          </div>
        </header>

        <main className="relative flex-1 overflow-y-auto p-4 sm:p-6">{children}</main>
      </div>
    </div>
  );
}
