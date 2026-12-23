/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import nl.tartaruzz.autoclicky.model.Playback
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun shortDateTime(timeMs: Long, locale: Locale): String =
    DateTimeFormatter.ofPattern("d MMM HH:mm", locale).format(Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()))

/** Minutes and seconds, "1:05". */
fun clock(timeMs: Long): String = "%d:%02d".format(timeMs / 60_000, timeMs / 1_000 % 60)

/** Seconds with two decimals, "1.25". */
@Composable
fun preciseSeconds(timeMs: Long): String = "%.2f".format(appLocale(), timeMs / 1_000f)

/** A number without needless decimals, "1.5" and "2". */
@Composable
fun number(value: Float): String = "%.2f".format(appLocale(), value).trimEnd('0').trimEnd('.', ',')

@Composable
private fun appLocale(): Locale = LocalConfiguration.current.locales[0]

fun repeatLabel(repeat: Int): String = if (repeat == Playback.ENDLESS) "∞" else "$repeat×"
