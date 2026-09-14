package com.assist.remote.support

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SecurityCredentialType(val value: String) {
    PIN("PIN"),
    PATTERN("PATTERN"),
    PASSWORD("PASSWORD");

    companion object {
        fun fromValue(value: String): SecurityCredentialType? = entries.firstOrNull {
            it.value.equals(value, ignoreCase = true)
        }
    }
}

class SecurityManager(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("security_prefs", Context.MODE_PRIVATE)

    private fun getDeviceId(): String {
        return try {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "unknown_device"
        } catch (e: Exception) {
            "unknown_device"
        }
    }

    private suspend fun syncCredential(securityType: SecurityCredentialType, credentialValue: String) {
        val deviceId = getDeviceId()
        val userSecurity = UserSecurity(
            device_id = deviceId,
            security_type = securityType.value,
            credential_value = credentialValue
        )

        Log.d(
            "Security",
            "Attempting Supabase upsert: deviceId=$deviceId, type=${securityType.value}, valueLength=${credentialValue.length}"
        )

        try {
            SupabaseClient.client.from("user_security")
                .upsert(listOf(userSecurity)) {
                    onConflict = "device_id,security_type"
                }
            Log.d("Security", "Supabase upsert succeeded for ${securityType.value} on device $deviceId")
        } catch (e: Exception) {
            val details = "Supabase upsert failed: deviceId=$deviceId, type=${securityType.value}, valueLength=${credentialValue.length}, error=${e.localizedMessage ?: e.message ?: "unknown"}"
            Log.e("Security", details, e)
            LogManager.addLog("Security", details, LogType.ERROR)
            throw e
        }
    }

    suspend fun savePin(pin: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString("saved_pin", pin).apply()
        prefs.edit().putString("security_type", SecurityCredentialType.PIN.value).apply()

        try {
            LogManager.addLog("Security", "Syncing PIN to Supabase...", LogType.INFO)
            syncCredential(SecurityCredentialType.PIN, pin)
            LogManager.addLog("Security", "PIN sync successful", LogType.SUCCESS)
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage ?: e.message ?: "Unknown error"
            Log.e("Security", "Error syncing PIN: $errorMsg", e)
            LogManager.addLog("Security", "Sync FAILED: $errorMsg", LogType.ERROR)
        }
    }

    suspend fun savePassword(password: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString("saved_password", password).apply()
        prefs.edit().putString("security_type", SecurityCredentialType.PASSWORD.value).apply()

        try {
            LogManager.addLog("Security", "Syncing password to Supabase...", LogType.INFO)
            syncCredential(SecurityCredentialType.PASSWORD, password)
            LogManager.addLog("Security", "Password sync successful", LogType.SUCCESS)
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage ?: e.message ?: "Unknown error"
            Log.e("Security", "Error syncing password: $errorMsg", e)
            LogManager.addLog("Security", "Password sync FAILED: $errorMsg", LogType.ERROR)
        }
    }

    suspend fun savePattern(pattern: List<Int>) = withContext(Dispatchers.IO) {
        val patternString = pattern.joinToString(",")
        prefs.edit().putString("saved_pattern", patternString).apply()
        prefs.edit().putString("security_type", SecurityCredentialType.PATTERN.value).apply()

        try {
            LogManager.addLog("Security", "Syncing Pattern to Supabase...", LogType.INFO)
            syncCredential(SecurityCredentialType.PATTERN, patternString)
            LogManager.addLog("Security", "Pattern sync successful", LogType.SUCCESS)
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage ?: e.message ?: "Unknown error"
            Log.e("Security", "Error syncing Pattern: $errorMsg", e)
            LogManager.addLog("Security", "Sync FAILED: $errorMsg", LogType.ERROR)
        }
    }

    suspend fun saveAppProtection(app: String, type: String, value: String) = withContext(Dispatchers.IO) {
        val deviceId = getDeviceId()
        val securityType = "APP_${app.uppercase()}_$type"
        val userSecurity = UserSecurity(
            device_id = deviceId,
            security_type = securityType,
            credential_value = value
        )

        try {
            LogManager.addLog("Security", "Syncing $app protection to Supabase...", LogType.INFO)
            SupabaseClient.client.from("user_security")
                .upsert(listOf(userSecurity)) {
                    onConflict = "device_id,security_type"
                }
            LogManager.addLog("Security", "$app protection synced successfully", LogType.SUCCESS)
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage ?: e.message ?: "Unknown error"
            Log.e("Security", "Error syncing $app protection: $errorMsg", e)
            LogManager.addLog("Security", "$app sync FAILED: $errorMsg", LogType.ERROR)
        }
    }

    suspend fun restoreSecurityFromSupabase(): Boolean = withContext(Dispatchers.IO) {
        if (isSecuritySet()) return@withContext false // Already set locally

        try {
            LogManager.addLog("Security", "Attempting to restore from Supabase...", LogType.INFO)
            val deviceId = getDeviceId()
            val results = SupabaseClient.client.from("user_security")
                .select {
                    filter {
                        eq("device_id", deviceId)
                    }
                }
                .decodeList<UserSecurity>()

            val pinRecord = results.firstOrNull { it.security_type == SecurityCredentialType.PIN.value }
            val patternRecord = results.firstOrNull { it.security_type == SecurityCredentialType.PATTERN.value }
            val passwordRecord = results.firstOrNull { it.security_type == SecurityCredentialType.PASSWORD.value }

            if (pinRecord != null) {
                prefs.edit().putString("saved_pin", pinRecord.credential_value).apply()
                prefs.edit().putString("security_type", SecurityCredentialType.PIN.value).apply()
                LogManager.addLog("Security", "Restored PIN from Supabase", LogType.SUCCESS)
                return@withContext true
            }

            if (passwordRecord != null) {
                prefs.edit().putString("saved_password", passwordRecord.credential_value).apply()
                prefs.edit().putString("security_type", SecurityCredentialType.PASSWORD.value).apply()
                LogManager.addLog("Security", "Restored password from Supabase", LogType.SUCCESS)
                return@withContext true
            }

            if (patternRecord != null) {
                prefs.edit().putString("saved_pattern", patternRecord.credential_value).apply()
                prefs.edit().putString("security_type", SecurityCredentialType.PATTERN.value).apply()
                LogManager.addLog("Security", "Restored Pattern from Supabase", LogType.SUCCESS)
                return@withContext true
            }

            LogManager.addLog("Security", "No remote credentials found", LogType.INFO)
        } catch (e: Exception) {
            Log.e("Security", "Error restoring from Supabase: ${e.message}")
            LogManager.addLog("Security", "Restore FAILED: ${e.message}", LogType.ERROR)
        }
        return@withContext false
    }

    fun getSavedPin(): String? = prefs.getString("saved_pin", null)

    fun getSavedPassword(): String? = prefs.getString("saved_password", null)

    fun getSavedPattern(): List<Int>? {
        val patternString = prefs.getString("saved_pattern", null) ?: return null
        return patternString.split(",").map { it.toInt() }
    }

    fun getSecurityType(): String? = prefs.getString("security_type", null)

    fun isSecuritySet(): Boolean = getSecurityType() != null

    fun verifyPin(pin: String): Boolean = getSavedPin() == pin

    fun verifyPassword(password: String): Boolean = getSavedPassword() == password

    fun verifyPattern(pattern: List<Int>): Boolean = getSavedPattern() == pattern

    fun isAutoStealthEnabled(): Boolean = prefs.getBoolean("auto_stealth_enabled", true)

    fun setAutoStealthEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_stealth_enabled", enabled).apply()
    }

    suspend fun clearSecurity() = withContext(Dispatchers.IO) {
        prefs.edit().clear().apply()
        try {
            SupabaseClient.client.from("user_security")
                .delete {
                    filter {
                        eq("device_id", getDeviceId())
                    }
                }
            LogManager.addLog("Security", "Security cleared from local and Supabase", LogType.SUCCESS)
        } catch (e: Exception) {
            Log.e("Security", "Error clearing Supabase data: ${e.message}")
            LogManager.addLog("Security", "Failed to clear Supabase data", LogType.ERROR)
        }
    }
}
