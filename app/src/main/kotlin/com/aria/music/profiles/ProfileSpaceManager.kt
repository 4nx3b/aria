package com.aria.music.profiles

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

@Serializable
data class UserProfileSpace(
    val id: String,
    val name: String,
    val seedColorArgb: Int,
    val pinSha256: String? = null,
    val eqPresetId: String = "flat",
)

/**
 * Lightweight local Multi-Profile User Spaces inspired by Sora (`profiles`).
 * Allows quick switching between personal spaces (e.g. Main, Workout, Focus, Kids)
 * with optional 4-digit PIN lock stored as salted SHA-256 (never plaintext!).
 */
object ProfileSpaceManager {
    private const val FILE_NAME = "aria_profiles.json"
    private const val ACTIVE_FILE = "aria_active_profile.txt"
    private val json = Json { ignoreUnknownKeys = true }
    private val listSer = ListSerializer(UserProfileSpace.serializer())

    fun loadProfiles(context: Context): List<UserProfileSpace> {
        val f = File(context.filesDir, FILE_NAME)
        if (!f.exists()) {
            val default = listOf(
                UserProfileSpace("main", "Main", 0xFFFF5C8A.toInt(), null, "flat"),
            )
            saveProfiles(context, default)
            return default
        }
        return runCatching { json.decodeFromString(listSer, f.readText()) }
            .getOrDefault(listOf(UserProfileSpace("main", "Main", 0xFFFF5C8A.toInt())))
            .ifEmpty { listOf(UserProfileSpace("main", "Main", 0xFFFF5C8A.toInt())) }
    }

    fun getActiveProfileId(context: Context): String {
        val f = File(context.filesDir, ACTIVE_FILE)
        return runCatching { f.readText().trim() }.getOrNull()?.takeIf { it.isNotBlank() } ?: "main"
    }

    fun setActiveProfileId(context: Context, id: String) {
        runCatching { File(context.filesDir, ACTIVE_FILE).writeText(id) }
    }

    fun createProfile(
        context: Context,
        name: String,
        seedColorArgb: Int,
        pin: String?,
        eqPresetId: String = "flat",
    ): UserProfileSpace {
        val list = loadProfiles(context).toMutableList()
        val id = "prof_${UUID.randomUUID().toString().take(8)}"
        val pinHash = pin?.trim()?.takeIf { it.isNotEmpty() }?.let { hashPin(id, it) }
        val profile = UserProfileSpace(id = id, name = name.trim().ifBlank { "Space" }, seedColorArgb = seedColorArgb, pinSha256 = pinHash, eqPresetId = eqPresetId)
        list.add(profile)
        saveProfiles(context, list)
        return profile
    }

    fun deleteProfile(context: Context, id: String) {
        if (id == "main") return
        val next = loadProfiles(context).filterNot { it.id == id }
        saveProfiles(context, next)
        if (getActiveProfileId(context) == id) setActiveProfileId(context, "main")
    }

    fun verifyPin(profile: UserProfileSpace, enteredPin: String): Boolean {
        val expected = profile.pinSha256 ?: return true
        return hashPin(profile.id, enteredPin.trim()) == expected
    }

    private fun hashPin(salt: String, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$salt:$pin:aria".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun saveProfiles(context: Context, list: List<UserProfileSpace>) {
        runCatching { File(context.filesDir, FILE_NAME).writeText(json.encodeToString(listSer, list)) }
    }
}
