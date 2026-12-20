package com.openminis.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * A locally imported Minis theme pack.
 *
 * The format is a superset of the "美化中心 / Operit" theme.json pack:
 * `images` maps preference-style keys (background_image_uri, bubble_user_image_uri,
 * bubble_ai_image_uri, input_image_uri) to files inside the zip, and
 * `strings` / `booleans` / `floats` / `ints` carry the same snake_case keys the
 * Operit theme manager uses (bubble_user_bubble_color, bubble_user_text_color,
 * background_image_opacity, use_background_blur, background_blur_radius, ...).
 *
 * Image fields store a file name relative to `files/minis-themes/<id>/`; use
 * [MinisThemeCenter.assetPath] to turn it into an absolute path.
 */
@Immutable
data class MinisThemeSpec(
    val id: String,
    val name: String,
    val description: String = "",
    val darkPreferred: Boolean? = null,
    val primaryColor: Int? = null,
    val backgroundImage: String? = null,
    val backgroundOpacity: Float = 0.35f,
    val backgroundBlur: Boolean = false,
    val backgroundBlurRadius: Float = 12f,
    val userBubbleImage: String? = null,
    val userBubbleColor: Int? = null,
    val userTextColor: Int? = null,
    val userCropLeft: Float = 0f,
    val userCropTop: Float = 0f,
    val userCropRight: Float = 0f,
    val userCropBottom: Float = 0f,
    val aiBubbleImage: String? = null,
    val aiBubbleColor: Int? = null,
    val aiTextColor: Int? = null,
    val aiCropLeft: Float = 0f,
    val aiCropTop: Float = 0f,
    val aiCropRight: Float = 0f,
    val aiCropBottom: Float = 0f,
    val inputImage: String? = null,
    val inputColor: Int? = null,
    val fontFile: String? = null,
) {
    fun hasAnything(): Boolean =
        backgroundImage != null || userBubbleImage != null || userBubbleColor != null ||
            userTextColor != null || aiBubbleImage != null || aiBubbleColor != null ||
            aiTextColor != null || inputImage != null || inputColor != null || fontFile != null
}

sealed class ThemeImportResult {
    data class Success(val spec: MinisThemeSpec) : ThemeImportResult()
    data class Failure(val message: String) : ThemeImportResult()
}

object MinisThemeCenter {
    const val PART_WALLPAPER = 1
    const val PART_BUBBLES = 2
    const val PART_FONT = 4
    const val PART_INPUT = 8
    const val PART_ALL = 15

    private const val PREFS = "minis_theme_center"
    private const val KEY_ACTIVE = "active_id"
    private const val KEY_PARTS = "parts_mask"

    private const val MAX_ENTRIES = 2048
    private const val MAX_ENTRY_BYTES = 32L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 96L * 1024 * 1024
    private const val MAX_MANIFEST_BYTES = 1024L * 1024

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var prefs: SharedPreferences? = null

    private val _themes = MutableStateFlow<List<MinisThemeSpec>>(emptyList())
    val themes: StateFlow<List<MinisThemeSpec>> = _themes

    private val _active = MutableStateFlow<MinisThemeSpec?>(null)
    val active: StateFlow<MinisThemeSpec?> = _active

    private val _parts = MutableStateFlow(PART_ALL)
    val parts: StateFlow<Int> = _parts

    fun init(context: Context) {
        val app = context.applicationContext
        if (appContext === app && prefs != null) return
        appContext = app
        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _parts.value = p.getInt(KEY_PARTS, PART_ALL)
        val list = readThemes()
        _themes.value = list
        _active.value = list.firstOrNull { it.id == p.getString(KEY_ACTIVE, null) }
    }

    private fun themesRoot(): File? = appContext?.let { File(it.filesDir, "minis-themes") }

    fun assetPath(spec: MinisThemeSpec, name: String?): String? {
        if (name.isNullOrEmpty()) return null
        val root = themesRoot() ?: return null
        return File(File(root, spec.id), name).absolutePath
    }

    // ------------------------------------------------------------ state ops

