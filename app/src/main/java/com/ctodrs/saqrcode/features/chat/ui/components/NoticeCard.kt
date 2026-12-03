package com.ctodrs.saqrcode.features.chat.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.ErrorExplainer
import com.ctodrs.saqrcode.core.agent.TeamCost
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.designsystem.components.errorExplanationRes

@Composable
internal fun NoticeCard(item: ChatItem.Notice) {
    val c = Saqr.colors
    if (item.kind == ChatItem.Notice.Kind.STOPPED) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape).padding(horizontal = Sp.md, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SIcon(Lucide.Square, size = 12.dp, tint = c.text2)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.stopped), style = Saqr.type.caption, color = c.text2)
            }
        }
        return
    }
    // v0.16 Chief mode: routine team events are a quiet pill; conflicts, failures and reassignments a warning card
    if (item.kind == ChatItem.Notice.Kind.TEAM && item.count in TEAM_PILLS) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(RoundedCornerShape(Radius.lg)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(Radius.lg))
                .padding(horizontal = Sp.md, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                SIcon(if (item.count == ChatItem.Notice.TEAM_STARTED) Lucide.User else Lucide.Users, size = 12.dp, tint = c.text2)
                Spacer(Modifier.width(6.dp))
                Text(teamNoticeText(item), style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2)
            }
        }
        return
    }
    // v0.17: router decisions and captured lessons are quiet pills (the audit log keeps the full line)
    // v0.18: an attached skill is a quiet pill too (the audit log keeps the full reason)
    if (item.kind == ChatItem.Notice.Kind.ROUTER || item.kind == ChatItem.Notice.Kind.LESSON || item.kind == ChatItem.Notice.Kind.SKILL) {
        val text = when (item.kind) {
            ChatItem.Notice.Kind.ROUTER -> {
                val p = item.text.split('|')
                stringResource(R.string.notice_router, p.getOrElse(0) { "" }, p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
            }
            ChatItem.Notice.Kind.SKILL -> {
                val p = item.text.split('|')
                stringResource(if (item.count == 1) R.string.notice_skill_named else R.string.notice_skill_auto,
                    p.getOrElse(0) { "" }, p.getOrElse(1) { "" })
            }
            else -> stringResource(if (item.count == 1) R.string.notice_lesson_updated else R.string.notice_lesson_new, item.text)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(RoundedCornerShape(Radius.lg)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(Radius.lg))
                .padding(horizontal = Sp.md, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                SIcon(when (item.kind) {
                    ChatItem.Notice.Kind.ROUTER -> Lucide.Route
                    ChatItem.Notice.Kind.SKILL -> Lucide.Sparkles
                    else -> Lucide.BookMarked
                }, size = 12.dp, tint = c.text2)
                Spacer(Modifier.width(6.dp))
                Text(text, style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2)
            }
        }
        return
    }
    val error = item.kind == ChatItem.Notice.Kind.ERROR
    val fg = if (error) c.danger else c.warning
    val bg = if (error) c.danger.copy(alpha = if (c.isDark) 0.08f else 0.06f) else c.warningBg
    val border = if (error) c.danger.copy(alpha = 0.4f) else c.warningBorder
    val shape = RoundedCornerShape(Radius.lg)
    Column(Modifier.fillMaxWidth().clip(shape).background(bg).border(1.dp, border, shape).padding(Sp.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(if (error) Lucide.CircleAlert else Lucide.TriangleAlert, size = 20.dp, tint = fg)
            Spacer(Modifier.width(Sp.sm))
            Text(stringResource(if (error) R.string.notice_error else R.string.notice_system),
                style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = fg)
        }
        Spacer(Modifier.height(Sp.sm))
        val body = when (item.kind) {
            ChatItem.Notice.Kind.STEP_LIMIT -> stringResource(R.string.notice_step_limit)
            ChatItem.Notice.Kind.RESTORED -> if (item.count >= 0) stringResource(R.string.notice_checkpoint_restored, item.text, item.count.toString())
                else stringResource(R.string.notice_restored, item.text)
            ChatItem.Notice.Kind.COMPACTED -> stringResource(R.string.notice_compacted)
            ChatItem.Notice.Kind.LOOP -> stringResource(R.string.notice_loop)
            ChatItem.Notice.Kind.PLANNED -> stringResource(R.string.notice_planned, item.count.coerceAtLeast(0).toString())
            ChatItem.Notice.Kind.DESERT -> stringResource(R.string.notice_desert)
            // v0.15 autonomous core
            ChatItem.Notice.Kind.VERIFY -> stringResource(when (item.count) {
                ChatItem.Notice.VERIFY_RETRY -> R.string.notice_verify_retry
                0 -> R.string.notice_verify_passed
                1 -> R.string.notice_verify_failed
                else -> R.string.notice_verify_unverified
            })
            ChatItem.Notice.Kind.BUDGET -> stringResource(when (item.text) {
                "time" -> R.string.notice_budget_time
                "daily_cap" -> R.string.notice_spend_cap_daily
                "monthly_cap" -> R.string.notice_spend_cap_monthly
                else -> R.string.notice_budget_cost
            })
            ChatItem.Notice.Kind.FALLBACK -> stringResource(R.string.notice_fallback, item.text)
            ChatItem.Notice.Kind.TEAM -> teamNoticeText(item)
            // v0.2.12 escalation brake
            ChatItem.Notice.Kind.GUARD -> if (item.count == ChatItem.Notice.GUARD_LINUX) stringResource(R.string.notice_guard_linux, item.text)
                else stringResource(R.string.notice_guard_brake)
            ChatItem.Notice.Kind.ERROR -> ErrorExplainer.fromOrdinal(item.count)?.takeIf { it != ErrorExplainer.Kind.OTHER }?.let {
                stringResource(errorExplanationRes(it) ?: R.string.err_tls) + "\n\n" + item.text
            } ?: item.text
            else -> item.text
        }
        Text(body, style = Saqr.type.bodySmall.copy(color = c.text1, textDirection = TextDirection.Content))
    }
}

