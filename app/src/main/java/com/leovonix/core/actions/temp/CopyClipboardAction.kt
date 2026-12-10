package com.leovonix.core.actions.temp

import android.content.Context
import com.leovonix.core.actions.VideoClickAction
import com.leovonix.core.ui.result.LinkLoadingResult
import com.leovonix.core.ui.result.ResultEpisode
import com.leovonix.core.utils.txt
import com.leovonix.core.utils.UIHelper.clipboardHelper

class CopyClipboardAction: VideoClickAction() {
    override val name = txt("Copy to clipboard")

    override val oneSource = true

    override fun shouldShow(context: Context?, video: ResultEpisode?) = true

    override suspend fun runAction(
        context: Context?,
        video: ResultEpisode,
        result: LinkLoadingResult,
        index: Int?
    ) {
        if (index == null) return
        val link = result.links.getOrNull(index) ?: return
        clipboardHelper(txt(link.name), link.url)
    }
}