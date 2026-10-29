import { Link, useNavigate } from "react-router-dom";
import { Moon, Sun, Zap } from "lucide-react";
import { useTheme } from "@/context/ThemeContext";
import { useAuth } from "@/context/AuthContext";
import { Button } from "@/components/ui/Button";
import { roleHomePath } from "@/routes/roleHome";

export function PublicHeader() {
  const { theme, toggleTheme } = useTheme();
  const { isAuthenticated, prosumer } = useAuth();
  const navigate = useNavigate();

  return (
    <header className="sticky top-0 z-40 border-b border-graphite-200/70 bg-white/70 backdrop-blur-md dark:border-graphite-800/70 dark:bg-graphite-950/70">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-6">
        <Link to="/" className="flex items-center gap-2">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-emerald-600 text-white">
            <Zap className="h-4 w-4" fill="currentColor" />
          </div>
          <span className="text-base font-bold tracking-tight text-graphite-900 dark:text-white">EcoGrid</span>
        </Link>

        <nav className="hidden items-center gap-8 text-sm font-medium text-graphite-600 dark:text-graphite-300 md:flex">
          <a href="#how-it-works" className="hover:text-graphite-900 dark:hover:text-white">How it works</a>
          <a href="#marketplace-preview" className="hover:text-graphite-900 dark:hover:text-white">Marketplace</a>
          <a href="#security" className="hover:text-graphite-900 dark:hover:text-white">Security</a>
          <a href="#microgrid" className="hover:text-graphite-900 dark:hover:text-white">Microgrid</a>
        </nav>

        <div className="flex items-center gap-2">
          <button
            onClick={toggleTheme}
            aria-label="Toggle theme"
            className="flex h-9 w-9 items-center justify-center rounded-lg text-graphite-500 hover:bg-graphite-100 dark:text-graphite-400 dark:hover:bg-graphite-800"
          >
            {theme === "dark" ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </button>
          {isAuthenticated && prosumer ? (
            <Button size="sm" onClick={() => navigate(roleHomePath(prosumer.role))}>
              Go to dashboard
            </Button>
          ) : (
            <>
              <Button variant="ghost" size="sm" onClick={() => navigate("/login")}>
                Log in
              </Button>
              <Button size="sm" onClick={() => navigate("/register")}>
                Get started
              </Button>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
