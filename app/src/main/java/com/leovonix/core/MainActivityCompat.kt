package com.leovonix.core

import com.leovonix.core.utils.Event

class MainActivity {
    companion object {
        val afterPluginsLoadedEvent = Event<Boolean>()
        var lastError: Throwable? = null
    }
}
