import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { motion } from "framer-motion";
import { Eye, EyeOff, Zap, UserPlus, Check, X } from "lucide-react";
import { toast } from "sonner";
import { useAuth } from "@/context/AuthContext";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { cn } from "@/utils/cn";
import type { Role } from "@/types";
import type { NormalizedApiError } from "@/services/api";

interface FormState {
  name: string;
  email: string;
  password: string;
  gridNodeId: string;
  accountType: Role;
}

const PASSWORD_RULES = [
  { label: "At least 8 characters", test: (v: string) => v.length >= 8 },
  { label: "One uppercase letter", test: (v: string) => /[A-Z]/.test(v) },
  { label: "One number", test: (v: string) => /[0-9]/.test(v) },
];

export default function RegisterPage() {
  const { register, isLoading } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState<FormState>({
    name: "",
    email: "",
    password: "",
    gridNodeId: "",
    accountType: "PROSUMER",
  });
  const [showPassword, setShowPassword] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});

  function update<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  function validate(): boolean {
    const next: Record<string, string> = {};
    if (!form.name.trim()) next.name = "Name is required";
    if (!form.email) next.email = "Email is required";
    else if (!/^\S+@\S+\.\S+$/.test(form.email)) next.email = "Enter a valid email address";
    if (!PASSWORD_RULES.every((rule) => rule.test(form.password))) next.password = "Password does not meet requirements";
    if (!form.gridNodeId.trim()) next.gridNodeId = "Grid node ID is required";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!validate()) return;
    try {
      await register(form);
      toast.success("Account created — please log in");
      navigate("/login");
    } catch (err) {
      const apiError = err as NormalizedApiError;
      if (apiError.code === "DUPLICATE_EMAIL") {
        setErrors({ email: apiError.message });
      } else {
        setErrors({ form: apiError.message || "Registration failed" });
      }
    }
  }

  return (
    <div className="relative flex min-h-screen items-center justify-center overflow-hidden bg-graphite-950 px-4 py-10">
      <div className="absolute inset-0 bg-grid-pattern opacity-40" />
      <div className="absolute -left-32 -top-32 h-96 w-96 rounded-full bg-emerald-600/20 blur-3xl" />
      <div className="absolute -bottom-32 -right-32 h-96 w-96 rounded-full bg-cyan-600/20 blur-3xl" />

      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.4 }}
        className="relative w-full max-w-md"
      >
        <div className="mb-8 flex flex-col items-center text-center">
          <Link to="/" className="flex items-center gap-2">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-600 text-white shadow-glow">
              <Zap className="h-5 w-5" fill="currentColor" />
            </div>
          </Link>
          <h1 className="mt-4 text-2xl font-bold text-white">Create your account</h1>
          <p className="mt-1 text-sm text-graphite-400">Join your local microgrid marketplace</p>
        </div>

        <div className="rounded-2xl border border-white/10 bg-graphite-900/80 p-6 shadow-2xl backdrop-blur-sm">
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            <div>
              <Label className="text-graphite-300">Full name</Label>
              <Input
                placeholder="Anita Rao"
                value={form.name}
                onChange={(e) => update("name", e.target.value)}
                error={errors.name}
                className="bg-graphite-850 text-white"
              />
              <FieldError>{errors.name}</FieldError>
            </div>

            <div>
              <Label className="text-graphite-300">Email</Label>
              <Input
                type="email"
                placeholder="you@ecogrid.dev"
                value={form.email}
                onChange={(e) => update("email", e.target.value)}
                error={errors.email}
                className="bg-graphite-850 text-white"
              />
              <FieldError>{errors.email}</FieldError>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label className="text-graphite-300">Grid node ID</Label>
                <Input
                  placeholder="NODE-NLR-014"
                  value={form.gridNodeId}
                  onChange={(e) => update("gridNodeId", e.target.value)}
                  error={errors.gridNodeId}
                  className="bg-graphite-850 text-white"
                />
                <FieldError>{errors.gridNodeId}</FieldError>
              </div>
              <div>
                <Label className="text-graphite-300">Account type</Label>
                <Select
                  value={form.accountType}
                  onChange={(e) => update("accountType", e.target.value as Role)}
                  className="bg-graphite-850 text-white"
                >
                  <option value="PROSUMER">Prosumer (I generate &amp; sell)</option>
                  <option value="BUYER">Buyer (I purchase energy)</option>
                </Select>
              </div>
            </div>

            <div>
              <Label className="text-graphite-300">Password</Label>
              <div className="relative">
                <Input
                  type={showPassword ? "text" : "password"}
                  placeholder="••••••••••"
                  value={form.password}
                  onChange={(e) => update("password", e.target.value)}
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
              <div className="mt-2 space-y-1">
                {PASSWORD_RULES.map((rule) => {
                  const passed = rule.test(form.password);
                  return (
                    <div key={rule.label} className={cn("flex items-center gap-1.5 text-xs", passed ? "text-emerald-400" : "text-graphite-500")}>
                      {passed ? <Check className="h-3 w-3" /> : <X className="h-3 w-3" />}
                      {rule.label}
                    </div>
                  );
                })}
              </div>
            </div>

            {errors.form && (
              <div className="rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2.5 text-sm text-rose-300">{errors.form}</div>
            )}

            <Button type="submit" size="lg" className="w-full" loading={isLoading}>
              <UserPlus className="h-4 w-4" />
              Create account
            </Button>
          </form>
        </div>

        <p className="mt-6 text-center text-sm text-graphite-400">
          Already have an account?{" "}
          <Link to="/login" className="font-medium text-emerald-400 hover:text-emerald-300">
            Log in
          </Link>
        </p>
      </motion.div>
    </div>
  );
}
