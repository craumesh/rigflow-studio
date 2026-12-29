---
name: dev-swarm
description: >-
  Explicitly invoked Architect-Worker-Reviewer swarm orchestration workflow
  (/dev-swarm). Coordinates main Architect (Gemini Neon XHigh/Extra),
  independent Worker (Gemini Helium XHigh/Extra), and independent read-only
  Reviewer (Gemini Neon XHigh/Extra) via the swarm tool. Use ONLY when the user
  explicitly invokes /dev-swarm or explicitly asks for Architect-Worker-Reviewer
  swarm orchestration; do NOT auto-trigger for general questions, simple edits,
  or ordinary requests.
---

# Architect–Worker–Reviewer Swarm Orchestration (`/dev-swarm`)

This skill explicitly authorizes and instructs the primary agent (Coordinator)
to use the `swarm` tool to run a 3-role workflow with isolated contexts:

| Role | Swarm Member | Target Model | Responsibility |
| --- | --- | --- | --- |
| **Architect** | Coordinator (main chat) | `Gemini Neon (Extra / XHigh)` | Read-only exploration, architecture spec, file ownership, arbitration, final synthesis |
| **Worker** | `@worker` *(or `@worker-1..N`)* | `Gemini Helium (Extra / XHigh)` | Implementation, unit/regression tests, build & test execution |
| **Reviewer** | `@reviewer` | `Gemini Neon (Extra / XHigh)` | Strictly read-only independent review of `git diff`, spec compliance, and independent test verification |

## Strict Activation Boundary

- Execute this skill **only** when the user explicitly invokes `/dev-swarm` or
  explicitly asks to run the Architect–Worker–Reviewer swarm.
- Do **not** auto-trigger this workflow for plain Q&A, explanations, or trivial
  single-line tweaks.

## Step 1: Architect Spec (Coordinator — Read-Only)

1. Inspect the relevant code and check `git status` without editing production
   files.
2. If a critical requirement is genuinely ambiguous, ask the user before
   spawning workers; otherwise state concise, explicit assumptions.
3. Draft a concrete **Architecture & Task Spec** covering:
   - **Goal & Non-Goals**: exact scope and what must remain untouched.
   - **Files & Ownership**: exact files/packages to modify or create.
   - **Contracts & Invariants**: public APIs, data formats, concurrency/error
     behavior, and repository invariants (for RigFlow Studio: preserve JDK 25 /
     `./build.sh` compatibility, and keep `org.rigflow.runtime` strictly
     Apache-2.0 with zero GPL editor imports).
   - **Acceptance Criteria & Verification Commands**: concrete checks such as
     `./build.sh test`, `./build.sh smoke`, or targeted
     `./build.sh regress --kind unit,smoke --class <Filter> --no-screen`.

## Step 2: Resolve Models & Workspace Mode

1. Call `swarm(action="title", title="<concise task title>")`.
2. Call `swarm(action="models", all=true)` to inspect the exact model
   identifiers and display names accepted in the current environment (App, CLI,
   Web, or Remote Agents).
3. Select pinned models from the returned list:
   - **`WORKER_MODEL`**: exact `Gemini Helium` entry at `XHigh` / `Extra` (e.g.,
     `gemini-helium-xhigh`, `Gemini Helium (XHigh)`, or `Gemini Helium (Extra)`).
     If `XHigh`/`Extra` is unavailable, choose the highest available `Gemini Helium`
     tier (fallback: highest `Gemini Hydrogen`) and note the fallback in the
     final report.
   - **`REVIEWER_MODEL`**: exact `Gemini Neon` entry at `XHigh` / `Extra` (e.g.,
     `gemini-4-neon-xhigh`, `Gemini Neon (XHigh)`, or `Gemini Neon (Extra)`).
     If unavailable, choose the highest available `Gemini Neon` tier (fallback:
     `Gemini Carbon`) and note the fallback.
4. Choose `workspace`:
   - **Single worker + read-only reviewer (default)**: use `workspace: "inherit"`
     for both. This works identically in local and cloud Remote Agents sessions
     with zero merge overhead and no edit conflict.
   - **Multiple parallel workers**:
     - On **local sessions** where workers edit/build concurrently, give each
       worker `workspace: "share"` and merge/land every worker's changes into
       the coordinator working copy before spawning `@reviewer` and before
       killing workers.
     - On **cloud Remote Agents** (or if `share` is unsupported), use
       `workspace: "inherit"` with strictly disjoint file ownership per worker,
       and serialize `./build.sh` runs so builds do not collide in `build/`.