    fun applyTheme(id: String) {
        val spec = _themes.value.firstOrNull { it.id == id } ?: return
        prefs?.edit()?.putString(KEY_ACTIVE, id)?.apply()
        _active.value = spec
    }

    fun clearActive() {
        prefs?.edit()?.remove(KEY_ACTIVE)?.apply()
        _active.value = null
    }

    fun deleteTheme(id: String) {
        val root = themesRoot() ?: return
        val dir = File(root, id)
        if (dir.exists()) dir.deleteRecursively()
        if (_active.value?.id == id) clearActive()
        refresh()
    }

    fun setPart(part: Int, enabled: Boolean) {
        val cur = _parts.value
        val next = if (enabled) cur or part else cur and part.inv()
        _parts.value = next
        prefs?.edit()?.putInt(KEY_PARTS, next)?.apply()
    }

    private fun refresh() {
        val list = readThemes()
        _themes.value = list
        val activeId = prefs?.getString(KEY_ACTIVE, null)
        _active.value = list.firstOrNull { it.id == activeId }
    }

    // ------------------------------------------------------------ read/write

    private fun firstExistingImage(dirName: String): String? {
        val root = themesRoot() ?: return null
        val dir = File(root, dirName)
        for (n in listOf("background.png", "background.jpg", "background.jpeg", "background.webp", "wallpaper.png", "wallpaper.jpg", "wallpaper.webp")) {
            if (File(dir, n).isFile) return n
        }
        return null
    }

