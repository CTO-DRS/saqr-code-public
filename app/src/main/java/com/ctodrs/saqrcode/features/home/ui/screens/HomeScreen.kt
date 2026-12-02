package com.ctodrs.saqrcode.features.home.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.CoachSnapshot
import com.ctodrs.saqrcode.core.agent.SaqrCoach
import com.ctodrs.saqrcode.data.SaqrPack
import com.ctodrs.saqrcode.data.SaqrPackCodec
import com.ctodrs.saqrcode.data.Template
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.GlassIconButton
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.latinDigits
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.coach.ui.components.CoachCard
import com.ctodrs.saqrcode.features.coach.ui.sheets.CoachSheet
import com.ctodrs.saqrcode.features.home.presentation.ProjectCard
import com.ctodrs.saqrcode.features.home.presentation.TemplateInfo
import com.ctodrs.saqrcode.features.home.presentation.branchOf
import com.ctodrs.saqrcode.features.home.presentation.templateGallery
import com.ctodrs.saqrcode.features.home.presentation.toCard
import com.ctodrs.saqrcode.features.home.ui.components.PackCard
import com.ctodrs.saqrcode.features.home.ui.components.ProjectRow
import com.ctodrs.saqrcode.features.home.ui.components.TemplateCard
import com.ctodrs.saqrcode.features.home.ui.dialogs.CreatePackDialog
import com.ctodrs.saqrcode.features.home.ui.dialogs.CreateProjectDialog
import com.ctodrs.saqrcode.features.home.ui.sections.Hero
import com.ctodrs.saqrcode.features.home.ui.sections.SetupBanner
import com.ctodrs.saqrcode.features.home.ui.sections.UpgradeBanner
import com.ctodrs.saqrcode.shared.components.PaywallDialog

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onSettings: () -> Unit, onPaywall: () -> Unit = {}) {
    val haptics = com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics()
    val app = SaqrApp.instance
    val version by app.settings.version.collectAsState()
    var refresh by remember { mutableIntStateOf(0) }
    val projects = remember(refresh) {
        val builds = app.builds
        app.projects.list().map { p -> p.toCard().copy(branch = branchOf(p.dir), lastBuild = builds.last(p.name)) }
    }
    var create by remember { mutableStateOf<Template?>(null) }
    // v0.14 skill packs: installed .saqrpack bundles appear as home-screen templates
    var createPack by remember { mutableStateOf<SaqrPack?>(null) }
    val packs = remember(version, refresh) { SaqrPackCodec.decodePacks(app.settings.packsJson) }
    var toDelete by remember { mutableStateOf<String?>(null) }
    var gate by remember { mutableStateOf(false) }
    val c = Saqr.colors

    // v0.11: free tier caps the project count — attempts to create beyond it open the paywall.
    val limits = app.settings.limits()
    val capReached = !limits.unlimitedProjects && projects.size >= limits.maxProjects

    // v0.13.3 Saqr Coach: real signals only — a stored key, a project, the first command, a build.
    val coachSnap = remember(version, refresh) {
        val s = app.settings
        CoachSnapshot(
            hasKey = s.activeReady(),
            hasProject = projects.isNotEmpty(),
            hasFirstMessage = s.coachFirstMessageAt > 0L,
            hasBuildAttempt = app.builds.anyAttempt(),
            hasSuccessfulBuild = app.builds.anySuccess(),
        )
    }
    val coachProgress = remember(coachSnap) { app.settings.coachProgress() }
    var coachOpen by remember { mutableStateOf(false) }
    // stamp newly-completed steps with the time they first happened (the coach remembers its story)
    androidx.compose.runtime.LaunchedEffect(coachSnap) {
        val cur = app.settings.coachProgress()
        val merged = com.ctodrs.saqrcode.core.agent.CoachProgressCodec.merge(
            cur, SaqrCoach.steps(coachSnap).filter { it.done }.map { it.id }, System.currentTimeMillis())
        if (merged != cur) app.settings.coachProgressJson = com.ctodrs.saqrcode.core.agent.CoachProgressCodec.encode(merged)
    }
    // starter prompts follow the newest project's template family
    val coachTemplate = remember(refresh) {
        val latest = app.projects.list().firstOrNull()
        if (latest == null) "WEB"
        else SaqrCoach.guessTemplate(
            latest.dir.walkTopDown().onEnter { it.name !in setOf(".git", "node_modules", ".saqr") }
                .filter { it.isFile }.take(60).map { it.name }.toList())
    }

    HomeContent(
        projects = projects, needsProvider = version.let { !app.settings.activeReady() },
        projectCapReached = capReached,
        packs = packs,
        coachSnap = coachSnap, coachProgress = coachProgress, coachDismissed = app.settings.coachDismissed,
        onOpen = onOpen, onSettings = onSettings, onPaywall = onPaywall,
        onCreate = { if (capReached) gate = true else create = it ?: Template.WEB },
        onCreatePack = { if (capReached) gate = true else createPack = it },
        onDelete = { toDelete = it },
        onCoach = { coachOpen = true },
    )

    if (coachOpen) CoachSheet(
        snap = coachSnap, progress = coachProgress, template = coachTemplate,
        onDismiss = { coachOpen = false },
        onHide = { app.settings.coachDismissed = true; coachOpen = false },
    )

    PaywallDialog(show = gate, onDismiss = { gate = false }, onOpenPaywall = onPaywall)

    create?.let { tpl ->
        CreateProjectDialog(
            initial = tpl,
            onDismiss = { create = null },
            onCreate = { name, t -> app.projects.create(name, t).onSuccess { create = null; refresh++; onOpen(it.name) } },
        )
    }
    // v0.14 skill packs: creating from an installed pack materializes its template files + rules
    createPack?.let { pk ->
        CreatePackDialog(
            pack = pk,
            onDismiss = { createPack = null },
            onCreate = { name, p ->
                app.projects.create(name, SaqrPackCodec.packFiles(p, name))
                    .onSuccess { createPack = null; refresh++; onOpen(it.name) }
            },
        )
    }
    toDelete?.let { name ->
        AlertDialog(
            onDismissRequest = { toDelete = null }, containerColor = c.surface1,
            icon = { SIcon(Lucide.Trash2, size = 24.dp, tint = c.danger) },
            text = { Text(stringResource(R.string.delete_project_q, name), style = Saqr.type.body) },
            confirmButton = {
                TextButton(onClick = { haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.HEAVY); app.projects.get(name)?.let { app.projects.delete(it) }; app.builds.clear(name); toDelete = null; refresh++ }) {
                    Text(stringResource(R.string.delete), color = c.danger)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
    }
}
@Composable
fun HomeContent(
    projects: List<ProjectCard>, needsProvider: Boolean,
    projectCapReached: Boolean = false,
    packs: List<SaqrPack> = emptyList(),
    coachSnap: CoachSnapshot? = null,
    coachProgress: Map<String, Long> = emptyMap(),
    coachDismissed: Boolean = false,
    onOpen: (String) -> Unit, onSettings: () -> Unit, onPaywall: () -> Unit = {}, onCreate: (Template?) -> Unit,
    onCreatePack: (SaqrPack) -> Unit = {},
    onDelete: (String) -> Unit, onCoach: () -> Unit = {},
    now: Long = System.currentTimeMillis(),
) {
    val c = Saqr.colors
    LazyColumn(
        Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(start = Sp.lg, end = Sp.lg, bottom = Sp.xxxl),
        verticalArrangement = Arrangement.spacedBy(Sp.md),
    ) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = Sp.md, bottom = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                FalconMark(42.dp)
                Spacer(Modifier.width(Sp.md))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), style = Saqr.type.title2.copy(fontWeight = FontWeight.Bold), color = c.text1)
                    Text(stringResource(R.string.tagline), style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                GlassIconButton(Lucide.Star, stringResource(R.string.paywall_title), onPaywall)
                Spacer(Modifier.width(Sp.sm))
                GlassIconButton(Lucide.Settings, stringResource(R.string.settings), onSettings)
            }
        }
        item { Hero(onNew = { onCreate(null) }) }
        if (needsProvider) item { SetupBanner(onSettings) }
        if (projectCapReached) item { UpgradeBanner(onPaywall) }
        // v0.13.3: the learning path to the first successful build (hidden once dismissed)
        if (coachSnap != null && SaqrCoach.visible(coachDismissed)) item { CoachCard(coachSnap, coachProgress, onCoach) }
        if (projects.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.recent), Modifier.padding(top = Sp.md)) { Text("${projects.size}", style = Saqr.type.monoMicro, color = c.text3) } }
            items(projects, key = { it.name }) { p -> ProjectRow(p, now, { onOpen(p.name) }, { onDelete(p.name) }) }
        }
        item { SectionLabel(stringResource(R.string.templates), Modifier.padding(top = Sp.md)) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                templateGallery.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Sp.md)) {
                        row.forEach { t -> TemplateCard(t, Modifier.weight(1f)) { onCreate(t.template) } }
                    }
                }
            }
        }
        // v0.14 skill packs: installed .saqrpack bundles create full projects in one tap
        if (packs.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.pack_packs_label), Modifier.padding(top = Sp.md)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                    packs.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Sp.md)) {
                            row.forEach { p -> PackCard(p, Modifier.weight(1f)) { onCreatePack(p) } }
                        }
                    }
                }
            }
        }
        if (projects.isEmpty()) item {
            Text(stringResource(R.string.no_projects), style = Saqr.type.caption, color = c.text3, modifier = Modifier.fillMaxWidth().padding(top = Sp.sm),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        item { Spacer(Modifier.navigationBarsPadding()) }
    }
}
