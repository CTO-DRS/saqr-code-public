package com.ctodrs.saqrcode.features.home.presentation

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.data.Project
import com.ctodrs.saqrcode.data.Template

data class ProjectCard(val name: String, val modified: Long, val files: Int, val mainFile: String, val branch: String? = null, val lastBuild: com.ctodrs.saqrcode.data.BuildRecord? = null)
data class TemplateInfo(val template: Template, val title: Int, val desc: Int, val icon: String, val accent: Color)
val templateGallery = listOf(
    TemplateInfo(Template.WEB, R.string.tpl_web, R.string.tpl_web_desc, "index.html", Color(0xFFEF7B4D)),
    TemplateInfo(Template.PYTHON, R.string.tpl_python, R.string.tpl_python_desc, "main.py", Color(0xFF4B9CE2)),
    TemplateInfo(Template.NODE, R.string.tpl_node, R.string.tpl_node_desc, "index.js", Color(0xFF8CC84B)),
    TemplateInfo(Template.COMPOSE, R.string.tpl_compose, R.string.tpl_compose_desc, "MainActivity.kt", Color(0xFF8A6FE8)),
    TemplateInfo(Template.IME, R.string.tpl_ime, R.string.tpl_ime_desc, "ArabicImeService.kt", Color(0xFF3BA9A0)),
    TemplateInfo(Template.LITE_WEB, R.string.tpl_lite, R.string.tpl_lite_desc, "index.html", Color(0xFF4F8CFF)),
    TemplateInfo(Template.EMPTY, R.string.tpl_empty, R.string.tpl_empty_desc, "README.md", Color(0xFF8FA3B8)),
)
fun Project.toCard(): ProjectCard {
    val files = dir.walkTopDown().onEnter { it.name !in setOf(".git", "node_modules", ".saqr") }.filter { it.isFile }.take(2000).toList()
    val main = listOf("index.html", "main.py", "index.js", "package.json", "README.md").firstOrNull { java.io.File(dir, it).isFile }
        ?: files.firstOrNull()?.name ?: "README.md"
    return ProjectCard(name, modified, files.size, main)
}
/** v0.12: the project's current git branch, read straight from .git/HEAD (null when not a repo). */
fun branchOf(dir: java.io.File): String? = runCatching {
    val head = java.io.File(dir, ".git/HEAD")
    if (!head.isFile) return null
    val s = head.readText().trim()
    when {
        s.startsWith("ref: refs/heads/") -> s.removePrefix("ref: refs/heads/").take(60)
        s.length >= 7 -> s.take(7)
        else -> null
    }
}.getOrNull()
