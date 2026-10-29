/** @type {import('tailwindcss').Config} */
export default {
  darkMode: "class",
  content: ["./index.html", "./src/**/*.{js,ts,jsx,tsx}"],
  theme: {
    extend: {
      colors: {
        // EcoGrid energy-tech palette — deep graphite + emerald/cyan accents,
        // used intentionally rather than decoratively (see docs UI/UX brief).
        graphite: {
          950: "#0a0e0f",
          900: "#0f1416",
          850: "#131a1d",
          800: "#182023",
          700: "#212b2f",
          600: "#2e3a3f",
          500: "#44545a",
          400: "#66787e",
          300: "#93a3a8",
          200: "#c2ccce",
          100: "#e3e8e9",
          50: "#f4f6f6",
        },
        emerald: {
          950: "#022c1e",
          900: "#053a27",
          800: "#065f3f",
          700: "#087a51",
          600: "#0a9c67",
          500: "#12b981",
          400: "#3ed19b",
          300: "#7ee3bd",
          200: "#b3f0d8",
          100: "#dcfaec",
          50: "#f0fdf6",
        },
        cyan: {
          950: "#052a30",
          900: "#08424b",
          800: "#0b5c68",
          700: "#0e7686",
          600: "#1194a8",
          500: "#1cb4cb",
          400: "#4fcbdd",
          300: "#8adeea",
          200: "#c1eef5",
          100: "#e3f8fb",
        },
        amber: {
          500: "#e8a83c",
          400: "#f0bd64",
        },
        rose: {
          500: "#e5566a",
          400: "#ee8090",
        },
      },
      fontFamily: {
        sans: ["Inter", "ui-sans-serif", "system-ui", "sans-serif"],
        mono: ["JetBrains Mono", "ui-monospace", "SFMono-Regular", "monospace"],
      },
      boxShadow: {
        panel: "0 1px 2px 0 rgba(0,0,0,0.06), 0 1px 3px 0 rgba(0,0,0,0.08)",
        glow: "0 0 0 1px rgba(18,185,129,0.15), 0 8px 24px -8px rgba(18,185,129,0.35)",
      },
      backgroundImage: {
        "grid-pattern":
          "linear-gradient(to right, rgba(255,255,255,0.03) 1px, transparent 1px), linear-gradient(to bottom, rgba(255,255,255,0.03) 1px, transparent 1px)",
      },
      keyframes: {
        "pulse-dot": {
          "0%, 100%": { opacity: "1" },
          "50%": { opacity: "0.4" },
        },
        "fade-up": {
          "0%": { opacity: "0", transform: "translateY(8px)" },
          "100%": { opacity: "1", transform: "translateY(0)" },
        },
      },
      animation: {
        "pulse-dot": "pulse-dot 2s ease-in-out infinite",
        "fade-up": "fade-up 0.4s ease-out",
      },
    },
  },
  plugins: [],
};
