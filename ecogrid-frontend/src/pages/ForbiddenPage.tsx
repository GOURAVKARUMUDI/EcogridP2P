import { Link } from "react-router-dom";
import { motion } from "framer-motion";
import { ShieldAlert, ArrowLeft, LogOut } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useAuth } from "@/context/AuthContext";
import { roleHomePath } from "@/routes/roleHome";

/**
 * Reached when a signed-in user's role isn't allowed on the route they typed
 * or clicked to. This page is a courtesy — the real reason they can't see
 * that data is that the backend independently rejects the request for their
 * role, no matter how they got there.
 */
export default function ForbiddenPage() {
  const { prosumer, logout } = useAuth();

  return (
    <div className="relative flex min-h-screen items-center justify-center overflow-hidden bg-graphite-950 px-4">
      <div className="absolute inset-0 bg-grid-pattern opacity-40" />
      <div className="absolute -left-32 -top-32 h-96 w-96 rounded-full bg-rose-600/10 blur-3xl" />

      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.4 }}
        className="relative w-full max-w-md text-center"
      >
        <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-rose-500/10">
          <ShieldAlert className="h-7 w-7 text-rose-400" />
        </div>
        <h1 className="mt-5 text-2xl font-bold text-white">Access restricted</h1>
        <p className="mt-2 text-sm text-graphite-400">
          {prosumer
            ? `Your account (${prosumer.role.toLowerCase()}) doesn't have permission to view that page. This is enforced on the server, not just hidden in the UI.`
            : "You don't have permission to view that page."}
        </p>

        <div className="mt-8 flex flex-col gap-3 sm:flex-row sm:justify-center">
          {prosumer && (
            <Button asChild>
              <Link to={roleHomePath(prosumer.role)}>
                <ArrowLeft className="h-4 w-4" />
                Back to my dashboard
              </Link>
            </Button>
          )}
          <Button variant="outline" onClick={logout} asChild>
            <Link to="/login">
              <LogOut className="h-4 w-4" />
              Sign out
            </Link>
          </Button>
        </div>
      </motion.div>
    </div>
  );
}
