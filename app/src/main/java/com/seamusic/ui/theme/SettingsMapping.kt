package com.seamusic.ui.theme

import com.seamusic.domain.model.AccentKey
import com.seamusic.domain.model.ThemePreference

/**
 * Bridges the persisted preference enums to the UI-layer palette types. Kept in
 * the theme package so the domain layer never has to know about colours.
 */
fun ThemePreference.toThemeMode(): ThemeMode = ThemeMode.valueOf(name)

fun ThemeMode.toPreference(): ThemePreference = ThemePreference.valueOf(name)

fun AccentKey.toAccentOption(): AccentOption = AccentOption.fromKey(name)

fun AccentOption.toKey(): AccentKey = AccentKey.fromKey(name)
