# Contributing to RENTSAFE

Thank you for contributing to RENTSAFE!

## Workflow

1. Branch from `main` using a descriptive name:
   - `feature/<topic>` for new functionality or validation improvements
   - `fix/<topic>` for bug fixes
   - `perf/<topic>` for performance improvements
   - `test/<topic>` for test coverage
   - `docs/<topic>` for documentation updates
2. Keep changes focused and reviewable. Do not modify unrelated modules or redesign the UI unless requested.
3. Follow Conventional Commits (e.g. `fix(auth): ...`, `perf(reports): ...`, `docs: ...`).
4. Run verification before opening a Pull Request:
   - Web: `cd web && npm test && npm run build`
   - Mobile: `cd mobile && npx tsc --noEmit`
5. Never commit `node_modules/`, `dist/`, `.env*`, API keys, passwords, or access tokens.
6. Open a Pull Request targeting `main` describing the problem, solution, UI impact, and test results.
