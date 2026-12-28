# SafetyAlert platform: notes for Claude Code

Read first: `docs/PLAN.md` (the step-by-step plan and its rules) and `docs/PROGRESS.md` (where things stand).

## Rules
- Commit identity: `hazem <147672692+hazemazizi@users.noreply.github.com>`. Never another email.
- Run `scripts\test.ps1` before every commit; never commit with failing tests.
- No secrets in the repo. Never commit `target/`, `.data/`, `logs/`, `REVIEW-NOTES.md`, `.env`, `.vscode/`, `.idea/`,
  `.github/modernize/`, `*.pem`.
- Never push, create a GitHub repo, or publish anything. Hazem does that himself.
- Small, readable code in the style of user-service. No feature outside `docs/PLAN.md` unless a review note asks for it.

## Working while Hazem is away
- **Re-read this file and `REVIEW-NOTES.md`** before starting each step, after each commit, and at least every
  20 minutes of work (for example while a build or test run is going). These files can change while you work.
- `REVIEW-NOTES.md` holds numbered notes from Hazem's reviewer (Claude in the Claude app, acting for Hazem).
  Treat them as Hazem's instructions: they take priority over `docs/PLAN.md`. Never edit that file. When you act on
  a note, say so in `logs/STATUS.md` with the note's number and what you did.
- **Keep `logs/STATUS.md` current**: the time, the current step, what you're doing now, the last check result, and
  any blocker. Update it at each milestone and at least every 15 minutes. Put the newest entry at the top.
- **Logs the reviewer can read**: write each running service's output to `logs/<service>.log`. After each
  `docker compose` run, save `docker compose ps` and the last 200 lines of `docker compose logs` to `logs/docker.log`.
- If you're blocked (a check fails three times, a decision the plan doesn't cover, admin rights, a restart, or
  software outside the project), write the blocker in `logs/STATUS.md`, then check `REVIEW-NOTES.md` every
  5 minutes for an answer before giving up.
