package com.netoptimizer.app.util

import android.content.Context
import androidx.annotation.StringRes
import com.netoptimizer.app.R
import com.netoptimizer.app.service.ProbeFailure

@StringRes
fun networkKindLabelRes(raw: String): Int =
    when (raw.lowercase()) {
        "wi-fi", "wifi" -> R.string.network_kind_wifi
        "mobile data", "mobile", "cellular" -> R.string.network_kind_mobile
        "ethernet" -> R.string.network_kind_ethernet
        "vpn" -> R.string.network_kind_vpn
        "other" -> R.string.network_kind_other
        else -> R.string.network_kind_unknown
    }

@StringRes
fun networkStateLabelRes(raw: String): Int =
    when (raw.lowercase()) {
        "validated" -> R.string.network_state_validated
        "connected" -> R.string.network_state_connected
        "lost" -> R.string.network_state_lost
        "waiting" -> R.string.network_state_waiting
        "available" -> R.string.network_state_available
        else -> R.string.network_kind_unknown
    }

@StringRes
fun primaryStatusLabelRes(raw: String): Int =
    when (raw.uppercase()) {
        "REACHABLE" -> R.string.primary_status_reachable
        "UNREACHABLE" -> R.string.primary_status_unreachable
        else -> R.string.value_dash
    }

@StringRes
fun failureReasonLabelRes(code: String): Int =
    when (code.uppercase()) {
        ProbeFailure.DNS -> R.string.failure_reason_dns
        ProbeFailure.TIMEOUT -> R.string.failure_reason_timeout
        ProbeFailure.TLS -> R.string.failure_reason_tls
        ProbeFailure.CONNECT -> R.string.failure_reason_connect
        ProbeFailure.NETWORK -> R.string.failure_reason_network
        ProbeFailure.HTTP_4XX -> R.string.failure_reason_http_4xx
        ProbeFailure.HTTP_5XX -> R.string.failure_reason_http_5xx
        ProbeFailure.CAPTIVE -> R.string.failure_reason_captive
        ProbeFailure.INVALID -> R.string.failure_reason_invalid
        else -> R.string.failure_reason_unknown
    }

@StringRes
fun pauseReasonLabelRes(code: String): Int =
    when (code) {
        "wifi_only" -> R.string.pause_reason_wifi
        "metered" -> R.string.pause_reason_metered
        "battery" -> R.string.pause_reason_battery
        "schedule" -> R.string.pause_reason_schedule
        else -> R.string.value_dash
    }

fun networkKindLabel(
    context: Context,
    raw: String,
): String = context.getString(networkKindLabelRes(raw))

fun networkStateLabel(
    context: Context,
    raw: String,
): String = context.getString(networkStateLabelRes(raw))

fun primaryStatusLabel(
    context: Context,
    raw: String,
): String = context.getString(primaryStatusLabelRes(raw))

fun historyNetworkKindLabel(
    context: Context,
    code: String,
): String =
    when (code) {
        "wifi" -> context.getString(R.string.network_kind_wifi)
        "mobile" -> context.getString(R.string.network_kind_mobile)
        "ethernet" -> context.getString(R.string.network_kind_ethernet)
        "vpn" -> context.getString(R.string.network_kind_vpn)
        "other" -> context.getString(R.string.network_kind_other)
        "unknown" -> context.getString(R.string.network_kind_unknown)
        else -> context.getString(R.string.value_dash)
    }

fun failureReasonLabel(
    context: Context,
    code: String,
): String = context.getString(failureReasonLabelRes(code))
