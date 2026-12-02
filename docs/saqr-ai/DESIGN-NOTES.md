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
