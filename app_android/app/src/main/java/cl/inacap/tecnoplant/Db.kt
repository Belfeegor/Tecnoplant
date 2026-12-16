package cl.inacap.tecnoplant

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Lectura(val ts: Long, val humedad: Int, val luz: Int)

/**
 * Almacenamiento local SQLite: usuarios (con contraseña hasheada) y lecturas de sensores.
 * Las contraseñas NUNCA se guardan en texto plano: PBKDF2-HMAC-SHA256 + sal aleatoria.
 */
class Db(ctx: Context) : SQLiteOpenHelper(ctx, "tecnoplant.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE usuarios (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "usuario TEXT UNIQUE NOT NULL, sal TEXT NOT NULL, hash TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE lecturas (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "usuario TEXT NOT NULL, ts INTEGER NOT NULL, humedad INTEGER NOT NULL, luz INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    private fun hash(clave: CharArray, sal: ByteArray): String {
        val spec = PBEKeySpec(clave, sal, 120_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /** Devuelve null si OK, o un mensaje de error. */
    fun registrar(usuario: String, clave: String): String? {
        val u = usuario.trim().lowercase()
        if (!Regex("^[a-z0-9._-]{3,20}$").matches(u)) return "Usuario: 3 a 20 caracteres (letras, números . _ -)"
        if (clave.length < 6) return "La contraseña debe tener al menos 6 caracteres"
        val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cv = ContentValues().apply {
            put("usuario", u)
            put("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
            put("hash", hash(clave.toCharArray(), sal))
        }
        val id = writableDatabase.insert("usuarios", null, cv)
        return if (id == -1L) "Ese usuario ya existe" else null
    }

    fun login(usuario: String, clave: String): Boolean {
        val u = usuario.trim().lowercase()
        readableDatabase.rawQuery("SELECT sal, hash FROM usuarios WHERE usuario = ?", arrayOf(u)).use { c ->
            if (!c.moveToFirst()) return false
            val sal = Base64.decode(c.getString(0), Base64.NO_WRAP)
            val esperado = c.getString(1).toByteArray()
            val actual = hash(clave.toCharArray(), sal).toByteArray()
            return MessageDigest.isEqual(esperado, actual) // comparación en tiempo constante
        }
    }

    fun guardarLectura(usuario: String, humedad: Int, luz: Int) {
        val cv = ContentValues().apply {
            put("usuario", usuario)
            put("ts", System.currentTimeMillis())
            put("humedad", humedad)
            put("luz", luz)
        }
        writableDatabase.insert("lecturas", null, cv)
    }

    /** Solo devuelve las lecturas del usuario autenticado (control de acceso). */
    fun ultimasLecturas(usuario: String, n: Int = 20): List<Lectura> {
        val out = mutableListOf<Lectura>()
        readableDatabase.rawQuery(
            "SELECT ts, humedad, luz FROM lecturas WHERE usuario = ? ORDER BY id DESC LIMIT ?",
            arrayOf(usuario, n.toString())
        ).use { c ->
            while (c.moveToNext()) out += Lectura(c.getLong(0), c.getInt(1), c.getInt(2))
        }
        return out
    }

    fun borrarLecturas(usuario: String) {
        writableDatabase.delete("lecturas", "usuario = ?", arrayOf(usuario))
    }
}