    private fun readThemes(): List<MinisThemeSpec> {
        val root = themesRoot() ?: return emptyList()
        val dirs = root.listFiles() ?: return emptyList()
        val out = ArrayList<MinisThemeSpec>()
        for (d in dirs) {
            if (!d.isDirectory) continue
            val f = File(d, "theme.minis.json")
            if (f.isFile) {
                runCatching { out.add(specFromJson(JSONObject(f.readText()), d.name)) }
                continue
            }
            // [minis-theme-center-fix] Convenience: a theme directory the user
            // drops in by hand often has just the image (and maybe theme.json
            // or info.json) with no converted manifest. Synthesise a spec.
            if (true) {
                runCatching {
                    val img = d.listFiles()?.firstOrNull { g ->
                        g.isFile && g.name.lowercase().let { n ->
                            n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp")
                        }
                    }
                    if (img != null) {
                        val info = File(d, "info.json").takeIf { it.isFile }
                            ?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }
                        val title = info?.optStringOrNull("title") ?: info?.optStringOrNull("name") ?: d.name
                        out.add(
                            MinisThemeSpec(
                                id = d.name,
                                name = title,
                                backgroundImage = img.name,
                                backgroundOpacity = 1f,
                            ),
                        )
                    }
                }
            }
        }
        return out.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
    }

    private fun specToJson(s: MinisThemeSpec): JSONObject {
        val o = JSONObject()
        o.put("format", "minis-theme-1")
        o.put("id", s.id)
        o.put("name", s.name)
        o.put("description", s.description)
        s.darkPreferred?.let { o.put("darkPreferred", it) }
        s.primaryColor?.let { o.put("primaryColor", it) }
        s.backgroundImage?.let { o.put("backgroundImage", it) }
        o.put("backgroundOpacity", s.backgroundOpacity.toDouble())
        o.put("backgroundBlur", s.backgroundBlur)
        o.put("backgroundBlurRadius", s.backgroundBlurRadius.toDouble())
        s.userBubbleImage?.let { o.put("userBubbleImage", it) }
        s.userBubbleColor?.let { o.put("userBubbleColor", it) }
        s.userTextColor?.let { o.put("userTextColor", it) }
        o.put("userCropLeft", s.userCropLeft.toDouble())
        o.put("userCropTop", s.userCropTop.toDouble())
        o.put("userCropRight", s.userCropRight.toDouble())
        o.put("userCropBottom", s.userCropBottom.toDouble())
        s.aiBubbleImage?.let { o.put("aiBubbleImage", it) }
        s.aiBubbleColor?.let { o.put("aiBubbleColor", it) }
        s.aiTextColor?.let { o.put("aiTextColor", it) }
        o.put("aiCropLeft", s.aiCropLeft.toDouble())
        o.put("aiCropTop", s.aiCropTop.toDouble())
        o.put("aiCropRight", s.aiCropRight.toDouble())
        o.put("aiCropBottom", s.aiCropBottom.toDouble())
        s.inputImage?.let { o.put("inputImage", it) }
        s.inputColor?.let { o.put("inputColor", it) }
        s.fontFile?.let { o.put("fontFile", it) }
        return o
    }

    private fun specFromJson(o: JSONObject, dirName: String): MinisThemeSpec = MinisThemeSpec(
        id = dirName,
        name = o.optStringOrNull("name") ?: "主题",
        description = o.optStringOrNull("description").orEmpty(),
        darkPreferred = o.optBoolOrNull("darkPreferred"),
        primaryColor = o.optIntOrNull("primaryColor"),
    // [minis-theme-center-fix] Stored name wins, then the conventional
    // file names a hand-made pack may use.
    backgroundImage = o.optStringOrNull("backgroundImage") ?: firstExistingImage(dirName),
        backgroundOpacity = o.optFloat("backgroundOpacity", 0.35f),
        backgroundBlur = o.optBool("backgroundBlur", false),
        backgroundBlurRadius = o.optFloat("backgroundBlurRadius", 12f),
        userBubbleImage = o.optStringOrNull("userBubbleImage"),
        userBubbleColor = o.optIntOrNull("userBubbleColor"),
        userTextColor = o.optIntOrNull("userTextColor"),
        userCropLeft = o.optFloat("userCropLeft", 0f),
        userCropTop = o.optFloat("userCropTop", 0f),
        userCropRight = o.optFloat("userCropRight", 0f),
        userCropBottom = o.optFloat("userCropBottom", 0f),
        aiBubbleImage = o.optStringOrNull("aiBubbleImage"),
        aiBubbleColor = o.optIntOrNull("aiBubbleColor"),
        aiTextColor = o.optIntOrNull("aiTextColor"),
        aiCropLeft = o.optFloat("aiCropLeft", 0f),
        aiCropTop = o.optFloat("aiCropTop", 0f),
        aiCropRight = o.optFloat("aiCropRight", 0f),
        aiCropBottom = o.optFloat("aiCropBottom", 0f),
        inputImage = o.optStringOrNull("inputImage"),
        inputColor = o.optIntOrNull("inputColor"),
        fontFile = o.optStringOrNull("fontFile"),
    )

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optBoolOrNull(key: String): Boolean? =
        if (has(key) && !isNull(key)) optBoolean(key) else null

    private fun JSONObject.optBool(key: String, def: Boolean): Boolean =
        if (has(key) && !isNull(key)) optBoolean(key, def) else def

    private fun JSONObject.optFloat(key: String, def: Float): Float =
        if (has(key) && !isNull(key)) optDouble(key, def.toDouble()).toFloat() else def

    // ------------------------------------------------------------ import

    suspend fun importTheme(uri: Uri): ThemeImportResult = withContext(Dispatchers.IO) {
        val ctx = appContext ?: return@withContext ThemeImportResult.Failure("主题中心未初始化")
        try {
            val display = displayName(ctx, uri)
            val temp = File(ctx.cacheDir, "minis-theme-import.tmp")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { out -> copyBounded(input, out) }
            } ?: return@withContext ThemeImportResult.Failure("无法读取所选文件")
            try {
                importFile(temp, display)
            } finally {
                temp.delete()
            }
        } catch (t: Throwable) {
            ThemeImportResult.Failure(t.message ?: "导入失败")
        }
    }

    private fun displayName(ctx: Context, uri: Uri): String {
        runCatching {
            ctx.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (i >= 0) c.getString(i)?.let { if (it.isNotBlank()) return it }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "主题"
    }

    private fun copyBounded(input: InputStream, out: OutputStream) {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_TOTAL_BYTES + 8L * 1024 * 1024) throw IllegalStateException("文件太大")
            out.write(buf, 0, n)
        }
    }

    private fun newId(): String {
        val t = java.lang.Long.toString(System.currentTimeMillis(), 36)
        val r = Integer.toString((Math.random() * 1296).toInt(), 36)
        return "t$t$r"
    }

    private fun importFile(file: File, name: String): ThemeImportResult {
        val ctx = appContext ?: return ThemeImportResult.Failure("主题中心未初始化")
        val head = ByteArray(2)
        file.inputStream().use { it.read(head) }
        val isZip = head[0].toInt() == 0x50 && head[1].toInt() == 0x4B
        if (!isZip) {
            val lower = name.lowercase()
            if (lower.endsWith(".ttf") || lower.endsWith(".otf")) {
                return importFontFile(file, name)
            }
            return ThemeImportResult.Failure("不是有效的主题包：需要 zip 或 ttf/otf 字体")
        }
        return importZip(file, name)
    }

    private fun readEntryBytes(zf: ZipFile, entry: ZipEntry, max: Long): ByteArray? {
        val declared = entry.size
        if (declared > max) return null
        zf.getInputStream(entry).use { input ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                total += n
                if (total > max) return null
                buf.write(chunk, 0, n)
            }
            return buf.toByteArray()
        }
    }

    private fun importZip(file: File, fileName: String): ThemeImportResult {
        val zf: ZipFile = try {
            ZipFile(file)
        } catch (t: Throwable) {
            return ThemeImportResult.Failure("ZIP 无法打开：${t.message ?: "格式错误"}")
        }
        try {
            val entries = ArrayList<ZipEntry>()
            val byLower = HashMap<String, ZipEntry>()
            var declaredTotal = 0L
            val en = zf.entries()
            while (en.hasMoreElements()) {
                val e = en.nextElement()
                if (e.isDirectory) continue
                val path = e.name.replace('\\', '/')
                if (path.startsWith("/") || path.split('/').any { it == ".." }) {
                    return ThemeImportResult.Failure("压缩包里有不安全的路径")
                }
                if (entries.size >= MAX_ENTRIES) return ThemeImportResult.Failure("压缩包内文件太多（超过 $MAX_ENTRIES 个）")
                if (e.size > MAX_ENTRY_BYTES) return ThemeImportResult.Failure("压缩包里有单个文件超过 32 MB")
                if (e.size > 0) {
                    declaredTotal += e.size
                    if (declaredTotal > MAX_TOTAL_BYTES) return ThemeImportResult.Failure("解压后超过 96 MB，已停止导入")
                }
                entries.add(e)
                byLower[path.lowercase()] = e
            }
            if (entries.isEmpty()) return ThemeImportResult.Failure("这个压缩包是空的")

            val manifest = byLower["theme.json"] ?: entries.firstOrNull { e ->
                val p = e.name.replace('\\', '/').lowercase()
                p.endsWith("/theme.json") && p.count { it == '/' } == 1
            }
            if (manifest != null) return importManifestZip(zf, entries, byLower, manifest, fileName)

            val fontEntry = entries.firstOrNull { e ->
                val p = e.name.replace('\\', '/').lowercase()
                (p.endsWith(".ttf") || p.endsWith(".otf")) && !p.contains("subset") && !p.startsWith("__macosx/")
            }
            if (fontEntry != null) {
                val id = newId()
                val dir = File(themesRoot()!!, id)
                if (!dir.mkdirs()) return ThemeImportResult.Failure("无法创建主题目录")
                val ext = if (fontEntry.name.lowercase().endsWith(".otf")) "otf" else "ttf"
                val bytes = readEntryBytes(zf, fontEntry, MAX_ENTRY_BYTES) ?: return ThemeImportResult.Failure("字体读取失败")
                File(dir, "font.$ext").writeBytes(bytes)
                val nm = fileName.substringBeforeLast('.').ifBlank { "字体" }
                val spec = MinisThemeSpec(id = id, name = nm, fontFile = "font.$ext")
                File(dir, "theme.minis.json").writeText(specToJson(spec).toString())
                refresh()
                return ThemeImportResult.Success(spec)
            }
            return importLegacyZip(zf, entries, byLower, fileName)
        } catch (t: Throwable) {
            return ThemeImportResult.Failure(t.message ?: "导入失败")
        } finally {
            runCatching { zf.close() }
        }
    }

    private fun importFontFile(file: File, fileName: String): ThemeImportResult {
        val root = themesRoot() ?: return ThemeImportResult.Failure("主题中心未初始化")
        val id = newId()
        val dir = File(root, id)
        if (!dir.mkdirs()) return ThemeImportResult.Failure("无法创建主题目录")
        val ext = if (fileName.lowercase().endsWith(".otf")) "otf" else "ttf"
        file.inputStream().use { ins -> File(dir, "font.$ext").outputStream().use { ins.copyTo(it) } }
        val nm = fileName.substringBeforeLast('.').ifBlank { "字体" }
        val spec = MinisThemeSpec(id = id, name = nm, fontFile = "font.$ext")
        File(dir, "theme.minis.json").writeText(specToJson(spec).toString())
        refresh()
        return ThemeImportResult.Success(spec)
    }

    private fun importManifestZip(
        zf: ZipFile,
        entries: List<ZipEntry>,
        byLower: Map<String, ZipEntry>,
        manifest: ZipEntry,
        fileName: String,
    ): ThemeImportResult {
        val rootBytes = readEntryBytes(zf, manifest, MAX_MANIFEST_BYTES)
            ?: return ThemeImportResult.Failure("theme.json 太大或读取失败")
        val text = String(rootBytes, Charsets.UTF_8).trim().removePrefix("\uFEFF")
        val root = runCatching { JSONObject(text) }.getOrNull()
            ?: return ThemeImportResult.Failure("theme.json 解析失败")

        // [minis-theme-center-fix] Operit / 美化中心 packs nest the real values
        // one level down under the component name ("surface", "global", ...):
        //   "images": {"surface": {"background_image_uri": "x.png"}}
        //   "floats": {"surface": {"background_image_opacity": 0.8}}
        // Earlier versions only read the flat form, so nested packs imported
        // with no wallpaper/colours. Flatten: own value first, then the nested
        // section objects (own keys before nested ones).
        fun flatSection(root: JSONObject, key: String): JSONObject {
            val out = JSONObject()
            val sections = root.optJSONObject(key)
            if (sections != null) {
                val nested = ArrayList<JSONObject>()
                val itKeys = sections.keys()
                while (itKeys.hasNext()) {
                    val k = itKeys.next()
                    sections.optJSONObject(k)?.let { nested.add(it) }
                }
                for (n in nested) {
                    val ks = n.keys()
                    while (ks.hasNext()) {
                        val k = ks.next()
                        if (!out.has(k)) out.put(k, n.opt(k))
                    }
                }
                val top = sections.keys()
                while (top.hasNext()) {
                    val k = top.next()
                    if (sections.optJSONObject(k) == null) out.put(k, sections.opt(k))
                }
            }
            // Also accept the values sitting directly on the root object.
            val rk = root.keys()
            while (rk.hasNext()) {
                val k = rk.next()
                if (key != "images" && !out.has(k) && root.optJSONObject(k) == null) out.put(k, root.opt(k))
            }
            return out
        }

        val strings = flatSection(root, "strings")
        val booleans = flatSection(root, "booleans")
        val floats = flatSection(root, "floats")
        val ints = flatSection(root, "ints")
        val images = flatSection(root, "images")

        val manifestPrefix = manifest.name.replace('\\', '/').let {
            if (it.contains('/')) it.substringBeforeLast('/') + "/" else ""
        }

        fun findEntry(rel: String?): ZipEntry? {
            if (rel.isNullOrBlank()) return null
            val p = rel.replace('\\', '/').trim().removePrefix("/").lowercase()
            byLower[p]?.let { return it }
            byLower[manifestPrefix + p]?.let { return it }
            return null
        }

        val root0 = themesRoot() ?: return ThemeImportResult.Failure("主题中心未初始化")
        val id = newId()
        val dir = File(root0, id)
        if (!dir.mkdirs()) return ThemeImportResult.Failure("无法创建主题目录")

        val used = HashSet<String>()
        fun uniqueName(original: String, fallback: String): String {
            var base = original.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._\\-]"), "_")
            if (base.isBlank() || base == "." || base == "..") base = fallback
            var candidate = base
            var n = 1
            while (!used.add(candidate.lowercase())) {
                n += 1
                candidate = "${n}_$base"
            }
            return candidate
        }

        fun extract(rel: String?, fallback: String): String? {
            val e = findEntry(rel) ?: return null
            val bytes = readEntryBytes(zf, e, MAX_ENTRY_BYTES) ?: return null
            val name = uniqueName(e.name.replace('\\', '/'), fallback)
            runCatching { File(dir, name).writeBytes(bytes) }.getOrElse { return null }
            return name
        }

        val bgFile = extract(images.optStringOrNull("background_image_uri"), "background")
        val userImg = extract(images.optStringOrNull("bubble_user_image_uri"), "bubble_user")
        val aiImg = extract(images.optStringOrNull("bubble_ai_image_uri"), "bubble_ai")
        val inputImg = extract(images.optStringOrNull("input_image_uri"), "input")

        var fontName: String? = extract(strings.optStringOrNull("custom_font_path"), "font")
        if (fontName == null) {
            val f = entries.firstOrNull { e ->
                val p = e.name.replace('\\', '/').lowercase()
                (p.endsWith(".ttf") || p.endsWith(".otf")) && !p.contains("subset") && !p.startsWith("__macosx/")
            }
            if (f != null) {
                val bytes = readEntryBytes(zf, f, MAX_ENTRY_BYTES)
                if (bytes != null) {
                    val name = uniqueName(f.name.replace('\\', '/'), "font")
                    if (runCatching { File(dir, name).writeBytes(bytes) }.isSuccess) fontName = name
                }
            }
        }

        fun themeColor(vararg keys: String): Int? {
            for (k in keys) {
                colorOf(strings.opt(k))?.let { return it }
                colorOf(ints.opt(k))?.let { return it }
            }
            return null
        }

        fun frac(key: String): Float =
            if (floats.has(key) && !floats.isNull(key)) {
                floats.optDouble(key, 0.0).toFloat().coerceIn(0f, 0.9f)
            } else 0f

        val name = root.optStringOrNull("name")
            ?: fileName.substringBeforeLast('.').ifBlank { "主题" }
        val desc = root.optStringOrNull("description").orEmpty()
        val darkPreferred = if (root.has("dark") && !root.isNull("dark")) root.optBoolean("dark") else null
        val primary = colorOf(root.opt("primaryHex")) ?: colorOf(root.opt("primary"))
        val bgOpacity = if (floats.has("background_image_opacity")) {
            floats.optDouble("background_image_opacity", 0.35).toFloat().coerceIn(0.05f, 1f)
        } else 0.35f
        val bgBlur = booleans.optBoolean("use_background_blur", false)
        val bgBlurRadius = if (floats.has("background_blur_radius")) {
            // Operit stores this as a 0..1 fraction of the view size; older
            // packs used raw dp. Treat <= 1 as fraction (x40dp), else dp.
            val rawBlur = floats.optDouble("background_blur_radius", 12.0).toFloat()
            if (rawBlur <= 1f) (rawBlur * 40f).coerceIn(0f, 40f) else rawBlur.coerceIn(0f, 40f)
        } else 12f

        val spec = MinisThemeSpec(
            id = id,
            name = name,
            description = desc,
            darkPreferred = darkPreferred,
            primaryColor = primary,
            backgroundImage = bgFile,
            backgroundOpacity = bgOpacity,
            backgroundBlur = bgBlur,
            backgroundBlurRadius = bgBlurRadius,
            userBubbleImage = userImg,
            userBubbleColor = themeColor("bubble_user_bubble_color"),
            userTextColor = themeColor("bubble_user_text_color"),
            userCropLeft = frac("bubble_user_image_crop_left"),
            userCropTop = frac("bubble_user_image_crop_top"),
            userCropRight = frac("bubble_user_image_crop_right"),
            userCropBottom = frac("bubble_user_image_crop_bottom"),
            aiBubbleImage = aiImg,
            aiBubbleColor = themeColor("bubble_ai_bubble_color"),
            aiTextColor = themeColor("bubble_ai_text_color"),
            aiCropLeft = frac("bubble_ai_image_crop_left"),
            aiCropTop = frac("bubble_ai_image_crop_top"),
            aiCropRight = frac("bubble_ai_image_crop_right"),
            aiCropBottom = frac("bubble_ai_image_crop_bottom"),
            inputImage = inputImg,
            inputColor = themeColor("input_background_color"),
            fontFile = fontName,
        )
        if (!spec.hasAnything()) {
            dir.deleteRecursively()
            return ThemeImportResult.Failure("主题包里没有可用的壁纸、气泡、输入栏或字体")
        }
        File(dir, "theme.minis.json").writeText(specToJson(spec).toString())
        refresh()
        return ThemeImportResult.Success(spec)
    }

    /** Old-style QQ / 美化素材包：只认标准素材文件名。 */
    private fun importLegacyZip(
        zf: ZipFile,
        entries: List<ZipEntry>,
        byLower: Map<String, ZipEntry>,
        fileName: String,
    ): ThemeImportResult {
        fun stemLower(e: ZipEntry): String {
            val n = e.name.replace('\\', '/')
            val base = n.substringAfterLast('/')
            return base.substringBeforeLast('.').lowercase()
        }
        val wanted = mapOf(
            "skin_chat_background" to "background",
            "skin_aio_user_bubble_nor" to "bubble_user",
            "skin_aio_friend_bubble_nor" to "bubble_ai",
            "skin_aio_input_bg" to "input",
        )
        val picked = HashMap<String, ZipEntry>()
        for (e in entries) {
            val slot = wanted[stemLower(e)] ?: continue
            picked.putIfAbsent(slot, e)
        }
        if (picked.isEmpty()) {
            return ThemeImportResult.Failure(
                "压缩包里没有 theme.json，也没认出任何美化素材（skin_chat_background 等）"
            )
        }
        val root = themesRoot() ?: return ThemeImportResult.Failure("主题中心未初始化")
        val id = newId()
        val dir = File(root, id)
        if (!dir.mkdirs()) return ThemeImportResult.Failure("无法创建主题目录")

        fun extract(slot: String): String? {
            val e = picked[slot] ?: return null
            val bytes = readEntryBytes(zf, e, MAX_ENTRY_BYTES) ?: return null
            val base = e.name.replace('\\', '/').substringAfterLast('/')
            val safeBase = base.replace(Regex("[^A-Za-z0-9._\\-]"), "_").ifBlank { slot }
            val target = "${slot}_$safeBase"
            return if (runCatching { File(dir, target).writeBytes(bytes) }.isSuccess) target else null
        }

        val spec = MinisThemeSpec(
            id = id,
            name = fileName.substringBeforeLast('.').ifBlank { "主题" },
            backgroundImage = extract("background"),
            backgroundOpacity = 0.6f,
            userBubbleImage = extract("bubble_user"),
            aiBubbleImage = extract("bubble_ai"),
            inputImage = extract("input"),
        )
        if (!spec.hasAnything()) {
            dir.deleteRecursively()
            return ThemeImportResult.Failure("素材提取失败")
        }
        File(dir, "theme.minis.json").writeText(specToJson(spec).toString())
        refresh()
        return ThemeImportResult.Success(spec)
    }

    // ------------------------------------------------------------ colors

    private fun colorOf(v: Any?): Int? = when (v) {
        null -> null
        is Int -> v
        is Long -> v.toInt()
        is Number -> v.toLong().toInt()
        is String -> parseColorString(v)
        else -> null
    }

    private fun parseColorString(raw: String): Int? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        return try {
            when {
                t.startsWith("#") -> {
                    val hex = t.substring(1)
                    when (hex.length) {
                        6 -> (0xFF000000L or hex.toLong(16)).toInt()
                        8 -> hex.toLong(16).toInt()
                        else -> null
                    }
                }
                t.startsWith("0x", ignoreCase = true) -> t.substring(2).toLong(16).toInt()
                else -> t.toLongOrNull()?.toInt()
            }
        } catch (t2: Throwable) {
            null
        }
    }
}
