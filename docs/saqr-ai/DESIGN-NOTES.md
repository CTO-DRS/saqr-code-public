SAQR AI unification design proposed 2026-12-02 (see project-doc). Phases: 1 visibility(RunInfo role+step card) 0.1.99; 2 Intent+CapabilityRouter 0.2.0; 3 Delegation+unified chat 0.2.1; 4 DESIGNER/ANALYST 0.2.2; 5 CloudHub+control lock 0.2.3; 6 role memory namespaces+TaskLedger 0.2.4. No new libs, no LangGraph.

## Phase 1 — DONE v0.1.99/138 (2026-12-02)
core/agent/orchestra/{AgentState,SaqrEvent,AgentBoard}.kt; RunInfo extended; RunHooks.onTask/onAgent/onGraph; RunEffect.Emit; AgentRuntime.events/board; AgentStatusCard in ChatContent (agentStatus slot). Tests: SaqrAiPhase1Test, ScreenshotTestAgentStatus.
Known limit: one RunInfo per project → with parallel roles, StepUpdated is attributed to the last assigned role (PlanUpdated corrects per-role state). Fix in phase 3 (per-delegation runs).

## Phase 2 DONE (v0.2.0/139, 2026-12-02)
Chief.Intent extended (CHAT, APP_CONTROL, CLOUD, DESIGN, ANALYSIS; modelChoice=false). core/agent/routing/CapabilityRouter pure: Route(intent, capability, venue, project, roles, approval, clarify, confidence, reasons). Clarifications: ANSWER_OR_CHANGE, EXPLAIN_OR_FIX, WHICH_PROJECT, NO_SIGNAL. Not wired in; phase 3 consumes Route.delegates.

## Phase 3 DONE (v0.2.1/140, 2026-12-02)
core/agent/delegation/{Delegation,TaskLedger,Delegator,DelegationView}.kt (pure) + service/DelegationPort (real child = Workspace.get(project).agent, no screen jump) + AgentRuntime.delegator/delegations + RunHooks.parentNote (router hint + finished delegations, once) + routing/RouteHint + DelegationCards in the parent chat (approve/reject inline, stop/resume/retry/cancel/open). Ledger file files/agent/ledger.json v1. app_control schema now declares handoff/improve_app (+project, request, requirements[], constraints[]). Tests SaqrAiPhase3Test (19). Candidate 64edcee run 46824684837 green.
Limits: approval for handoff itself still needs the APP card; AskUser waits must be answered in the project (Open); old .saqr-chat/AGENTS.md is not rewritten (router hint carries the rule); per-role RunInfo still one per project.

## Phase 4 DONE (v0.2.2/141, 2026-12-02)
AgentRole.DESIGNER (worker, after DEVELOPER) + AgentRole.ANALYST (reader, after RESEARCH). core/agent/RoleScope (pure): forbiddenTools, isInterfacePath, writeRefusal, promptLine; enforced in AgentSessionToolDispatch.executeTools (mutating batch, both ends of a move) + AgentRoles.allows. Chief.select DESIGN→DESIGNER+REVIEWER (fallback DEVELOPER), ANALYSIS→ANALYST (fallback RESEARCH); defaultGraph titles. CapabilityRouter.teamIntent used by chiefLoop. Strings role_designer/analyst(+_desc). Tests SaqrAiPhase4Test; V016 (12→14 roles) and Phase2 (DESIGN/ANALYSIS staffing) updated. Limit: a design request that also needs logic — Designer reports the logic part, no Developer step is added automatically.

## Phase 5 DONE (v0.2.3/142, 2026-12-02)
core/agent/cloud/CloudControl (pure leases+epochs, mayControl = classic loop or role with CLOUD tools and not readOnly; agent TTL 120 s, user 600 s; history log) + core/agent/cloud/CloudHub (shared CloudWorkspace per project, View StateFlow, agentCall/userTake/userHandBack/userRun/stop/endTurn/sweepIdle, onState → SaqrEvent.CloudStateChanged). RunHooks.cloudHub (AgentRuntime lazy). runCloud uses hub (deniedFor before approval card). AgentSessionTurns end → hub.endTurn. UI: features/chat/ui/components/CloudHubCard (+CloudHubLabels pure), features/ide/ui/sections/CloudHubPane in chat agentStatus slot + SaqrComputer. Tests SaqrAiPhase5Test. Limits: desktop is the text "look" (no image from the proxy); user can only control machines an agent opened; Stop depends on the provider's exec honouring cancellation.

