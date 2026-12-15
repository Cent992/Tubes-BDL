package com.klinik.sehatbersama.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.klinik.sehatbersama.data.model.StaffUser

/**
 * Stores Sanctum Bearer token and single-role session details securely using EncryptedSharedPreferences.
 */
class SessionManager(context: Context) {

    private val prefs: SharedPreferences = run {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "klinik_sehat_bersama_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveSession(token: String, user: StaffUser) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putInt(KEY_USER_ID, user.idUser)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_FULL_NAME, user.namaLengkap)
            .putString(KEY_ROLE, user.role)
            .putString(KEY_SPEC, user.spesialisasi ?: "")
            .apply()
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)
    fun getRole(): String? = prefs.getString(KEY_ROLE, null)
    fun getUserId(): Int = prefs.getInt(KEY_USER_ID, -1)
    fun getFullName(): String = prefs.getString(KEY_FULL_NAME, "") ?: ""
    fun getUsername(): String = prefs.getString(KEY_USERNAME, "") ?: ""
    fun getLanguage(): String = prefs.getString(KEY_LANG, "en") ?: "en"

    fun setLanguage(lang: String) {
        prefs.edit().putString(KEY_LANG, lang).apply()
    }

    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank() && !getRole().isNullOrBlank()

    fun clearSession() {
        val savedLang = getLanguage()
        prefs.edit().clear().putString(KEY_LANG, savedLang).apply()
    }

    companion object {
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_ROLE = "single_role"
        private const val KEY_SPEC = "spesialisasi"
        private const val KEY_LANG = "app_language"
    }
}
