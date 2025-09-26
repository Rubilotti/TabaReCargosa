package com.example.tabarecargosa

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.compose.foundation.layout.padding

sealed class BottomNavItem(val route: String, val label: String) {
    object Home : BottomNavItem("home", "Inicio")
    object Historia : BottomNavItem("historia", "Historia")
    object Integrantes : BottomNavItem("integrantes", "Integrantes")
    object Espectaculos : BottomNavItem("espectaculos", "Espectáculos")
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            NavigationBar {
                val currentDestination = navController.currentDestination
                listOf(
                    BottomNavItem.Home,
                    BottomNavItem.Historia,
                    BottomNavItem.Integrantes,
                    BottomNavItem.Espectaculos
                ).forEach { item ->
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == item.route } == true,
                        onClick = { navController.navigate(item.route) },
                        label = { Text(item.label) },
                        icon = {}
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomNavItem.Home.route) {
                HomeScreen()
            }
            composable(BottomNavItem.Historia.route) {
                HistoriaScreen()
            }
            composable(BottomNavItem.Integrantes.route) {
                IntegrantesScreen()
            }
            composable(BottomNavItem.Espectaculos.route) {
                EspectaculosScreen { espectaculo ->
                    navController.navigate("canciones/$espectaculo")
                }
            }
            composable(
                "canciones/{espectaculo}",
                arguments = listOf(navArgument("espectaculo") { type = NavType.StringType })
            ) { backStackEntry ->
                val espectaculo = backStackEntry.arguments?.getString("espectaculo") ?: ""
                CancionesScreen(
                    espectaculo = espectaculo,
                    onSelect = { cancion ->
                        navController.navigate("letra/$espectaculo/$cancion")
                    },
                    onBack = { navController.popBackStack() } // <-- The 'onBack' parameter is not defined in CancionesScreen
                )
            }
            // En AppNavigation.kt
            composable(
                "letra/{espectaculo}/{cancion}",
                arguments = listOf(
                    navArgument("espectaculo") { type = NavType.StringType },
                    navArgument("cancion") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val espectaculo = backStackEntry.arguments?.getString("espectaculo") ?: ""
                val cancion = backStackEntry.arguments?.getString("cancion") ?: ""
                LetraScreen(
                    espectaculo = espectaculo,
                    cancion = cancion,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
