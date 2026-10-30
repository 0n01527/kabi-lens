package com.signswipe.app.security

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SEC-01..04 (v1.3): what a learner gives up when they install the app on a slow café or airport Wi-Fi.
 * The answer must stay "nothing": lessons never touch the network (v1.10: only the opt-in AI reading does, HTTPS only),
 * nothing another app can poke, no secrets in the APK or repo.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SecurityAuditTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test fun `SEC-01 lessons are offline, the only network use is the opt-in AI reading over HTTPS`() {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS)
        val perms = info.requestedPermissions.orEmpty().toList()
        // v1.10 FR-180: INTERNET exists for "Ask AI" only; v1.5: CAMERA for the reader; no storage access.
        assertTrue("android.permission.INTERNET" in perms && "android.permission.CAMERA" in perms, "requested: $perms")
        assertFalse(perms.any { it.contains("STORAGE") || it.contains("MEDIA_IMAGES") }, "photo picker needs no storage access: $perms")
        // Everything a lesson needs (signs, photos, voices) ships inside the APK.
        assertTrue(ctx.assets.list("signs").orEmpty().isNotEmpty())
        assertTrue(ctx.assets.list("voice/gemini").orEmpty().any { it.endsWith(".mp3") || it.endsWith(".wav") })
    }

    @Test fun `SEC-05 no cleartext, no telemetry uploader, and the code talks to one HTTPS host only`() {
        assertEquals(0, ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC, "cleartext must be off")
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS)
        val components = info.services.orEmpty().map { it.name } + info.receivers.orEmpty().map { it.name }
        assertFalse(components.any { "datatransport" in it }, "ML Kit's usage uploader must be removed: $components")
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
        val hosts = File(root, "app/src/main").walkTopDown().filter { it.extension == "kt" }
            .flatMap { f -> Regex("\"(https?)://([^/\"]+)").findAll(f.readText()).map { "${it.groupValues[1]}://${it.groupValues[2]}" } }
            .toSet()
        assertEquals(setOf("https://generativelanguage.googleapis.com"), hosts)
        val config = File(root, "app/src/main/res/xml/network_security_config.xml").readText()
        assertTrue("cleartextTrafficPermitted=\"false\"" in config && "src=\"user\"" !in config)
    }

    @Test fun `SEC-03 only the launcher screen is reachable from other apps`() {
        val info = ctx.packageManager.getPackageInfo(
            ctx.packageName,
            PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES or PackageManager.GET_PROVIDERS,
        )
        val ours = { name: String -> name.startsWith("com.signswipe") }
        val exported = buildList<String> {
            info.activities.orEmpty().filter { it.exported && ours(it.name) }.forEach { add(it.name) }
            info.receivers.orEmpty().filter { it.exported && ours(it.name) }.forEach { add(it.name) }
            info.services.orEmpty().filter { it.exported && ours(it.name) }.forEach { add(it.name) }
            info.providers.orEmpty().filter { it.exported && ours(it.name) }.forEach { add(it.name) }
        }
        assertEquals(listOf("com.signswipe.app.MainActivity"), exported)
    }

    @Test fun `SEC-04 no API key, signing password or private key is bundled or committed`() {
        val patterns = listOf(
            Regex("AIza[0-9A-Za-z_\\-]{35}"),           // Google API key
            Regex("AQ\\.A[0-9A-Za-z_\\-]{20,}"),         // Gemini (AI Studio) key
            Regex("__plt[0-9A-Za-z]{20,}"),             // Typecast key
            Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            Regex("(store|key)Password\\s*=\\s*\"[^\"]+\""), // hard-coded in Gradle
        )
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
        val skipDirs = setOf("build", ".gradle", ".git", ".idea", "node_modules")
        val leaks = root.walkTopDown()
            .onEnter { it.name !in skipDirs }
            .filter { it.isFile && it.length() < 2_000_000 && it.extension in setOf("kt", "kts", "json", "js", "py", "md", "xml", "html", "properties", "bat", "sh", "txt", "yml") }
            .filterNot { it.name == "key.properties" || it.name == "local.properties" } // git-ignored on purpose
            .flatMap { f -> val t = f.readText(); patterns.filter { it.containsMatchIn(t) }.map { "${f.relativeTo(root)} ~ ${it.pattern}" } }
            .toList()
        assertEquals(emptyList(), leaks)
        val ignore = File(root, ".gitignore").readText()
        assertTrue("key.properties" in ignore && "*.jks" in ignore, ".gitignore must keep signing material out of git")
    }
}
