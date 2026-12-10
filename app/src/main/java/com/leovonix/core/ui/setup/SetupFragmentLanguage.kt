package com.leovonix.core.ui.setup

import android.view.View
import android.widget.AbsListView
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.leovonix.core.BuildConfig
import com.leovonix.core.LeoApp.Companion.setKey
import com.leovonix.core.CommonActivity
import com.leovonix.core.databinding.FragmentSetupLanguageBinding
import com.leovonix.core.mvvm.safe
import com.leovonix.core.plugins.PluginManager
import com.leovonix.core.R
import com.leovonix.core.ui.BaseFragment
import com.leovonix.core.ui.settings.appLanguages
import com.leovonix.core.ui.settings.getCurrentLocale
import com.leovonix.core.ui.settings.nameNextToFlagEmoji
import com.leovonix.core.plugins.MasterRepo
import com.leovonix.core.plugins.RepositoryManager
import com.leovonix.core.plugins.RepositoryManager.PREBUILT_REPOSITORIES
import com.leovonix.core.ui.settings.extensions.PluginsViewModel
import com.leovonix.core.ui.settings.extensions.RepositoryData
import com.leovonix.core.utils.AppUtils.tryParseJson
import com.leovonix.core.utils.Coroutines.ioSafe
import com.leovonix.core.utils.AppContextUtils.setDefaultFocus
import com.leovonix.core.utils.UIHelper.fixSystemBarsPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val HAS_DONE_SETUP_KEY = "HAS_DONE_SETUP"

class SetupFragmentLanguage : BaseFragment<FragmentSetupLanguageBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSetupLanguageBinding::inflate)
) {

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(view)
    }

    override fun onBindingCreated(binding: FragmentSetupLanguageBinding) {
        // We don't want a crash for all users
        safe {
            val ctx = context ?: return@safe
            val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)

            val arrayAdapter =
                ArrayAdapter<String>(ctx, R.layout.sort_bottom_single_choice)

            binding.apply {
                val current = getCurrentLocale(ctx)
                val languageTagsIETF = appLanguages.map { it.second }
                val languageNames = appLanguages.map { it.nameNextToFlagEmoji() }
                val currentIndex = languageTagsIETF.indexOf(current)

                arrayAdapter.addAll(languageNames)
                listview1.adapter = arrayAdapter
                listview1.choiceMode = AbsListView.CHOICE_MODE_SINGLE
                listview1.setItemChecked(currentIndex, true)

                ctx.setDefaultFocus(nextBtt)

                listview1.setOnItemClickListener { _, _, selectedLangIndex, _ ->
                    val langTagIETF = languageTagsIETF[selectedLangIndex]
                    CommonActivity.setLocale(activity, langTagIETF)
                    settingsManager.edit {
                        putString(getString(R.string.locale_key), langTagIETF)
                    }
                }

                nextBtt.setOnClickListener {
                    setKey(HAS_DONE_SETUP_KEY, true)
                    findNavController().navigate(R.id.navigation_home)
                }

                /*skipBtt.setOnClickListener {
                    setKey(HAS_DONE_SETUP_KEY, true)

                    ioSafe {
                        val leovonixJson = try {
                            val client = okhttp3.OkHttpClient.Builder()
                                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                                .build()
                            val request = okhttp3.Request.Builder()
                                .url("https://raw.githubusercontent.com/devanshudara0-cpu/leovonix-extensions/main/repo.json")
                                .build()

                            val response = withContext(Dispatchers.IO) {
                                client.newCall(request).execute()
                            }

                            if (response.isSuccessful) {
                                response.body?.string()
                            } else {
                                throw Exception("Online fetch failed")
                            }
                        } catch (e: Exception) {
                            try {
                                ctx.assets.open("leovonix_repos.json").bufferedReader().use { it.readText() }
                            } catch (localError: Exception) {
                                null
                            }
                        }

                        val masterRepoRepos = leovonixJson?.let { json ->
                            tryParseJson<MasterRepo>(json)?.repositories?.map { entry ->
                                RepositoryData(null, entry.name, entry.url)
                            }
                        } ?: emptyList()

                        val repositoriesList = (RepositoryManager.getRepositories().toList() + PREBUILT_REPOSITORIES.toList() + masterRepoRepos).distinctBy { it.url }

                        repositoriesList.forEach { repo ->
                            PluginsViewModel.downloadAll(activity, repo.url, null)
                            RepositoryManager.addRepository(repo)
                        }
                    }

                    findNavController().navigate(R.id.navigation_home)
                }*/
            }
        }
    }
}
