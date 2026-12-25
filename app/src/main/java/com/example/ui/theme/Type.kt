package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val ArchivoFontFamily = FontFamily(
  Font(R.font.archivo, FontWeight.SemiBold),
  Font(R.font.archivo, FontWeight.Bold),
)

val RedditSansFontFamily = FontFamily(
  Font(R.font.reddit_sans, FontWeight.Normal),
  Font(R.font.reddit_sans, FontWeight.SemiBold),
)

val IbmPlexMonoFontFamily = FontFamily(
  Font(R.font.ibm_plex_mono, FontWeight.Normal),
  Font(R.font.ibm_plex_mono, FontWeight.Medium),
)

// Set of Material typography styles to start with
val Typography =
  Typography(
    bodyLarge =
      TextStyle(
        fontFamily = RedditSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.25.sp,
      )
  )
