package com.leovonix.core.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import com.leovonix.core.BuildConfig
import com.leovonix.core.CommonActivity
import com.leovonix.core.R
import com.leovonix.core.databinding.FragmentDeveloperBinding
import com.leovonix.core.mvvm.logError
import com.leovonix.core.ui.BaseFragment
import com.leovonix.core.ui.dialog.ContactDeveloperDialog
import com.leovonix.core.ui.settings.SettingsFragment.Companion.setUpToolbar
import com.leovonix.core.ui.settings.Globals.EMULATOR
import com.leovonix.core.ui.settings.Globals.TV
import com.leovonix.core.ui.settings.Globals.isLandscape
import com.leovonix.core.ui.settings.Globals.isLayout
import com.leovonix.core.utils.UIHelper.clipboardHelper
import com.leovonix.core.utils.UIHelper.fixSystemBarsPadding
import com.leovonix.core.utils.UIHelper.navigate
import com.leovonix.core.utils.txt
import com.leovonix.core.utils.GitInfo.currentCommitHash
import com.leovonix.core.utils.ImageLoader.loadImage
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

import java.time.LocalDate
import java.time.Period

class SettingsDeveloperFragment : BaseFragment<FragmentDeveloperBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentDeveloperBinding::inflate)
) {

    private var isListenersSet = false

    private fun calculateAge(birthDateStr: String): Int {
        return try {
            val parts = birthDateStr.split("-")
            val day = parts[0].toInt()
            val month = parts[1].toInt()
            val year = parts[2].toInt()

            val birthDate = LocalDate.of(year, month, day)
            val currentDate = LocalDate.now()

            Period.between(birthDate, currentDate).years
        } catch (e: Exception) {
            19
        }
    }

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(
            view,
            padBottom = isLandscape(),
            padLeft = isLayout(TV or EMULATOR)
        )
    }

    override fun onBindingCreated(binding: FragmentDeveloperBinding) {
        setUpToolbar(R.string.dev_profile)

        val avatarUrl = "https://avatars.githubusercontent.com/u/218471065"
        binding.devBanner.loadImage(avatarUrl)

        // Smooth blinking pulse animation on active status dot
        val blinkAnim = android.view.animation.AlphaAnimation(0.25f, 1.0f).apply {
            duration = 900
            repeatMode = android.view.animation.Animation.REVERSE
            repeatCount = android.view.animation.Animation.INFINITE
        }
        binding.devStatusDot.startAnimation(blinkAnim)

        // Only set listeners once
        if (!isListenersSet) {
            binding.apply {
                fun openUrl(url: String?) {
                    if (url.isNullOrBlank()) return
                    try {
                        val i = Intent(Intent.ACTION_VIEW)
                        i.data = Uri.parse(url.trim().removeSurrounding("`"))
                        startActivity(i)
                    } catch (e: Exception) {
                        logError(e)
                    }
                }

                devBanner.setOnClickListener { openUrl("https://github.com/devanshudara0-cpu/LEOVONIX-Next") }
                devAvatarCard.setOnClickListener { openUrl("https://github.com/devanshudara0-cpu/LEOVONIX-Next") }

                settingsTelegram.setOnClickListener {
                    openUrl("https://t.me/LEOVONIX")
                }
                settingsInstagram.setOnClickListener {
                    openUrl("https://www.instagram.com/leovonix_?bqrl=ZnRwZnAzb3gxaDJm")
                }

                settingsGithub.setOnClickListener {
                    openUrl("https://github.com/devanshudara0-cpu/LEOVONIX-Next")
                }

                settingsDevWebsite.setOnClickListener {
                    openUrl("https://leovonix.vercel.app")
                }

                settingsEmail.setOnClickListener {
                    try {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:devanshudara0@gmail.com")
                        }
                        startActivity(intent)
                    } catch (e: Exception) {
                        logError(e)
                    }
                }
            }
            isListenersSet = true
        }

        // Update bio
        val bio = "Building fast, modular streaming applications with a focus on performance, " +
            "clean architecture, and a seamless user experience."
        binding.devPhilosophy.text = bio
        binding.devPhilosophy.setLineSpacing(8f, 1f)

        val appVersionStr = BuildConfig.VERSION_NAME
        val commitInfo = activity?.currentCommitHash() ?: ""
        val buildTimestamp = SimpleDateFormat(
            "MMMM dd, yyyy",
            Locale.getDefault()
        ).apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(BuildConfig.BUILD_DATE))

        binding.appVersion.text = "LEOVONIX v$appVersionStr"
        binding.commitHash.text = "Build $commitInfo"
        binding.buildDate.text = buildTimestamp
        binding.appVersionInfo.setOnLongClickListener {
            clipboardHelper(
                txt(R.string.extension_version),
                "$appVersionStr $commitInfo $buildTimestamp"
            )
            true
        }
    }
}