## Phase 6 DONE (v0.2.6/145, released after the separate 0.2.4 CrowLLM and 0.2.5 retry commits, 2026-12-03)
core/agent/memory/RoleMemory (namespaces .saqr/roles/<role>.json via MemoryBank.shared; ROLE_NOTE lines captured from role reports in workerLoop/readerLoop and stripped; block injected only in that role's prompt; CHIEF/PLANNER none). delegation/Timeline + Mark, Delegation.timeline, DelegationCodec v2 (v1 compatible), TaskLedger appends marks on open/beginAttempt/update(diff)/recoverAfterRestart; history(), needsAttention(). DelegationCards timeline fold. Tests SaqrAiPhase6Test. Verdict roles (Reviewer/Security) have a namespace but no note capture (they do not use systemSection's report path).

## After phases: 0.2.8/147 «الأفق» Horizon (2026-12-03)
- User asked for one smart chat with only two bottom tabs (Saqr Chat, Saqr Computer), something distinctive, and no gold. Waiting state uses the theme accent pulse.
- Old tabs are folded, not deleted: TAB_CODE/TAB_PROJECTS kept as constants and routes; MainShell maps them to the command room (ROOM_PROJECTS/ROOM_SHOWCASE).
- The pinned project (AppNav.focus) is a hint in parentNote, never a forced route. IdeTopBar reads LocalNoStatusInset so the strip owns the status-bar inset.


## «النافذة» (v0.2.9)
- One `WindowFeed` per machine shared by card, mini window and full screen, so frames are fetched once; it stops when no surface shows it and skips frames while the app is in the background.
- Watching never opens a machine and needs no control; every input goes through `CloudHub.userDesktop`, which requires the user's lease (phase-5 lock), bypasses `execute` so it never queues behind a command, and is logged.
- Agent click points travel as `agentCall(point=)` → `View.mark`; the ripple uses the theme accent (no gold).


## «النافذة» extras (v0.2.10)
- Watching and asking (eye) need no control; anything that changes the machine (keys, typing, dock, clipboard read) needs the user's lease, same lock as phase 5.
- Needs-you is raised only when the user does not already hold the wheel, and taking the wheel clears it.
- Voice that is not a key or typing becomes a prompt for the project's own agent, never a direct action.


## 0.2.11 — your own machine
- The cloud window must be reachable without an agent: a start card holds its 4:3 place (dim surface, accent pill, accent pulse while booting; no gold).
- The user's machine is a CloudHub resource `my-computer`, user holds the wheel from open; agents still see it as user-controlled.
- Schedule actions are small pill chips under each row; delete asks for a second tap instead of a dialog.


## 0.2.12 — assistant manners
- One pure classifier (`routing/TurnIntent`) decides question vs command for both the session loop and `CapabilityRouter`; it is conservative: a question needs a question opener and no request marks (لي/me, this/هذا, a definite noun, a change verb, a file, a later order clause). Doubt = task.
- A question turn is enforced in code, not only in the prompt: the model is offered read-only SAFE tools, and any other call it makes is refused with "answer instead". Plan-first, team, Chief and delegation are skipped.
- Read-before-edit is per session (`knownFiles`), cleared on restore, rewind and session load. A >30% rewrite (files of 5+ lines) or a delete always shows the approval card.
- The brake counts run_command, cloud_run and device_run; a file change resets the count; after two failures the next step has no tools and the run ends after it. The Linux notice shows once per run.
- ask_user language: bounce once per run, then show whatever the model sends (never block the user on a second bounce).
