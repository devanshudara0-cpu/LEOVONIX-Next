package com.leovonix.core.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import com.leovonix.core.R
import com.leovonix.core.databinding.FragmentLegalBinding
import com.leovonix.core.ui.BaseFragment
import io.noties.markwon.Markwon
import io.noties.markwon.linkify.LinkifyPlugin

import com.leovonix.core.ui.settings.SettingsFragment.Companion.setSystemBarsPadding

class SettingsLegalFragment : BaseFragment<FragmentLegalBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentLegalBinding::inflate)
) {
    override fun onBindingCreated(binding: FragmentLegalBinding) {
        val type = arguments?.getString("type") ?: "privacy"

        val content = if (type == "privacy") {
            binding.legalToolbar.title = "Privacy Policy"
            getPrivacyPolicyMarkdown()
        } else {
            binding.legalToolbar.title = "Terms & Conditions"
            getTermsMarkdown()
        }

        val markwon = Markwon.builder(requireContext())
            .usePlugin(LinkifyPlugin.create())
            .build()

        markwon.setMarkdown(binding.legalText, content)

        binding.legalToolbar.setNavigationOnClickListener {
            activity?.onBackPressedDispatcher?.onBackPressed()
        }

        binding.legalToolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_copy -> {
                    try {
                        val ctx = requireContext()
                        val clip = ClipData.newPlainText(
                            binding.legalToolbar.title?.toString() ?: "Legal",
                            content
                        )
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                            ?.setPrimaryClip(clip)

                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                            val copied = ctx.getString(R.string.toast_copied)
                            val label = binding.legalToolbar.title?.toString() ?: ""
                            Toast.makeText(ctx, "$label $copied", Toast.LENGTH_SHORT).show()
                        }
                    } catch (t: Throwable) {
                        when (t) {
                            is android.os.TransactionTooLargeException -> {
                                Toast.makeText(requireContext(), R.string.clipboard_too_large, Toast.LENGTH_SHORT).show()
                            }
                            is SecurityException -> {
                                Toast.makeText(requireContext(), R.string.clipboard_permission_error, Toast.LENGTH_SHORT).show()
                            }
                            else -> {
                                Toast.makeText(requireContext(), R.string.clipboard_unknown_error, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }

        binding.legalFooter.text = "© 2026 LEOVONIX"

        // Subtle fade-in as the document appears
        binding.legalText.alpha = 0f
        binding.legalText.animate().alpha(1f).setDuration(260).start()

        binding.legalFooter.alpha = 0f
        binding.legalFooter.animate().alpha(1f).setDuration(260).setStartDelay(80).start()
    }

    override fun fixLayout(view: View) {
        setSystemBarsPadding()
    }

    private fun getPrivacyPolicyMarkdown(): String {
        return """
# Privacy Policy

**Effective Date:** December 9, 2026

At **LEOVONIX**, protecting the privacy of our users is one of our main priorities. This Privacy Policy document outlines how **LEOVONIX** handles information and local configuration.

### 1. Information We Collect
LEOVONIX is designed with a Privacy-First approach:
- **No Direct Personal Data:** We do not collect names, phone numbers, or physical addresses.
- **Account & Registration:** You are not required to create an account to use the main functionality of the application.
- **Local Device Storage:** All custom settings, extension imports, and configuration data remain locally stored on your Android device.

### 2. Diagnostics & Crash Logs
Local crash logs and device diagnostics are stored on-device and are only included when you explicitly choose to share a bug report.

### 3. External Web Links & Modules
Our framework allows users to view external web content and custom modules. Please note that when you interact with third-party web services, their own terms and privacy policies will apply. LEOVONIX has no control over external third-party content.

### 4. Children's Privacy Protection
LEOVONIX does not knowingly collect any Personal Identifiable Information from children under the age of 13.

### 5. Updates to This Policy
We may update our Privacy Policy from time to time. Any updates will be published with an updated effective date.

### 6. Contact Us
If you have questions or require support:
- **Email:** devanshudara0@gmail.com
- **Telegram:** https://t.me/LEOVONIX
- **Instagram:** https://www.instagram.com/leovonix_?bqrl=ZnRwZnAzb3gxaDJm
- **GitHub Repository:** https://github.com/devanshudara0-cpu/LEOVONIX-Next
        """.trimIndent()
    }

    private fun getTermsMarkdown(): String {
        return """
# Terms & Conditions

**Effective Date:** December 9, 2026

By downloading or using **LEOVONIX**, you agree to the following terms and conditions.

### 1. Disclaimer of Warranties & Software Usage
LEOVONIX operates strictly as a modular web utility framework and extension player. The software is provided "as is" without warranties of any kind, express or implied.

### 2. Third-Party Content & External Resources
- **No Media Hosting:** LEOVONIX does not host, upload, manage, or store digital media files on its servers.
- **User Responsibility:** Users are solely responsible for any external web modules or configurations they add into the app, and must comply with local copyright and data laws governing their region.

### 3. Limitation of Liability
In no event shall LEOVONIX or its developers be liable for any direct, indirect, incidental, or consequential damages resulting from the use or inability to use the application or external links.

### 4. Contact Information
For inquiries, feedback, or bug reports:
- **Email:** devanshudara0@gmail.com
- **Telegram:** https://t.me/LEOVONIX
- **Instagram:** https://www.instagram.com/leovonix_?bqrl=ZnRwZnAzb3gxaDJm
- **Issue Tracker:** https://github.com/devanshudara0-cpu/LEOVONIX-Next/issues
        """.trimIndent()
    }
}