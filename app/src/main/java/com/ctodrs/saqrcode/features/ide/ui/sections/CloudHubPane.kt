package com.ctodrs.saqrcode.features.ide.ui.sections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.features.chat.ui.components.CloudHubCards
import com.ctodrs.saqrcode.service.AgentRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SAQR AI phase 5 · the CloudHub's machines with their controls. [resource] = one project's machine
 * (its chat); null = every open machine (the SAQR AI chat and «كمبيوتر صقر»). While shown it also
 * closes machines idle past their limit, so a machine the user holds never runs on forever.
 */
@Composable
fun CloudHubPane(resource: String?, modifier: Modifier = Modifier, inset: Boolean = true) {
    val hub = AgentRuntime.cloudHub
    val all by hub.views.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { while (true) { delay(30_000); hub.sweepIdle() } }
    val shown: List<CloudHub.View> = all.values.filter { it.status != CloudHub.Status.CLOSED && (resource == null || it.resource == resource) }
        .sortedBy { it.resource }
    CloudHubCards(
        shown,
        onTake = { hub.userTake(it) },
        onHandBack = { hub.userHandBack(it) },
        onStop = { hub.stop(it) },
        onRun = { r, cmd -> scope.launch(Dispatchers.IO) { hub.userRun(r, cmd) } },
        modifier = modifier, inset = inset,
    )
}
