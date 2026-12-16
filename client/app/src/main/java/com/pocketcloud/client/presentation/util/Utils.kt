package com.pocketcloud.client.presentation.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*

// Cache formatters — SimpleDateFormat is expensive to construct on every call
private val fileSizeFormat = DecimalFormat("#,##0.#")
private val dateFormat     = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units      = arrayOf("B", "KB", "MB", "GB", "TB")
    val unitIndex  = (Math.log10(bytes.toDouble()) / Math.log10(1024.0))
        .toInt().coerceIn(0, units.lastIndex)
    val value      = bytes / Math.pow(1024.0, unitIndex.toDouble())
    return "${fileSizeFormat.format(value)} ${units[unitIndex]}"
}

fun formatDate(timestamp: Long): String = dateFormat.format(Date(timestamp))
