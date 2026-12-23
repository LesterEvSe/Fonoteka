package app.musicapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import app.musicapp.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun countSongs(count: Int): String = pluralStringResource(R.plurals.songs, count, count)

@Composable
fun countPlaylists(count: Int): String = pluralStringResource(R.plurals.playlists, count, count)

@Composable
fun countLinks(notChecked: Int): String = pluralStringResource(R.plurals.not_checked_links, notChecked, notChecked)

fun formatLength(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

fun formatTime(time: Instant): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(time)

fun formatDate(time: Instant): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(time)
