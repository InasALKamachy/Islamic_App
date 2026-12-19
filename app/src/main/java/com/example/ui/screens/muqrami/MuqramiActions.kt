package com.example.ui.screens.muqrami

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.R

object MuqramiActions {

    fun openExternalUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(
                context,
                context.getString(R.string.muqrami_open_error),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun copyLink(context: Context, label: String, url: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, url))
            Toast.makeText(
                context,
                context.getString(R.string.muqrami_link_copied),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun shareLink(context: Context, title: String, url: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        }
        val chooser = Intent.createChooser(sendIntent, context.getString(R.string.muqrami_share_link))
        runCatching {
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(
                context,
                context.getString(R.string.muqrami_open_error),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
