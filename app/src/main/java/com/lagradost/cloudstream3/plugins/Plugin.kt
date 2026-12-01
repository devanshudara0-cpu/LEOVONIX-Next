package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources

const val PLUGIN_TAG_ANDROID = "PluginInstance"

abstract class Plugin : BasePlugin() {
    /**
     * Called when your Plugin is loaded.
     */
    @Throws(Throwable::class)
    open fun load(context: Context) {
        load()
    }

    /**
     * Populated when requiresResources is true in manifest.json.
     */
    var resources: Resources? = null

    /**
     * Optional settings screen callback registered by plugins.
     */
    var openSettings: ((context: Context) -> Unit)? = null
}
