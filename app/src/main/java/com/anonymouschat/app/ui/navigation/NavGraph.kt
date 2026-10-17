// ui/navigation/NavGraph.kt
package com.anonymouschat.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.BlendMode.Companion.Screen
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import com.anonymouschat.app.ui.features.auth.accountSelector.AccountSelectorViewModel
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import androidx.lifecycle.Lifecycle
import kotlin.io.encoding.Base64
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.CoroutineScope
import com.anonymouschat.app.data.remote.api.AuthApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.anonymouschat.app.data.remote.ws.MessageSocketManager
import android.util.Log
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.anonymouschat.app.ui.features.invite.ShowQrScreen
import com.anonymouschat.app.ui.features.invite.ScanQrScreen
import com.anonymouschat.app.ui.features.messages.MessagesScreen
import com.anonymouschat.app.R
import com.anonymouschat.app.data.RetrofitClient
import com.anonymouschat.app.data.local.SessionStorage
import com.anonymouschat.app.data.repository.AuthRepository
import com.anonymouschat.app.domain.usecase.auth.LoginUseCase
import com.anonymouschat.app.ui.features.auth.register.RegisterScreen
import com.anonymouschat.app.ui.features.auth.welcome.WelcomeScreen
import com.anonymouschat.app.ui.features.chat.ChatScreen
import com.anonymouschat.app.ui.features.contacts.ContactsScreen
import com.anonymouschat.app.ui.theme.AppColors
import com.anonymouschat.app.ui.features.auth.accountSelector.AccountSelectorScreen
import com.anonymouschat.app.ui.features.auth.seedPhraseScreen.SeedPhraseScreen
import com.anonymouschat.app.ui.features.search.SearchScreen
import com.anonymouschat.app.ui.features.search.SearchViewModel
import com.anonymouschat.app.ui.features.search.SearchViewModelFactory
import com.anonymouschat.app.ui.features.settings.SettingsScreen


sealed class BottomTab(
    val route: String,
    val label: String,
    val iconOutline: Int,
    val iconFilled: Int
) {
    object Contacts : BottomTab(
        Routes.CONTACTS, "Contacts",
        R.drawable.ic_person_outline,
        R.drawable.ic_person_filled
    )
    object Messages : BottomTab(
        Routes.MESSAGES, "Messages",
        R.drawable.ic_messages_outline,
        R.drawable.ic_messages_filled
    )
    object Settings : BottomTab(
        Routes.SETTINGS, "Setting",
        R.drawable.ic_settings_outline,
        R.drawable.ic_settings_filled
    )
}

val bottomTabs = listOf(
    BottomTab.Contacts,
    BottomTab.Messages,
    BottomTab.Settings
)

