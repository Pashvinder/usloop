package com.usloop.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.usloop.app.R

val PatrickHandFamily = FontFamily(
    Font(R.font.patrick_hand, FontWeight.Normal)
)

val NunitoFamily = FontFamily(
    Font(R.font.nunito_variable, FontWeight.Normal),
    Font(R.font.nunito_variable, FontWeight.Medium),
    Font(R.font.nunito_variable, FontWeight.SemiBold),
    Font(R.font.nunito_variable, FontWeight.Bold)
)

val UsloopTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PatrickHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        color = UsloopColors.Ink
    ),
    headlineMedium = TextStyle(
        fontFamily = PatrickHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        color = UsloopColors.Ink
    ),
    titleLarge = TextStyle(
        fontFamily = PatrickHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = UsloopColors.Ink
    ),
    titleMedium = TextStyle(
        fontFamily = PatrickHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = UsloopColors.Ink
    ),
    bodyLarge = TextStyle(
        fontFamily = NunitoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = UsloopColors.Ink
    ),
    bodyMedium = TextStyle(
        fontFamily = NunitoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = UsloopColors.Ink
    ),
    labelLarge = TextStyle(
        fontFamily = PatrickHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        color = UsloopColors.Ink
    ),
    labelMedium = TextStyle(
        fontFamily = PatrickHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        color = UsloopColors.Ink
    ),
    labelSmall = TextStyle(
        fontFamily = NunitoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = UsloopColors.Ink
    )
)
