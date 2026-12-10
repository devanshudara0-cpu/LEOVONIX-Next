package com.leovonix.core.ui.dialog

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.leovonix.core.BuildConfig
import com.leovonix.core.R
import com.leovonix.core.utils.AppDiagnostics

private const val CONTACT_EMAIL = "devanshudara0@gmail.com"

fun sendIssueReport(context: Context, title: String, details: String) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(title, details))
    } catch (_: Exception) {
    }
    try {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, details)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Diagnostics copied. Email: $CONTACT_EMAIL", Toast.LENGTH_LONG).show()
    }
}

class ContactDeveloperDialog : BottomSheetDialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = BottomSheetDialog(requireContext(), R.style.AppBottomSheetDialogTheme)
        val view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_contact_developer, null)
        
        val closeButton = view.findViewById<android.widget.ImageView>(R.id.closeButton)
        val contentContainer = view.findViewById<android.widget.LinearLayout>(R.id.contentContainer)
        val inflater = LayoutInflater.from(requireContext())

        // Streaming Support
        val streamingView = inflater.inflate(R.layout.item_support_dialog, contentContainer, false)
        val streamingIcon = streamingView.findViewById<android.widget.ImageView>(R.id.itemIcon)
        val streamingTitle = streamingView.findViewById<android.widget.TextView>(R.id.itemTitle)
        val streamingDesc = streamingView.findViewById<android.widget.TextView>(R.id.itemDesc)
        
        streamingIcon.setImageResource(R.drawable.ic_baseline_play_arrow_24)
        streamingTitle.text = "Streaming Support"
        streamingDesc.text = "Report streaming bugs or request providers"
        
        streamingView.setOnClickListener {
            val logs = AppDiagnostics.readLogs(50)
            val subject = "[LEOVONIX-Stream] Support/Request"
            val body = "Issue/Request Type: [Streaming Bug / New Provider Request]\n\nDetails:\n[Describe which link or provider is not working...]\n\n${AppDiagnostics.getDeviceInfo()}\n\n--- Recent Logs ---\n$logs"
            sendIssueReport(requireContext(), subject, body)
            dismiss()
        }
        
        contentContainer.addView(streamingView)

        // General Bug
        val generalView = inflater.inflate(R.layout.item_support_dialog, contentContainer, false)
        val generalIcon = generalView.findViewById<android.widget.ImageView>(R.id.itemIcon)
        val generalTitle = generalView.findViewById<android.widget.TextView>(R.id.itemTitle)
        val generalDesc = generalView.findViewById<android.widget.TextView>(R.id.itemDesc)
        
        generalIcon.setImageResource(R.drawable.ic_baseline_bug_report_24)
        generalTitle.text = "General Bug Report"
        generalDesc.text = "Report any other bugs"
        
        generalView.setOnClickListener {
            val logs = AppDiagnostics.readLogs(100)
            val subject = "Bug Report - LEOVONIX v${BuildConfig.VERSION_NAME}"
            val body = "${AppDiagnostics.getDeviceInfo()}\n---\nProblem Description:\n[Describe the problem you are facing...]\n---\nLatest Logs:\n$logs"
            sendIssueReport(requireContext(), subject, body)
            dismiss()
        }
        
        contentContainer.addView(generalView)

        closeButton.setOnClickListener {
            dismiss()
        }
        
        dialog.setContentView(view)
        return dialog
    }
}
