import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { motion } from "framer-motion";
import { Eye, EyeOff, Zap, LogIn } from "lucide-react";
import { toast } from "sonner";
import { useAuth } from "@/context/AuthContext";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { roleHomePath } from "@/routes/roleHome";
import type { NormalizedApiError } from "@/services/api";
import type { Role } from "@/types";

// DEMO DATA — seeded for local/demo environments only (see
// prosumer-service V2__seed_demo_data.sql). Never mixed with production
// data, and never the credentials used in a deployed environment.
const DEMO_ACCOUNTS: { role: Role; label: string; email: string }[] = [
  { role: "ADMIN", label: "Admin", email: "admin@example.com" },
  { role: "PROSUMER", label: "Prosumer", email: "prosumer@example.com" },
  { role: "BUYER", label: "Buyer", email: "buyer@example.com" },
  { role: "OPERATOR", label: "Operator", email: "operator@example.com" },
];
const DEMO_PASSWORD = "Password@123";

export default function LoginPage() {
  const { login, isLoading } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [remember, setRemember] = useState(true);
  const [errors, setErrors] = useState<{ email?: string; password?: string; form?: string }>({});

  function validate(): boolean {
    const next: typeof errors = {};
    if (!email) next.email = "Email is required";
    else if (!/^\S+@\S+\.\S+$/.test(email)) next.email = "Enter a valid email address";
    if (!password) next.password = "Password is required";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!validate()) return;
    try {
      // The role in the login response decides where we land — never a
      // single generic /dashboard. See routes/roleHome.ts.
      const loggedInProsumer = await login({ email, password });
      toast.success(`Welcome back, ${loggedInProsumer.name.split(" ")[0]}`);
      navigate(roleHomePath(loggedInProsumer.role));
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "Invalid email or password" });
    }
  }

  function fillDemo(account: (typeof DEMO_ACCOUNTS)[number]) {
    setEmail(account.email);
    setPassword(DEMO_PASSWORD);
    setErrors({});
  }

  return (
    <div className="relative flex min-h-screen items-center justify-center overflow-hidden bg-graphite-950 px-4">
      <div className="absolute inset-0 bg-grid-pattern opacity-40" />
      <div className="absolute -left-32 -top-32 h-96 w-96 rounded-full bg-emerald-600/20 blur-3xl" />
      <div className="absolute -bottom-32 -right-32 h-96 w-96 rounded-full bg-cyan-600/20 blur-3xl" />

      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.4 }}
        className="relative w-full max-w-sm"
      >
        <div className="mb-8 flex flex-col items-center text-center">
          <Link to="/" className="flex items-center gap-2">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-600 text-white shadow-glow">
              <Zap className="h-5 w-5" fill="currentColor" />
            </div>
          </Link>
          <h1 className="mt-4 text-2xl font-bold text-white">Welcome back</h1>
          <p className="mt-1 text-sm text-graphite-400">Log in to your EcoGrid account</p>
        </div>

        <div className="rounded-2xl border border-white/10 bg-graphite-900/80 p-6 shadow-2xl backdrop-blur-sm">
          <form onSubmit={handleSubmit} noValidate>
            <div className="mb-4">
              <Label className="text-graphite-300">Email</Label>
              <Input
                type="email"
                autoComplete="email"
                placeholder="you@ecogrid.dev"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                error={errors.email}
                className="bg-graphite-850 text-white"
              />
              <FieldError>{errors.email}</FieldError>
            </div>

            <div className="mb-4">
              <div className="flex items-center justify-between">
                <Label className="text-graphite-300">Password</Label>
              </div>
              <div className="relative">
                <Input
                  type={showPassword ? "text" : "password"}
                  autoComplete="current-password"
                  placeholder="••••••••••"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  error={errors.password}
                  className="bg-graphite-850 pr-10 text-white"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-graphite-400 hover:text-graphite-200"
                  aria-label={showPassword ? "Hide password" : "Show password"}
                >
                  {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              <FieldError>{errors.password}</FieldError>
            </div>

            <label className="mb-5 flex items-center gap-2 text-sm text-graphite-400">
              <input
                type="checkbox"
                checked={remember}
                onChange={(e) => setRemember(e.target.checked)}
                className="h-4 w-4 rounded border-graphite-600 bg-graphite-800 text-emerald-600 focus:ring-emerald-500"
              />
              Keep me signed in on this device
            </label>

            {errors.form && (
              <div className="mb-4 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2.5 text-sm text-rose-300">
                {errors.form}
              </div>
            )}

            <Button type="submit" size="lg" className="w-full" loading={isLoading}>
              <LogIn className="h-4 w-4" />
              Log in
            </Button>
          </form>

          <div className="mt-5 border-t border-graphite-800 pt-4">
            <p className="mb-2 text-center text-[11px] font-medium uppercase tracking-wide text-graphite-500">
              Demo accounts — one per role
            </p>
            <div className="grid grid-cols-2 gap-2">
              {DEMO_ACCOUNTS.map((account) => (
                <button
                  key={account.role}
                  type="button"
                  onClick={() => fillDemo(account)}
                  className="rounded-lg border border-dashed border-graphite-700 py-2 text-xs font-medium text-graphite-400 hover:border-graphite-500 hover:text-graphite-200"
                >
                  {account.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        <p className="mt-6 text-center text-sm text-graphite-400">
          New to EcoGrid?{" "}
          <Link to="/register" className="font-medium text-emerald-400 hover:text-emerald-300">
            Create an account
          </Link>
        </p>
      </motion.div>
    </div>
  );
}
