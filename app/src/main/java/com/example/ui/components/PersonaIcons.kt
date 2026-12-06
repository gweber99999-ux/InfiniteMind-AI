package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.ui.graphics.vector.ImageVector

data class PersonaIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

val PERSONA_ICON_OPTIONS = listOf(
    PersonaIconOption("spark", "Universal", Icons.Rounded.AutoAwesome),
    PersonaIconOption("code", "Code", Icons.Rounded.Code),
    PersonaIconOption("palette", "Kreativ", Icons.Rounded.Palette),
    PersonaIconOption("school", "Wissen", Icons.Rounded.School),
    PersonaIconOption("terminal", "System", Icons.Rounded.Terminal),
    PersonaIconOption("psychology", "Deep", Icons.Rounded.Psychology)
)

fun personaIconForKey(key: String): ImageVector =
    PERSONA_ICON_OPTIONS.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.AutoAwesome
