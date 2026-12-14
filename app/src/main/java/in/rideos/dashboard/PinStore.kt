package `in`.rideos.dashboard

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class PinStore(context: Context) {
    private val p = context.getSharedPreferences("admin", Context.MODE_PRIVATE)
    val configured get() = p.contains("hash")
    private fun derive(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, 120000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword(); pin.fill('\u0000') }
    }
    fun save(pin: CharArray) {
        val salt=ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash=derive(pin,salt)
        p.edit().putString("salt",Base64.encodeToString(salt,Base64.NO_WRAP))
            .putString("hash",Base64.encodeToString(hash,Base64.NO_WRAP)).apply()
    }
    fun verify(pin: CharArray): Boolean = try {
        val salt=Base64.decode(p.getString("salt", ""),Base64.NO_WRAP)
        MessageDigest.isEqual(derive(pin,salt),Base64.decode(p.getString("hash", ""),Base64.NO_WRAP))
    } catch (_: Exception) { pin.fill('\u0000'); false }
}
