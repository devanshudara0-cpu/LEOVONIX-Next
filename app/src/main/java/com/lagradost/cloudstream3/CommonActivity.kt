package com.lagradost.cloudstream3

import android.app.Activity
import android.widget.Toast
import androidx.annotation.MainThread
import androidx.annotation.StringRes
import com.lagradost.cloudstream3.utils.UiText
import java.lang.ref.WeakReference

object CommonActivity {
    private var _activity: WeakReference<Activity>? = null

    var activity: Activity?
        get() = _activity?.get()
        private set(value) {
            _activity = value?.let { WeakReference(it) }
        }

    @MainThread
    fun setActivityInstance(newActivity: Activity?) {
        activity = newActivity
    }

    fun showToast(@StringRes message: Int, duration: Int? = null) {
        val act = activity ?: return
        act.runOnUiThread {
            Toast.makeText(act, act.getString(message), duration ?: Toast.LENGTH_SHORT).show()
        }
    }

    fun showToast(message: String?, duration: Int? = null) {
        if (message.isNullOrBlank()) return
        val act = activity ?: CloudStreamApp.context ?: return
        if (act is Activity) {
            act.runOnUiThread {
                Toast.makeText(act, message, duration ?: Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun showToast(message: UiText?, duration: Int? = null) {
        val act = activity ?: return
        if (message == null) return
        act.runOnUiThread {
            Toast.makeText(act, message.asString(act), duration ?: Toast.LENGTH_SHORT).show()
        }
    }
}
