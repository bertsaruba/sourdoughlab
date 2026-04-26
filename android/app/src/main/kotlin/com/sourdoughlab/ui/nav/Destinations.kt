package com.sourdoughlab.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Destination(val route: String) {
    data object Bakes : Destination("bakes")
    data object NewBake : Destination("bakes/new")
    data class BakeDetail(val id: Long) : Destination("bakes/$id") {
        companion object {
            const val ROUTE = "bakes/{id}"
            const val ARG = "id"
        }
    }
    data class EditBake(val id: Long) : Destination("bakes/$id/edit") {
        companion object {
            const val ROUTE = "bakes/{id}/edit"
            const val ARG = "id"
        }
    }
    data object Vagus : Destination("vagus")
    data object Calculator : Destination("calculator")
    data object Climate : Destination("climate")
    data object Chat : Destination("chat")
    data class ChatThread(val id: Long) : Destination("chat/$id") {
        companion object {
            const val ROUTE = "chat/{id}"
            const val ARG = "id"
        }
    }
}

data class BottomNavItem(
    val destination: Destination,
    val label: String,
    val icon: ImageVector,
)

val BottomNavItems = listOf(
    BottomNavItem(Destination.Bakes, "Bakes", Icons.AutoMirrored.Outlined.MenuBook),
    BottomNavItem(Destination.Vagus, "Vagus", Icons.Outlined.Science),
    BottomNavItem(Destination.Calculator, "Recipe", Icons.Outlined.Calculate),
    BottomNavItem(Destination.Climate, "Climate", Icons.Outlined.Thermostat),
    BottomNavItem(Destination.Chat, "Chat", Icons.AutoMirrored.Outlined.Chat),
)
