package com.stickbridge.presentation.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.presentation.navigation.Route

@Composable
fun StickBridgeNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Route.Home.path
    ) {
        composable(Route.Home.path) {
            HomeScreen(
                onNavigateToImport = { url ->
                    navController.navigate(Route.Import.create(url))
                },
                onNavigateToPack = { pack ->
                    if (pack.conversionStatus == PackStatus.READY || pack.conversionStatus == PackStatus.IMPORTED_TO_WHATSAPP) {
                        navController.navigate(Route.WhatsAppPreview.create(pack.id))
                    } else {
                        navController.navigate(Route.StickerPreview.create(pack.id))
                    }
                },
                onNavigateToHistory = { navController.navigate(Route.History.path) },
                onNavigateToSettings = { navController.navigate(Route.Settings.path) }
            )
        }

        composable(
            route = Route.Import.path,
            arguments = listOf(navArgument("encodedUrl") { type = NavType.StringType })
        ) {
            ImportScreen(
                onBack = { navController.popBackStack() },
                onImportCompleted = { packId ->
                    navController.navigate(Route.StickerPreview.create(packId)) {
                        popUpTo(Route.Home.path)
                    }
                }
            )
        }

        composable(
            route = Route.StickerPreview.path,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) {
            StickerPreviewScreen(
                onBack = { navController.popBackStack() },
                onStartConversion = { packId ->
                    navController.navigate(Route.Conversion.create(packId))
                }
            )
        }

        composable(
            route = Route.Conversion.path,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) {
            ConversionScreen(
                onBack = { navController.popBackStack() },
                onConversionFinished = { packId ->
                    navController.navigate(Route.WhatsAppPreview.create(packId)) {
                        popUpTo(Route.StickerPreview.path)
                    }
                }
            )
        }

        composable(
            route = Route.WhatsAppPreview.path,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) {
            WhatsAppPreviewScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Route.History.path) {
            HistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenPack = { pack ->
                    if (pack.conversionStatus == PackStatus.READY || pack.conversionStatus == PackStatus.IMPORTED_TO_WHATSAPP) {
                        navController.navigate(Route.WhatsAppPreview.create(pack.id))
                    } else {
                        navController.navigate(Route.StickerPreview.create(pack.id))
                    }
                },
                onRetryPack = { packId ->
                    navController.navigate(Route.Conversion.create(packId))
                }
            )
        }

        composable(Route.Settings.path) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
