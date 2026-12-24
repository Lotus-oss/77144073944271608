package com.example.macrolock

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import java.security.MessageDigest

/** 잠금 화면이 떠 있는 동안 볼륨 키 순서(비밀 코드)를 감시합니다 */
object SecretKeys {
    @Volatile var armed = false                  // 잠금 화면이 떠 있을 때만 true
    @Volatile var onUnlock: (() -> Unit)? = null

    const val MIN_LEN = 8
    const val MAX_LEN = 20
    private const val GAP_MS = 3000L             // 키 사이 간격이 이보다 길면 처음부터
    private const val MAX_ATTEMPTS = 20          // 이 시간 안에 허용되는 시도 횟수
    private const val WINDOW_MS = 30 * 60_000L
    private const val LOCKOUT_MS = 30 * 60_000L  // 초과하면 이 시간 동안 입력 차단

    private val buf = StringBuilder()
    private var last = 0L
    private var attempts = 0
    private var attemptsSince = 0L
    private var lockedUntil = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("lock", Context.MODE_PRIVATE)

    private fun hash(code: String) = MessageDigest.getInstance("SHA-256")
        .digest("macrolock-key:$code".toByteArray()).joinToString("") { "%02x".format(it) }

    fun isSet(c: Context) = prefs(c).contains("sk_h")

    fun save(c: Context, code: String) {
        prefs(c).edit().putString("sk_h", hash(code)).putInt("sk_n", code.length).apply()
        buf.setLength(0)
    }

    fun clear(c: Context) {
        prefs(c).edit().remove("sk_h").remove("sk_n").apply()
        buf.setLength(0)
    }

    /** true를 돌려주면 그 키는 소비됨 (소리 크기가 바뀌지 않음) */
    fun onKey(c: Context, e: KeyEvent): Boolean {
        if (!armed) return false
        val code = e.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        val p = prefs(c)
        val h = p.getString("sk_h", null)
        val n = p.getInt("sk_n", 0)
        if (h == null || n < MIN_LEN) return false       // 코드가 없으면 볼륨 키는 평소처럼 동작
        if (e.action != KeyEvent.ACTION_DOWN) return true
        if (e.repeatCount > 0) return true

        val now = SystemClock.uptimeMillis()
        if (now < lockedUntil) return true
        if (now - last > GAP_MS) buf.setLength(0)
        last = now
        buf.append(if (code == KeyEvent.KEYCODE_VOLUME_UP) 'U' else 'D')
        if (buf.length > n) buf.deleteCharAt(0)

        if (buf.length == n) {
            if (now - attemptsSince > WINDOW_MS) { attempts = 0; attemptsSince = now }
            attempts++
            if (hash(buf.toString()) == h) {
                buf.setLength(0)
                attempts = 0
                Handler(Looper.getMainLooper()).post { onUnlock?.invoke() }
            } else if (attempts >= MAX_ATTEMPTS) {
                lockedUntil = now + LOCKOUT_MS
                attempts = 0
                buf.setLength(0)
            }
        }
        return true
    }
}
