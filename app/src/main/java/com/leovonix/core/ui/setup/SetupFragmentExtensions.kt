package com.leovonix.core.ui.setup

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.navigation.fragment.findNavController
import androidx.appcompat.app.AlertDialog
import com.fasterxml.jackson.annotation.JsonProperty
import com.leovonix.core.LeoApp.Companion.setKey
import com.leovonix.core.MainActivity.Companion.afterRepositoryLoadedEvent
import com.leovonix.core.R
import com.leovonix.core.databinding.FragmentSetupExtensionsBinding
import com.leovonix.core.mvvm.safe
import com.leovonix.core.plugins.MasterRepo
import com.leovonix.core.plugins.RepositoryManager
import com.leovonix.core.plugins.RepositoryManager.PREBUILT_REPOSITORIES
import com.leovonix.core.ui.BaseFragment
import com.leovonix.core.ui.settings.extensions.PluginsViewModel
import com.leovonix.core.ui.settings.extensions.RepoAdapter
import com.leovonix.core.ui.settings.extensions.RepositoryData
import com.leovonix.core.utils.AppContextUtils.setDefaultFocus
import com.leovonix.core.utils.AppUtils.tryParseJson
import com.leovonix.core.utils.Coroutines.ioSafe
import com.leovonix.core.utils.Coroutines.main
import com.leovonix.core.utils.UIHelper.fixSystemBarsPadding
import kotlinx.coroutines.withContext

class SetupFragmentExtensions : BaseFragment<FragmentSetupExtensionsBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSetupExtensionsBinding::inflate)
) {
    private var isDownloadingStarted = false
    private var cachedRepositoriesList: List<RepositoryData>? = null
    private lateinit var repoAdapter: RepoAdapter

    companion object {
        const val SETUP_EXTENSION_BUNDLE_IS_SETUP = "isSetup"

        /**
         * If false then this is treated a singular screen with a done button
         * */
        fun newInstance(isSetup: Boolean): Bundle {
            return Bundle().apply {
                putBoolean(SETUP_EXTENSION_BUNDLE_IS_SETUP, isSetup)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (cachedRepositoriesList == null) {
            afterRepositoryLoadedEvent += ::setRepositories
        } else {
            setRepositories()
        }
    }

    override fun onStop() {
        super.onStop()
        afterRepositoryLoadedEvent -= ::setRepositories
    }

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(view)
    }

    private fun setRepositories(success: Boolean = true) {
        ioSafe {
            val ctx = context ?: return@ioSafe
            
            // 1. Show local/cached repositories first for instant feedback
            if (cachedRepositoriesList == null) {
                val localRepos = (RepositoryManager.getRepositories().toList() + PREBUILT_REPOSITORIES.toList()).distinctBy { it.url }
                if (localRepos.isNotEmpty()) {
                    main {
                        binding?.loadingSpinner?.isVisible = true // Still show spinner for online part
                        binding?.repoRecyclerView?.isVisible = true
                        binding?.blankRepoScreen?.isVisible = false
                        repoAdapter.submitList(localRepos)
                    }
                } else {
                    main {
                        binding?.loadingSpinner?.isVisible = true
                    }
                }

                // 2. Load bundled master repositories list
                val leovonixReposJson = try {
                    ctx.assets.open("leovonix_repos.json").bufferedReader().use { it.readText() }
                } catch (_: Exception) {
                    null
                }

                val masterRepoRepos = leovonixReposJson?.let { json ->
                    tryParseJson<MasterRepo>(json)?.repositories?.map { entry ->
                        RepositoryData(null, entry.name, entry.url)
                    }
                } ?: emptyList()

                cachedRepositoriesList = (localRepos + masterRepoRepos).distinctBy { it.url }
            }
            
            val repositoriesList = cachedRepositoriesList ?: emptyList()
            val hasRepos = repositoriesList.isNotEmpty()
            
            main {
                binding?.loadingSpinner?.isVisible = false
                binding?.repoRecyclerView?.isVisible = hasRepos
                binding?.blankRepoScreen?.isVisible = !hasRepos

                if (hasRepos) {
                    repoAdapter.submitList(repositoriesList)

                    // AUTO PLUGIN DOWNLOAD DISABLED
                    /*
                    // Only trigger automatic downloads once
                    if (!isDownloadingStarted) {
                        isDownloadingStarted = true
                        repositoriesList.forEach { repo ->
                            PluginsViewModel.downloadAll(activity, repo, null)
                            repo.ioSafe {
                                RepositoryManager.addRepository(repo)
                            }
                        }
                    }
                    */
                }
            }
        }
    }

    override fun onBindingCreated(binding: FragmentSetupExtensionsBinding) {
        val isSetup = arguments?.getBoolean(SETUP_EXTENSION_BUNDLE_IS_SETUP) ?: false

        safe {
            val ctx = context ?: return@safe
            repoAdapter = RepoAdapter(true, { item ->
                val builder = AlertDialog.Builder(ctx)
                builder.setTitle(RepoAdapter.formatRepoTitle(item.name))
                builder.setMessage("LEOVONIX Verified Extension Source")
                builder.setPositiveButton(R.string.dismiss) { dialog, _ ->
                    dialog.dismiss()
                }
                builder.show()
            }, { item ->
                PluginsViewModel.downloadAll(activity, item, null)
            })

            binding.repoRecyclerView.apply {
                adapter = repoAdapter
                setHasFixedSize(true)
                setItemViewCacheSize(20)
            }

            PluginsViewModel.downloadingRepos.observe(viewLifecycleOwner) {
                repoAdapter.notifyDataSetChanged()
            }
            PluginsViewModel.downloadedRepos.observe(viewLifecycleOwner) {
                repoAdapter.notifyDataSetChanged()
            }

            setRepositories()
            context?.setDefaultFocus(binding.nextBtt)
            binding.apply {
                nextBtt.isEnabled = true
                if (!isSetup) {
                    nextBtt.setText(R.string.setup_done)
                }
                prevBtt.isVisible = isSetup

                nextBtt.setOnClickListener {
                    if (isSetup) {
                        val currentDestination = findNavController().currentDestination?.id
                        if (currentDestination == R.id.navigation_setup_extensions) {
                            setKey(HAS_DONE_SETUP_KEY, true)
                            findNavController().navigate(R.id.navigation_home)
                        }
                    } else {
                        findNavController().navigate(R.id.navigation_home)
                    }
                }

                prevBtt.setOnClickListener {
                    val currentDestination = findNavController().currentDestination?.id
                    if (currentDestination == R.id.navigation_setup_extensions) {
                        findNavController().navigate(R.id.navigation_setup_language)
                    }
                }
            }
        }
    }
}