val mainRoutes = setOf(
    Routes.CONTACTS,
    Routes.MESSAGES,
    Routes.SETTINGS
)

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current.applicationContext

    val currentViewModel: AppViewModel = viewModel(
        factory = AppViewModelFactory(context = context)
    )

    val isSocketConnected by currentViewModel.isSocketConnected.collectAsStateWithLifecycle()

    // 6. Tu UI intacta
    val lifecycleOwner = LocalLifecycleOwner.current
    val id by currentViewModel.id
    val username by currentViewModel.username.collectAsState()
    val isLoading by currentViewModel.isLoading
    var shouldShowLogo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        currentViewModel.loadIdentity()
    }

    LaunchedEffect(Unit) {
        com.anonymouschat.app.data.remote.SessionExpiredNotifier.sessionExpired.collect {
            currentViewModel.refreshActiveIdentity()
            currentViewModel.isAppLocked = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                currentViewModel.refreshActiveIdentity()

                if (!currentViewModel.id.value.isNullOrBlank()) {

                    currentViewModel.isAppLocked = true

                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            SessionStorage.clearSession(context)
                            MessageSocketManager.disconnect()
                        } catch (e: Exception) {
                        }
                    }

                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val currentBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStack?.destination?.route


    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = AppColors.Background,
            bottomBar = {
                if (currentRoute in mainRoutes) {
                    BottomBar(currentRoute = currentRoute) { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }
        ) { innerPadding ->

            LaunchedEffect(currentViewModel.isAppLocked) {
                if (currentViewModel.isAppLocked) {
                    val current = navController.currentBackStackEntry?.destination?.route

                    if (!currentViewModel.id.value.isNullOrBlank() && current != Routes.SEED_PHRASE) {
                        shouldShowLogo = true
                        navController.navigate(Routes.seedPhrase(currentViewModel.id.value!!)) {
                            popUpTo(0) { inclusive = true }
                        }
                        shouldShowLogo = false
                    }
                    currentViewModel.isAppLocked = false
                }
            }

            NavHost(
                navController,
                startDestination = Routes.SPLASH,
                Modifier.padding(innerPadding)
            ) {

                composable(Routes.SPLASH) {

                    LaunchedEffect(isLoading) {
                        if (!isLoading) {
                            val destination = if (!id.isNullOrBlank()) Routes.seedPhrase(id!!) else Routes.WELCOME
                            navController.navigate(destination) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    }
                }

                composable(Routes.WELCOME) {
                    WelcomeScreen(
                        { navController.navigate(Routes.REGISTER) },
                        { navController.navigate(Routes.ACCOUNT_SELECTOR) }
                    )
                }

                composable(Routes.ACCOUNT_SELECTOR) {
                    AccountSelectorScreen(
                        appViewModel = currentViewModel,
                        onAccountSelected = { accountId ->
                            navController.navigate(Routes.seedPhrase(accountId)) {
                                popUpTo(0) {
                                    inclusive = true
                                }
                            }
                        },
                        onBack = { navController.popBackStack() },
                        onRegister = { navController.navigate(Routes.REGISTER) }
                    )
                }

                composable(Routes.REGISTER) {
                    RegisterScreen(
                        appViewModel = currentViewModel,
                        {
                            navController.navigate(Routes.CONTACTS) {
                                popUpTo(0) { inclusive = true }
                            }
                        }, {
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = Routes.SEED_PHRASE,
                    arguments = listOf(navArgument("accountId") { type = NavType.StringType })
                ) {

                    SeedPhraseScreen(
                        appViewModel = currentViewModel,
                        onSuccess = {
                            navController.navigate(Routes.MESSAGES) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onLogout = {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onAccountWiped = {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.MESSAGES) {
                    MessagesScreen(
                        username = username,
                        accountId = id ?: "",
                        isSocketConnected = isSocketConnected,
                        onOpenChat = { contactId ->
                            navController.navigate(Routes.chat(contactId))
                        },
                        onOpenSearch = {
                            navController.navigate(Routes.SEARCH)
                        },
                        onShowQr = { accId ->
                            navController.navigate(Routes.showQr(accId))
                        },
                        onScanQr = { accId ->
                            navController.navigate(Routes.scanQr(accId))
                        },
                        onLogout = {
                            currentViewModel.logout {
                                navController.navigate(Routes.WELCOME) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(Routes.CONTACTS) {
                    ContactsScreen(
                        username = username,
                        accountId = id ?: "",
                        isSocketConnected = isSocketConnected,
                        onOpenChat = { contactId ->
                            navController.navigate(Routes.chat(contactId))
                        },
                        onShowQr = { accId ->
                            navController.navigate(Routes.showQr(accId))
                        },
                        onScanQr = { accId ->
                            navController.navigate(Routes.scanQr(accId))
                        },
                        onLogout = {
                            currentViewModel.logout {
                                navController.navigate(Routes.WELCOME) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen()
                }

                composable(
                    route = Routes.CHAT,
                    arguments = listOf(
                        navArgument("conversationId") { type = NavType.StringType },
                        navArgument("messageId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val safeId = backStackEntry.arguments?.getString("conversationId") ?: ""
                    val targetMessageId = backStackEntry.arguments?.getString("messageId")

                    val peerSessionId = try {
                        val byteArray = ByteArray(safeId.length / 2)
                        for (i in byteArray.indices) {
                            val index = i * 2
                            byteArray[i] = safeId.substring(index, index + 2).toInt(16).toByte()
                        }
                        String(byteArray, Charsets.UTF_8)
                    } catch (e: Exception) {
                        safeId
                    }

                    ChatScreen(
                        peerSessionId = peerSessionId,
                        targetMessageId = targetMessageId,
                        onBack = { navController.popBackStack() }
                    )
                }


                composable(
                    route = Routes.SHOW_QR,
                    arguments = listOf(navArgument("accountId") { type = NavType.StringType })
                ) { backStackEntry ->
                    ShowQrScreen(
                        accountId = backStackEntry.arguments?.getString("accountId") ?: "",
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.SCAN_QR,
                    arguments = listOf(navArgument("accountId") { type = NavType.StringType })
                ) { backStackEntry ->
                    ScanQrScreen(
                        accountId = backStackEntry.arguments?.getString("accountId") ?: "",
                        onContactAdded = { peerSessionId ->
                            navController.navigate(Routes.chat(peerSessionId)) {
                                popUpTo(Routes.CONTACTS)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SEARCH) {
                    val searchViewModel: SearchViewModel = viewModel(
                        factory = SearchViewModelFactory(LocalContext.current)
                    )

                    SearchScreen(
                        viewModel = searchViewModel,
                        onBackClick = { navController.popBackStack() },
                        onOpenChat = { peerSessionId, targetMessageId ->
                            navController.navigate(Routes.chat(peerSessionId, targetMessageId)) {
                                popUpTo(Routes.SEARCH) { inclusive = true }
                            }
                        }
                    )
                }


            }
        }
    }
}

@Composable
fun BottomBar(
    currentRoute: String?,
    onTabSelected: (String) -> Unit
) {
    NavigationBar(
        containerColor = AppColors.Background,
        modifier = Modifier
            .height(83.dp)
            .zIndex(1f)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(0.dp),
                clip = false
            )
            .drawWithContent {
                drawContent()

                val strokeWidth = 0.5.dp.toPx()
                val y = strokeWidth / 2

                drawLine(
                    color = Color.White.copy(alpha = 0.15f),
                    start = androidx.compose.ui.geometry.Offset(0f, y),
                    end = androidx.compose.ui.geometry.Offset(size.width, y),
                    strokeWidth = strokeWidth
                )
            }
    ){
        bottomTabs.forEach { tab ->
            val isSelected = currentRoute == tab.route

            NavigationBarItem(
                selected = isSelected,
                onClick  = { onTabSelected(tab.route) },
                icon = {
                    Icon(
                        painter = painterResource(
                            id = if (isSelected) tab.iconFilled else tab.iconOutline
                        ),
                        contentDescription = tab.label,
                        modifier = Modifier.size(24.dp)
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        fontSize = 9.sp,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor   = Color.White,
                    selectedTextColor   = Color.White,
                    unselectedIconColor = Color.White,
                    unselectedTextColor = Color.White,
                    indicatorColor      = Color.White.copy(0.1f)
                )
            )
        }
    }
}