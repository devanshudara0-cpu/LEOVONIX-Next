package com.lagradost.cloudstream3.utils

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import com.lagradost.cloudstream3.mvvm.logError

sealed class UiText {
    companion object {
        const val TAG = "UiText"
    }

    data class DynamicString(val value: String) : UiText() {
        override fun toString(): String = value
        override fun equals(other: Any?): Boolean = other is DynamicString && this.value == other.value
        override fun hashCode(): Int = value.hashCode()
    }

    class StringResource(
        @StringRes val resId: Int,
        val args: List<Any>
    ) : UiText() {
        override fun toString(): String = "resId = $resId\nargs = $args"
        override fun equals(other: Any?): Boolean =
            other is StringResource && this.resId == other.resId && this.args == other.args

        override fun hashCode(): Int {
            var result = resId
            result = 31 * result + args.hashCode()
            return result
        }
    }

    fun asStringNull(context: Context?): String? {
        return try {
            asString(context ?: return null)
        } catch (e: Exception) {
            Log.e(TAG, "Got invalid data from $this")
            logError(e)
            null
        }
    }

    fun asString(context: Context): String {
        return when (this) {
            is DynamicString -> value
            is StringResource -> {
                val str = context.getString(resId)
                if (args.isEmpty()) str else str.format(
                    *args.map {
                        when (it) {
                            is UiText -> it.asString(context)
                            else -> it
                        }
                    }.toTypedArray()
                )
            }
        }
    }
}

fun txt(value: String): UiText = UiText.DynamicString(value)

@JvmName("txtNull")
fun txt(value: String?): UiText? = UiText.DynamicString(value ?: return null)

fun txt(@StringRes resId: Int, vararg args: Any): UiText =
    UiText.StringResource(resId, args.toList())
