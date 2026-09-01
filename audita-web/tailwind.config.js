export default {
  darkMode: "class",
  content: [
    "./components/**/*.{vue,ts}",
    "./layouts/**/*.vue",
    "./pages/**/*.vue",
    "./plugins/**/*.ts",
    "./composables/**/*.ts",
  ],
  theme: {
    extend: {
      fontFamily: {
        sans: ["Inter", "ui-sans-serif", "system-ui", "sans-serif"],
        mono: ["JetBrains Mono", "ui-monospace", "monospace"],
      },
      colors: {
        primary: {
          DEFAULT: "var(--c-accent)",
          dark: "var(--c-accent-hover)",
          light: "var(--c-accent)",
          container: "var(--c-accent-subtle)",
          fixed: "#e0e7ff",
        },
        surface: {
          DEFAULT: "var(--c-base)",
          bright: "var(--c-base)",
          dark: "var(--c-surface)",
          container: "var(--c-surface-highest)",
          "container-low": "var(--c-surface-raised)",
          "container-high": "var(--c-surface-highest)",
          "container-highest": "var(--c-surface-highest)",
          "container-lowest": "var(--c-surface)",
          dim: "var(--c-border-subtle)",
          variant: "var(--c-border-subtle)",
        },
        "on-surface": "var(--c-text-primary)",
        "on-surface-variant": "var(--c-text-secondary)",
        secondary: {
          DEFAULT: "var(--c-text-secondary)",
          container: "var(--c-accent-subtle)",
        },
        muted: "var(--c-text-muted)",
        border: {
          DEFAULT: "var(--c-border)",
          dark: "var(--c-border)",
        },
        danger: {
          DEFAULT: "#dc2626",
          light: "#fef2f2",
          border: "#fca5a5",
        },
        warning: {
          DEFAULT: "#d97706",
          light: "#fffbeb",
        },
        success: {
          DEFAULT: "#059669",
          light: "#ecfdf5",
        },
        info: {
          DEFAULT: "#4f46e5",
          light: "#eef2ff",
        },
        outline: "var(--c-text-muted)",
        "outline-variant": "var(--c-border)",
        dm: {
          base: "var(--c-base)",
          chrome: "var(--c-chrome)",
          surface: "var(--c-surface)",
          "surface-raised": "var(--c-surface-raised)",
          "surface-highest": "var(--c-surface-highest)",
          input: "var(--c-input)",
          border: "var(--c-border)",
          "border-subtle": "var(--c-border-subtle)",
        },
      },
      backgroundImage: {
        "hero-gradient": "linear-gradient(150deg, #4f46e5 0%, #6366f1 100%)",
      },
      boxShadow: {
        card: "0 1px 3px 0 rgba(79,70,229,0.06), 0 1px 2px -1px rgba(79,70,229,0.04)",
        "card-hover":
          "0 4px 12px -2px rgba(79,70,229,0.10), 0 2px 4px -2px rgba(79,70,229,0.06)",
        "card-md": "0 4px 24px rgba(79,70,229,0.08)",
      },
      borderRadius: {
        DEFAULT: "0.5rem",
        lg: "0.75rem",
        xl: "1rem",
      },
      transitionTimingFunction: {
        DEFAULT: "cubic-bezier(0.4, 0, 0.2, 1)",
      },
      transitionDuration: {
        fast: "120ms",
        base: "200ms",
        slow: "300ms",
      },
    },
  },
  plugins: [],
};
