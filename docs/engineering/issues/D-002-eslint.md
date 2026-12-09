# D-002 — `npm run lint` cannot run: ESLint was never installed

**Labels:** `type: defect` `area: frontend` `area: tooling` `priority: high`
**Status:** resolved in `49cb20c`-successor commit — file this issue, then close it with the evidence below.

---

## Summary

`frontend/package.json` declares `"lint": "eslint . --max-warnings 0"`, but ESLint was never added to
`devDependencies` and no config existed. Running the script printed:

```
'eslint' is not recognized as an internal or external command
```

The pull-request template requires a passing lint, so that requirement could never honestly be met.

## Resolution

Installed and configured a real toolchain:

- `eslint@9` (flat config), `@eslint/js`, `typescript-eslint@8`
- `eslint-plugin-react-hooks`, `eslint-plugin-react-refresh`, `eslint-plugin-jsx-a11y`
- `globals`
- `frontend/eslint.config.js` — ignores build output and the generated OpenAPI client, applies the recommended
  JS/TS sets, React hooks, Fast Refresh and accessibility rules, permits `_`-prefixed unused parameters, and
  gives Node globals to `e2e/`, config files and `scripts/`

Three genuine findings were fixed rather than suppressed:

1. **`formatDate` lived in `UsersPage`** and was imported by `UserDetailPage`. Moved to `src/lib/format.ts` as
   `AGENTS.md` §7 requires. This also removed a Fast Refresh violation, because a module exported both a
   component and a helper.
2. **`autoFocus`** on the login identifier field failed `jsx-a11y/no-autofocus`. Removed.
3. **Node tooling scripts** were being linted with browser globals. Scoped correctly.

## Test evidence

```
$ cd frontend && npm run lint
> eslint . --max-warnings 0
(no output, exit 0 — 0 errors, 0 warnings)

$ npm run build   → clean (tsc -b + vite build)
$ npm test        → 13/13 passing
```

## Notes

The rules chosen are defect-catchers, not style opinions: formatting remains Spotless/Vite's job. Accessibility
is included because `AGENTS.md` requires axe and keyboard checks on every new route.
