package com.ctodrs.saqrcode.features.home.domain

import java.io.File

/** v0.1.96 · What a project is, read from its files (for the showcase subtitle). */
enum class ShowcaseKind(val label: String) {
    ANDROID("Android"), WEB("Web"), PYTHON("Python"), NODE("Node.js"), OTHER("Code");

    companion object {
        fun of(dir: File): ShowcaseKind = when {
            File(dir, "app/build.gradle.kts").isFile || File(dir, "app/build.gradle").isFile || File(dir, "build.gradle.kts").isFile -> ANDROID
            File(dir, "package.json").isFile -> NODE
            File(dir, "index.html").isFile -> WEB
            File(dir, "main.py").isFile || File(dir, "requirements.txt").isFile -> PYTHON
            else -> OTHER
        }
    }
}
