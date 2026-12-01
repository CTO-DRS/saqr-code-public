package com.ctodrs.saqrcode.services.terminal

import java.io.File
import java.io.IOException
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths

/** Path validation shared by archive extractors. All paths are confined to the extraction root. */
internal object ArchivePathGuard {
    @Throws(IOException::class)
    fun entry(root: File, archivePath: String): File {
        if (archivePath.isBlank()) throw IOException("Empty archive path")
        val member = parse(archivePath)
        if (member.isAbsolute || member.any { it.toString() == ".." }) {
            throw IOException("Unsafe archive path: $archivePath")
        }
        val rootPath = root.canonicalFile.toPath()
        val candidate = rootPath.resolve(member).normalize()
        if (candidate == rootPath || !candidate.startsWith(rootPath)) {
            throw IOException("Unsafe archive path: $archivePath")
        }
        val canonical = candidate.toFile().canonicalFile.toPath()
        if (!canonical.startsWith(rootPath)) throw IOException("Unsafe archive path: $archivePath")
        return candidate.toFile()
    }

    /** Map absolute archive links to the extraction root and reject links that escape it. */
    @Throws(IOException::class)
    fun symbolicLinkTarget(root: File, linkPath: String, target: String): Path {
        if (target.isBlank()) throw IOException("Empty symbolic link target")
        val rootPath = root.canonicalFile.toPath()
        val link = entry(root, linkPath).toPath()
        val rawTarget = parse(target)
        val resolved = if (rawTarget.isAbsolute) {
            rootPath.resolve(parse(target.trimStart('/'))).normalize()
        } else {
            link.parent.resolve(rawTarget).normalize()
        }
        if (resolved == link || !resolved.startsWith(rootPath) ||
            !resolved.toFile().canonicalFile.toPath().startsWith(rootPath)
        ) {
            throw IOException("Unsafe symbolic link target: $target")
        }
        return link.parent.relativize(resolved)
    }

    @Throws(IOException::class)
    fun hardLinkTarget(root: File, target: String): File {
        if (target.isBlank()) throw IOException("Empty hard link target")
        val raw = parse(target)
        val relative = if (raw.isAbsolute) target.trimStart('/') else target
        return entry(root, relative)
    }

    private fun parse(value: String): Path = try {
        Paths.get(value)
    } catch (e: InvalidPathException) {
        throw IOException("Invalid archive path", e)
    }
}
