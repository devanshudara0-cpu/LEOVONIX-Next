package com.leovonix.core.ui.settings.extensions

import android.view.LayoutInflater
import android.view.ViewGroup
import com.leovonix.core.R
import com.leovonix.core.databinding.RepositoryItemBinding
import com.leovonix.core.databinding.RepositoryItemTvBinding
import com.leovonix.core.plugins.RepositoryManager.PREBUILT_REPOSITORIES
import com.leovonix.core.ui.BaseDiffCallback
import com.leovonix.core.ui.NoStateAdapter
import com.leovonix.core.ui.ViewHolderState
import com.leovonix.core.ui.settings.Globals.TV
import com.leovonix.core.ui.settings.Globals.isLayout
import com.leovonix.core.utils.ImageLoader.loadImage
import com.leovonix.core.utils.UIHelper.clipboardHelper
import com.leovonix.core.utils.getImageFromDrawable
import com.leovonix.core.utils.txt
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.leovonix.core.databinding.RepositoryItemSetupBinding
import com.leovonix.core.ui.home.HomeFragment.Companion.toLeoName

class RepoAdapter(
    val isSetup: Boolean,
    val clickCallback: RepoAdapter.(RepositoryData) -> Unit,
    val imageClickCallback: RepoAdapter.(RepositoryData) -> Unit,
    /** In setup mode the trash icons will be replaced with download icons */
) :
    NoStateAdapter<RepositoryData>(diffCallback = BaseDiffCallback(itemSame = { a, b ->
        a.url == b.url
    })) {

    override fun onCreateContent(parent: ViewGroup): ViewHolderState<Any> {
        val layout = if (isLayout(TV)) {
            RepositoryItemTvBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        } else if (isSetup) {
            RepositoryItemSetupBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        } else {
            RepositoryItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        }
        return ViewHolderState(layout)
    }

    private fun bindAction(
        isPrebuilt: Boolean,
        drawable: Int,
        binding: Any, // Binding
        item: RepositoryData,
    ) {
        val actionButton = when (binding) {
            is RepositoryItemTvBinding -> binding.actionButton
            is RepositoryItemBinding -> binding.actionButton
            is RepositoryItemSetupBinding -> binding.actionButton
            else -> return
        }
        val actionProgress = when (binding) {
            is RepositoryItemTvBinding -> binding.actionProgress
            is RepositoryItemBinding -> binding.actionProgress
            is RepositoryItemSetupBinding -> binding.actionProgress
            else -> return
        }
        val context = actionButton.context
        val isDownloading = PluginsViewModel.currentDownloadingRepos.contains(item.url)
        val isDownloaded = PluginsViewModel.currentDownloadedRepos.contains(item.url)

        if (isDownloaded && isSetup) {
            actionButton.setImageResource(R.drawable.ic_baseline_check_24)
            actionButton.setColorFilter(
                ContextCompat.getColor(context, R.color.colorAccent),
                android.graphics.PorterDuff.Mode.SRC_IN
            )
            actionButton.isVisible = true
            actionProgress.isVisible = false
        } else if (isDownloading) {
            actionButton.isVisible = false
            actionProgress.isVisible = true
        } else {
            actionButton.clearColorFilter()
            if (!isPrebuilt || isSetup) {
                actionButton.setImageResource(drawable)
                actionButton.isVisible = true
            } else {
                actionButton.isVisible = false
            }
            actionProgress.isVisible = false
        }
    }

    override fun onClearView(holder: ViewHolderState<Any>) {
        when (val binding = holder.view) {
            is RepositoryItemBinding -> clearImage(binding.entryIcon)
            is RepositoryItemTvBinding -> clearImage(binding.entryIcon)
            is RepositoryItemSetupBinding -> clearImage(binding.entryIcon)
        }
    }

    override fun onBindContent(holder: ViewHolderState<Any>, item: RepositoryData, position: Int) {
        val isPrebuilt = PREBUILT_REPOSITORIES.contains(item)
        val drawable =
            if (isSetup) R.drawable.netflix_download else R.drawable.ic_baseline_delete_outline_24
        when (val binding = holder.view) {
            is RepositoryItemTvBinding -> {
                binding.apply {
                    // Only shows icon if on setup or if it isn't a prebuilt repo.
                    // No delete buttons on prebuilt repos.
                    if (!isPrebuilt || isSetup) {
                        actionButton.setImageResource(drawable)
                    }

                    actionButton.setOnClickListener {
                        imageClickCallback(item)
                    }

                    bindAction(isPrebuilt, drawable, this, item)

                    itemMainContent.setOnClickListener {
                        clickCallback(item)
                    }
                    mainText.text = formatRepoTitle(item.name)
                    subText.text = "LEOVONIX Verified Extension Pack"
                    if (!isPrebuilt && !item.iconUrl.isNullOrEmpty()) {
                        entryIcon.loadImage(item.iconUrl) {
                            error(
                                getImageFromDrawable(
                                    binding.root.context,
                                    R.drawable.ic_launcher_foreground
                                )
                            )
                        }
                    } else {
                        entryIcon.loadImage(R.drawable.ic_launcher_foreground)
                    }
                }
            }

            is RepositoryItemBinding -> {
                binding.apply {
                    // Only shows icon if on setup or if it isn't a prebuilt repo.
                    // No delete buttons on prebuilt repos.
                    if (!isPrebuilt || isSetup) {
                        actionButton.setImageResource(drawable)
                    }

                    actionButton.setOnClickListener {
                        imageClickCallback(item)
                    }

                    bindAction(isPrebuilt, drawable, this, item)

                    itemMainContent.setOnClickListener {
                        clickCallback(item)
                    }
                    itemMainContent.setOnLongClickListener(null)
                    itemMainContent.isLongClickable = false

                    mainText.text = formatRepoTitle(item.name)
                    subText.text = "LEOVONIX Verified Extension Pack"
                    if (!isPrebuilt && !item.iconUrl.isNullOrEmpty()) {
                        entryIcon.loadImage(item.iconUrl) {
                            error(
                                getImageFromDrawable(
                                    binding.root.context,
                                    R.drawable.ic_launcher_foreground
                                )
                            )
                        }
                    } else {
                        entryIcon.loadImage(R.drawable.ic_launcher_foreground)
                    }
                }
            }

            is RepositoryItemSetupBinding -> {
                binding.apply {
                    // Only shows icon if on setup or if it isn't a prebuilt repo.
                    // No delete buttons on prebuilt repos.
                    if (!isPrebuilt || isSetup) {
                        actionButton.setImageResource(drawable)
                    }

                    actionButton.setOnClickListener {
                        imageClickCallback(item)
                    }

                    bindAction(isPrebuilt, drawable, this, item)

                    itemMainContent.setOnClickListener {
                        clickCallback(item)
                    }
                    itemMainContent.setOnLongClickListener(null)
                    itemMainContent.isLongClickable = false

                    mainText.text = formatRepoTitle(item.name)
                    subText.text = "LEOVONIX Verified Extension Pack"
                    if (!isPrebuilt && !item.iconUrl.isNullOrEmpty()) {
                        entryIcon.loadImage(item.iconUrl) {
                            error(
                                getImageFromDrawable(
                                    binding.root.context,
                                    R.drawable.ic_launcher_foreground
                                )
                            )
                        }
                    } else {
                        entryIcon.loadImage(R.drawable.ic_launcher_foreground)
                    }
                }
            }
        }
    }

    companion object {
        const val SHAREABLE_REPO_SEPARATOR = " : "

        fun formatRepoTitle(rawName: String): String {
            if (rawName.startsWith("LEOVONIX", ignoreCase = true)) {
                return rawName
            }
            val cleaned = (rawName.toLeoName() ?: rawName)
                .replace("Repo", "", ignoreCase = true)
                .replace("Extensions", "", ignoreCase = true)
                .replace("\\s+".toRegex(), " ")
                .trim()
            return if (cleaned.isBlank() || cleaned.equals("LEOVONIX", ignoreCase = true)) {
                "LEOVONIX Official"
            } else {
                "LEOVONIX • $cleaned"
            }
        }
    }
}