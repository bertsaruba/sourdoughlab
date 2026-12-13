package com.sourdoughlab.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sourdoughlab.ui.screens.bakes.BakeDetailScreen
import com.sourdoughlab.ui.screens.bakes.BakeFormScreen
import com.sourdoughlab.ui.screens.bakes.BakeListScreen
import com.sourdoughlab.ui.screens.calculator.CalculatorScreen
import com.sourdoughlab.ui.screens.chat.ChatListScreen
import com.sourdoughlab.ui.screens.chat.ChatScreen
import com.sourdoughlab.ui.screens.climate.ClimateScreen
import com.sourdoughlab.ui.screens.vagus.VagusScreen

@Composable
fun SourdoughLabNavHost() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val showBottomBar = currentRoute in BottomNavItems.map { it.destination.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomNavItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.destination.route,
                            onClick = {
                                navController.navigate(item.destination.route) {
                                    popUpTo(Destination.Bakes.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Bakes.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Destination.Bakes.route) {
                BakeListScreen(
                    onNewBake = { navController.navigate(Destination.NewBake.route) },
                    onOpenBake = { id -> navController.navigate("bakes/$id") },
                )
            }
            composable(Destination.NewBake.route) {
                BakeFormScreen(bakeId = null, onDone = { navController.popBackStack() })
            }
            composable(
                Destination.EditBake.ROUTE,
                arguments = listOf(navArgument(Destination.EditBake.ARG) { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong(Destination.EditBake.ARG) ?: 0L
                BakeFormScreen(bakeId = id, onDone = { navController.popBackStack() })
            }
            composable(
                Destination.BakeDetail.ROUTE,
                arguments = listOf(navArgument(Destination.BakeDetail.ARG) { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong(Destination.BakeDetail.ARG) ?: 0L
                BakeDetailScreen(
                    bakeId = id,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("bakes/$id/edit") },
                    onDiscuss = { conversationId ->
                        navController.navigate("chat/$conversationId")
                    },
                )
            }
            composable(Destination.Vagus.route) { VagusScreen() }
            composable(Destination.Calculator.route) { CalculatorScreen() }
            composable(Destination.Climate.route) { ClimateScreen() }
            composable(Destination.Chat.route) {
                ChatListScreen(
                    onOpenConversation = { id -> navController.navigate("chat/$id") },
                )
            }
            composable(
                Destination.ChatThread.ROUTE,
                arguments = listOf(navArgument(Destination.ChatThread.ARG) { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong(Destination.ChatThread.ARG) ?: 0L
                ChatScreen(
                    conversationId = id,
                    onBack = { navController.popBackStack() },
                    onNewBake = { navController.navigate(Destination.NewBake.route) },
                )
            }
        }
    }
}
