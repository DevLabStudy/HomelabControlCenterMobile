package ovh.devlabstudy.homelabmobile

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureSessionStore(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val preferences = EncryptedSharedPreferences.create(
        context,
        "homelab_secure_session",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun load(): Session? {
        val accessToken = preferences.getString("access_token", null) ?: return null
        val host = preferences.getString("host", null) ?: return null
        val fingerprint = preferences.getString("fingerprint", null) ?: return null
        val deviceId = preferences.getString("device_id", null) ?: return null
        val port = preferences.getInt("port", -1)
        if (port !in 1024..65535) return null
        return Session(host, port, fingerprint, accessToken, deviceId)
    }

    fun save(session: Session) {
        preferences.edit()
            .putString("host", session.host)
            .putInt("port", session.port)
            .putString("fingerprint", session.fingerprint)
            .putString("access_token", session.accessToken)
            .putString("device_id", session.deviceId)
            .apply()
    }

    fun clear() {
        preferences.edit().clear().apply()
    }
}
