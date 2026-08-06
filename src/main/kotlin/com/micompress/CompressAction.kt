package com.micompress

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Paths

private const val BASE = "https://micompress.com"
private const val UA = "micompress-jetbrains/0.1.0 (+https://micompress.com)"

private val EXT_CATEGORY = mapOf(
    "jpg" to "image", "jpeg" to "image", "png" to "image", "webp" to "image", "gif" to "image",
    "bmp" to "image", "tiff" to "image", "tif" to "image", "avif" to "image", "svg" to "image",
    "heic" to "image", "heif" to "image", "ico" to "image", "psd" to "image", "dng" to "image",
    "raw" to "image", "cr2" to "image", "arw" to "image", "nef" to "image",
    "mp4" to "video", "mov" to "video", "avi" to "video", "mkv" to "video", "webm" to "video",
    "mpeg" to "video", "mpg" to "video", "m4v" to "video", "wmv" to "video", "flv" to "video", "3gp" to "video",
    "mp3" to "audio", "wav" to "audio", "flac" to "audio", "ogg" to "audio", "m4a" to "audio",
    "aac" to "audio", "wma" to "audio", "opus" to "audio",
    "pdf" to "pdf",
    "csv" to "document", "json" to "document", "xml" to "document", "md" to "document",
    "odt" to "document", "ods" to "document", "docx" to "document", "doc" to "document",
    "ppt" to "document", "pptx" to "document", "xls" to "document", "xlsx" to "document",
    "epub" to "document", "html" to "document", "htm" to "document", "hwp" to "document",
    "txt" to "document", "rtf" to "document",
    "zip" to "archive", "7z" to "archive", "tar" to "archive", "gz" to "archive", "tgz" to "archive", "rar" to "archive",
)
private val CATEGORY_PATH = mapOf(
    "image" to "image-compressors", "video" to "video-compressors", "audio" to "audio-compressors",
    "document" to "document-compressors", "pdf" to "pdf-compressors", "archive" to "archive-compressors",
)

fun categoryPath(filename: String): String? {
    val ext = filename.substringAfterLast('.', "").lowercase()
    val category = EXT_CATEGORY[ext] ?: return null
    return CATEGORY_PATH[category]
}

class CompressAction : AnAction() {

    override fun update(e: AnActionEvent) {
        val files = e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY)
        e.presentation.isEnabledAndVisible =
            files != null && files.any { !it.isDirectory && categoryPath(it.name) != null }
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        val targets = e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY)
            ?.filter { !it.isDirectory && categoryPath(it.name) != null }
            ?.map { Triple(it.name, it.path, it.contentsToByteArray()) }
            ?: return
        if (targets.isEmpty()) return

        ApplicationManager.getApplication().executeOnPooledThread {
            var ok = 0
            val errors = ArrayList<String>()
            val client = HttpClient.newHttpClient()
            for ((name, path, bytes) in targets) {
                try {
                    val out = compressOne(client, name, path, bytes)
                    LocalFileSystem.getInstance().refreshAndFindFileByPath(out)
                    ok++
                } catch (ex: Exception) {
                    errors.add("$name: ${ex.message}")
                }
            }
            val type = if (errors.isEmpty()) NotificationType.INFORMATION else NotificationType.WARNING
            val message = "MiCompress: compressed $ok/${targets.size} file(s)" +
                if (errors.isEmpty()) "" else " · ${errors.size} failed"
            notify(project, message, type)
        }
    }

    private fun compressOne(client: HttpClient, name: String, path: String, bytes: ByteArray): String {
        val category = categoryPath(name) ?: throw IllegalArgumentException("Unsupported file type")
        val boundary = "----MiCompress" + System.nanoTime()
        val body = multipart(boundary, name, bytes)

        val req = HttpRequest.newBuilder(URI.create("$BASE/$category/compress"))
            .header("Content-Type", "multipart/form-data; boundary=$boundary")
            .header("Accept", "application/json")
            .header("User-Agent", UA)
            .POST(HttpRequest.BodyPublishers.ofByteArray(body))
            .build()
        val resp = client.send(req, HttpResponse.BodyHandlers.ofString())
        val json = resp.body()
        val downloadUrl = Regex("\"downloadUrl\":\"([^\"]+)\"").find(json)?.groupValues?.get(1)
            ?: throw RuntimeException(extractError(json, resp.statusCode()))

        val dlReq = HttpRequest.newBuilder(URI.create(BASE + downloadUrl))
            .header("User-Agent", UA).GET().build()
        val dlResp = client.send(dlReq, HttpResponse.BodyHandlers.ofByteArray())
        if (dlResp.statusCode() != 200) throw RuntimeException("Download failed (HTTP ${dlResp.statusCode()})")

        val dot = path.lastIndexOf('.')
        val outPath = if (dot > 0) path.substring(0, dot) + "-min" + path.substring(dot) else "$path-min"
        Files.write(Paths.get(outPath), dlResp.body())
        return outPath
    }

    private fun multipart(boundary: String, filename: String, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val crlf = "\r\n"
        fun write(s: String) = out.write(s.toByteArray(Charsets.UTF_8))
        write("--$boundary$crlf")
        write("Content-Disposition: form-data; name=\"preset\"$crlf$crlf")
        write("recommended$crlf")
        write("--$boundary$crlf")
        write("Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"$crlf")
        write("Content-Type: application/octet-stream$crlf$crlf")
        out.write(content)
        write(crlf)
        write("--$boundary--$crlf")
        return out.toByteArray()
    }

    private fun extractError(json: String, status: Int): String {
        val m = Regex("\"error\":\"([^\"]+)\"").find(json)
        return m?.groupValues?.get(1) ?: "HTTP $status"
    }

    private fun notify(project: Project?, message: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("MiCompress")
            .createNotification(message, type)
            .notify(project)
    }
}