internal val TEAM_PILLS = setOf(ChatItem.Notice.TEAM_SELECTED, ChatItem.Notice.TEAM_ESTIMATE, ChatItem.Notice.TEAM_COST, ChatItem.Notice.TEAM_STARTED)

/** v0.16: a team role's localized name. */
@Composable
internal fun roleName(role: AgentRole): String = stringResource(when (role) {
    AgentRole.CHIEF -> R.string.role_chief
    AgentRole.PLANNER -> R.string.role_planner
    AgentRole.RESEARCH -> R.string.role_research
    AgentRole.ARCHITECT -> R.string.role_architect
    AgentRole.DEVELOPER -> R.string.role_developer
    AgentRole.DEBUGGER -> R.string.role_debugger
    AgentRole.SECURITY -> R.string.role_security
    AgentRole.TESTER -> R.string.role_tester
    AgentRole.REVIEWER -> R.string.role_reviewer
    AgentRole.OPTIMIZER -> R.string.role_optimizer
    AgentRole.DOCUMENTATION -> R.string.role_documentation
    AgentRole.DEPLOYMENT -> R.string.role_deployment
    AgentRole.DESIGNER -> R.string.role_designer
    AgentRole.ANALYST -> R.string.role_analyst
})

@Composable
internal fun roleNameOf(id: String): String = AgentRoles.byId(id)?.let { roleName(it) } ?: id

/** v0.16: the localized text of a Chief-mode notice (its data is in [ChatItem.Notice.text], see the TEAM_* subtypes). */
@Composable
internal fun teamNoticeText(item: ChatItem.Notice): String {
    val p = item.text.split('|')
    fun at(i: Int) = p.getOrNull(i).orEmpty()
    return when (item.count) {
        ChatItem.Notice.TEAM_SELECTED -> if (item.text.isBlank()) stringResource(R.string.team_notice_no_team)
            else stringResource(R.string.team_notice_selected, item.text.split(',').map { roleNameOf(it) }.joinToString(stringResource(R.string.team_sep)))
        ChatItem.Notice.TEAM_ESTIMATE -> if (item.text.isBlank()) stringResource(R.string.team_notice_estimate_unpriced)
            else stringResource(R.string.team_notice_estimate, item.text)
        ChatItem.Notice.TEAM_COST -> {
            val names = AgentRoles.all.associateWith { roleName(it) }
            stringResource(R.string.team_notice_cost, TeamCost.line(TeamCost.decode(item.text)) { names[it] ?: it.nameEn })
        }
        ChatItem.Notice.TEAM_STARTED -> stringResource(R.string.team_notice_started, roleNameOf(at(0)), at(1))
        ChatItem.Notice.TEAM_REASSIGNED -> stringResource(R.string.team_notice_reassigned, at(1), roleNameOf(at(0)))
        ChatItem.Notice.TEAM_CONFLICT -> stringResource(R.string.team_notice_conflict, item.text)
        ChatItem.Notice.TEAM_FAILED -> stringResource(R.string.team_notice_failed, roleNameOf(at(0)), at(1), at(2))
        ChatItem.Notice.TEAM_GRAPH_FALLBACK -> stringResource(R.string.team_notice_graph_fallback)
        ChatItem.Notice.TEAM_REWORK -> stringResource(R.string.team_notice_rework, roleNameOf(at(0)), at(1))
        else -> item.text
    }
}
