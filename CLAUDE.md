# SafetyAlert platform: notes for Claude Code

Read first: `docs/PLAN.md` (the step-by-step plan and its rules) and `docs/PROGRESS.md` (where things stand).

## Rules
- Commit identity: `hazem <147672692+hazemazizi@users.noreply.github.com>`. Never another email.
- Run `scripts\test.ps1` before every commit; never commit with failing tests.
- No secrets in the repo. Never commit `target/`, `.data/`, `logs/`, `REVIEW-NOTES.md`, `.env`, `.vscode/`, `.idea/`,
  `.github/modernize/`, `*.pem`.
- Small, readable code in the style of user-service. No feature outside `docs/PLAN.md` unless a review note asks for it.

## Git workflow (Hazem allowed this on Dec 28)
Work like a real team project. This replaces the plan's "Hazem decides when to create the GitHub repo and push".
- **GitHub repo:** `hazemazizi/safety-alert-platform`, created **private**. Hazem makes it public himself later.
  Never change its visibility or any repo settings.
- **One branch per step** from an up-to-date `main`, for example `feat/step-5-analytics`, `feat/step-6-compose`,
  `feat/step-7-frontend`, `docs/step-8-polish`. Small commits on the branch.
- When the step's check passes: push the branch, open a pull request into `main` with a short description (what
  changed, how it was checked, test counts), then merge it with a **merge commit**. **Never delete a branch**, local
  or remote, even after merging. Never force-push, never rewrite history that is already pushed.
- Before every push, check that nothing ignored or secret is staged (`git status`, and no `.data/`, `logs/`, `*.pem`,
  `.env` in `git diff --cached --name-only`).
- If the `gh` CLI isn't installed or isn't signed in, or a push asks for a sign-in: don't install software and don't
  try to sign in. Keep working with local branches and local merges into `main` (with `--no-ff`), write in
  `logs/STATUS.md` that pushing is waiting for Hazem, and go on with the plan.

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
