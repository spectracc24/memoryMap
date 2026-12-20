package com.memorymap.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.memorymap.app.Services

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val start = if (Services.prefs.onboarded) "home" else "onboarding"
    NavHost(navController = nav, startDestination = start) {
        composable("onboarding") {
            OnboardingScreen(onDone = {
                Services.prefs.onboarded = true
                nav.navigate("home") { popUpTo("onboarding") { inclusive = true } }
            })
        }
        composable("home") {
            HomeScreen(
                onCreate = { nav.navigate("location") },
                onOpen = { nav.navigate("editor/$it") },
                onSettings = { nav.navigate("settings") }
            )
        }
        composable(
            "location?pid={pid}",
            arguments = listOf(navArgument("pid") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) {
            LocationScreen(
                onBack = { nav.popBackStack() },
                onDone = { id, isNew ->
                    if (isNew) nav.navigate("editor/$id") { popUpTo("home") } else nav.popBackStack()
                }
            )
        }
        composable("editor/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
            EditorScreen(
                onBack = { nav.popBackStack() },
                onExport = { nav.navigate("export/$it") },
                onChangeLocation = { nav.navigate("location?pid=$it") }
            )
        }
        composable("export/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            ExportScreen(projectId = entry.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() })
        }
        composable("settings") {
            SettingsScreen(onBack = { nav.popBackStack() }, onDoc = { nav.navigate("doc/$it") })
        }
        composable("doc/{kind}", arguments = listOf(navArgument("kind") { type = NavType.StringType })) { entry ->
            DocScreen(kind = entry.arguments?.getString("kind") ?: "help", onBack = { nav.popBackStack() })
        }
    }
}
