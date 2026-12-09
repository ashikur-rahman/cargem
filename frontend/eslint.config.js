import js from "@eslint/js";
import globals from "globals";
import tseslint from "typescript-eslint";
import reactHooks from "eslint-plugin-react-hooks";
import reactRefresh from "eslint-plugin-react-refresh";
import jsxA11y from "eslint-plugin-jsx-a11y";

/**
 * ESLint configuration (flat, ESLint 9).
 *
 * Added to close defect D-002: the `lint` script had existed since the skeleton but ESLint was never
 * installed, so `npm run lint` could not run and the PR template's lint checkbox could never honestly
 * be ticked.
 *
 * The rules are deliberately the ones that catch real defects in this codebase rather than a style
 * opinion — formatting is not ESLint's job here. Accessibility is included because AGENTS.md requires
 * axe and keyboard checks on every new route and a hook violation is cheaper to catch here.
 */
export default tseslint.config(
  {
    // Generated, vendored and build output are not ours to lint.
    ignores: ["dist/**", "node_modules/**", "src/generated/**", "coverage/**", "test-results/**"],
  },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  {
    files: ["**/*.{ts,tsx}"],
    languageOptions: {
      ecmaVersion: 2022,
      globals: { ...globals.browser },
    },
    plugins: {
      "react-hooks": reactHooks,
      "react-refresh": reactRefresh,
      "jsx-a11y": jsxA11y,
    },
    rules: {
      ...reactHooks.configs.recommended.rules,
      ...jsxA11y.flatConfigs.recommended.rules,
      "react-refresh/only-export-components": ["warn", { allowConstantExport: true }],

      // A leading underscore is the codebase's signal that a parameter is intentionally unused.
      "@typescript-eslint/no-unused-vars": [
        "error",
        { argsIgnorePattern: "^_", varsIgnorePattern: "^_", caughtErrorsIgnorePattern: "^_" },
      ],
      // `any` is a real escape hatch and should be a deliberate, visible decision.
      "@typescript-eslint/no-explicit-any": "error",
    },
  },
  {
    // Playwright specs, build config and tooling scripts run in Node, not the browser.
    files: [
      "e2e/**/*.ts",
      "*.config.ts",
      "playwright.config.ts",
      "vite.config.ts",
      "scripts/**/*.mjs",
      "scripts/**/*.js",
    ],
    languageOptions: { globals: { ...globals.node } },
  },
  {
    // The visual-check scripts drive a real browser from Node; both global sets apply.
    files: ["scripts/visual-check*.mjs"],
    languageOptions: { globals: { ...globals.node, ...globals.browser } },
  },
);