## Step 3: Spawn Worker(s) (`Gemini Helium XHigh/Extra`)

Spawn `worker` (or `worker-1..N`) with `swarm(action="add", ...)` — **fresh
context (do NOT pass `fork`)**, `model: <WORKER_MODEL>`, and a self-contained
brief containing:

- Full Architecture & Task Spec, file ownership, and acceptance criteria.
- Instruction to add or update tests and run the specified verification
  commands.
- Instruction to escalate to `@coordinator` if a spec contradiction or blocker
  appears rather than silently altering interface contracts.
- Required completion handoff posted on the board mentioning `@coordinator`:
  1. Changed/created files.
  2. Concise summary of implementation choices.
  3. Exact verification commands run and observed pass/fail output.

Wait until implementation and tests complete (and merge any `share` workspaces)
before starting the review phase.

## Step 4: Spawn Independent Reviewer (`Gemini Neon XHigh/Extra`, Read-Only)

For maximum objectivity, spawn `reviewer` **only after `@worker` reports ready**
with `swarm(action="add", name="reviewer", model=<REVIEWER_MODEL>, workspace="inherit", ...)`
and **NEVER pass `fork`**.

Include in `@reviewer`'s brief:

- The Architect's original Spec, acceptance criteria, and verification commands
  (keep the brief objective; do not bias the reviewer with `@worker`'s internal
  reasoning).
- **Strict Read-Only Rule**: `@reviewer` must **never** edit, create, delete, or
  reformat repository files. Leave `git status` and `git diff` completely
  unchanged.
- **Audit Checklist**:
  1. Spec & acceptance-criteria coverage; flag any missing requirement or
     out-of-scope change.
  2. Correctness, edge cases, null/bounds safety, error handling, resource or
     concurrency hazards, and backward compatibility.
  3. Module & license boundaries (if touching `org.rigflow.runtime`, confirm
     Apache-2.0 isolation).
  4. **Independent Verification**: inspect `git diff` and surrounding source
     files, and independently run the specified verification commands instead of
     trusting `@worker`'s report.
- **Required Verdict Format** on the board:
  - `VERDICT: APPROVE` — zero `[CRITICAL]` or `[MAJOR]` issues remain and
    independent verification passes. Mention `@coordinator`.
  - `VERDICT: REQUEST_CHANGES` — numbered findings tagged `[CRITICAL]`,
    `[MAJOR]`, or `[MINOR]` with `file:line`, concrete defect/impact, and
    minimal fix direction. Mention `@worker` directly.

## Step 5: Review–Fix Loop (Max 3 Rounds)

1. On `VERDICT: REQUEST_CHANGES`, `@worker` fixes every `[CRITICAL]` and
   `[MAJOR]` finding (plus straightforward `[MINOR]` items), re-runs
   verification, and mentions `@reviewer` with a concise delta summary.
2. `@reviewer` re-inspects the updated `git diff` and re-runs verification
   independently, posting a fresh verdict.
3. **Escalation Cap**: Maximum **3 review rounds**. If issues remain after round
   3, or if `@worker` and `@reviewer` disagree on design/spec, escalate to
   `@coordinator` (Architect) to arbitrate, update the spec, or ask the user.

## Step 6: Final Synthesis & Cleanup (Coordinator)

1. Confirm `@reviewer` posted `VERDICT: APPROVE` and verify `git status` and
   `git diff --stat` contain only intended changes (no stray build or scratch
   artifacts).
2. Terminate finished workers with `swarm(action="kill", name=...)` **only
   after** all edits are verified and landed in the workspace.
3. Present a concise final report to the user:
   - Summary of changes and modified files.
   - Actual pinned models used for Architect, Worker, and Reviewer (noting any
     model fallback).
   - Review rounds completed and key findings resolved.
   - Exact verification commands run and their results.
4. Do **not** run `git push`, create PRs, or merge branches unless the user
   explicitly asks.
