package org.movzx.dibella

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

object LockPrefs {
    fun get(context: Context) =
        context.getSharedPreferences("dibella_lock", Context.MODE_PRIVATE)

    fun isLocked(context: Context) = get(context).getBoolean("locked", false)

    fun setLocked(context: Context, locked: Boolean) =
        get(context).edit().putBoolean("locked", locked).apply()
}

class LockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_SCREEN_OFF) return
        LockPrefs.setLocked(context, true)
    }
}