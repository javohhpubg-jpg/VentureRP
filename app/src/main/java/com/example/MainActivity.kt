package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.ApiKeyManager
import com.example.data.VentureDatabase
import com.example.data.VentureRepository
import com.example.firebase.configureAppCheck
import com.example.ui.screens.CharacterEditorScreen
import com.example.ui.screens.CharactersScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.PersonaAndAccountScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOnWhite
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceHighest
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VentureRPTheme
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.ChatViewModelFactory
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.MainViewModelFactory
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

const val ROUTE_CHARACTERS = "characters"
const val ROUTE_CHATS = "chats"
const val ROUTE_PERSONA = "persona"
const val ROUTE_CHARACTER_EDITOR = "character_editor"
const val ROUTE_CHAT = "chat"

private data class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_TABS = listOf(
    TopTab(ROUTE_CHARACTERS, "Personajlar", Icons.Filled.Groups, Icons.Outlined.Groups),
    TopTab(ROUTE_CHATS, "Chatlar", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    TopTab(ROUTE_PERSONA, "Persona", Icons.Filled.Person, Icons.Outlined.PersonOutline)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val repository = VentureRepository(VentureDatabase.getInstance(applicationContext))
        val apiKeyManager = ApiKeyManager(applicationContext)

        setContent {
            VentureRPTheme {
                VentureApp(
                    repository = repository,
                    apiKeyManager = apiKeyManager
                )
            }
        }
    }
}

@Composable
private fun VentureApp(
    repository: VentureRepository,
    apiKeyManager: ApiKeyManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isFirebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    val geminiApiKey by apiKeyManager.apiKey.collectAsStateWithLifecycle()

    var currentUser by remember {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }
    var isAuthLoading by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { /* Local mode stays accessible */ },
            scope = scope
        )
    }

    val mainViewModel: MainViewModel = viewModel(factory = MainViewModelFactory(repository))
    val characters by mainViewModel.characters.collectAsStateWithLifecycle()
    val chatSessions by mainViewModel.chatSessions.collectAsStateWithLifecycle()
    val personas by mainViewModel.personas.collectAsStateWithLifecycle()
    val activePersona by mainViewModel.activePersona.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedTag by mainViewModel.selectedFilterTag.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopNavigation = currentRoute in setOf(ROUTE_CHARACTERS, ROUTE_CHATS, ROUTE_PERSONA)

    val triggerGoogleSignIn = {
        isAuthLoading = true
        authErrorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAuthLoading = false
                currentUser = Firebase.auth.currentUser
            },
            onAuthError = { msg ->
                isAuthLoading = false
                authErrorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isAuthLoading = false
            }
        )
    }

    val triggerGoogleSignOut = {
        authErrorMessage = null
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = {
                currentUser = Firebase.auth.currentUser
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = DarkBackground,
            bottomBar = {
                if (showTopNavigation && !useNavRail) {
                    NavigationBar(
                        containerColor = DarkSurface,
                        tonalElevation = 0.dp
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DarkOnWhite,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = PureWhite,
                                    unselectedIconColor = MutedGray,
                                    unselectedTextColor = MutedGray
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (showTopNavigation && useNavRail) {
                    NavigationRail(
                        containerColor = DarkSurface
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = DarkOnWhite,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = PureWhite,
                                    unselectedIconColor = MutedGray,
                                    unselectedTextColor = MutedGray
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CHARACTERS,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_CHARACTERS) {
                        CharactersScreen(
                            characters = characters,
                            searchQuery = searchQuery,
                            selectedTag = selectedTag,
                            isGoogleSignedIn = currentUser != null,
                            onSearchQueryChange = mainViewModel::updateSearchQuery,
                            onTagToggle = mainViewModel::toggleFilterTag,
                            onCreateCharacterClick = {
                                navController.navigate("$ROUTE_CHARACTER_EDITOR/0")
                            },
                            onEditCharacterClick = { id ->
                                navController.navigate("$ROUTE_CHARACTER_EDITOR/$id")
                            },
                            onDeleteCharacter = mainViewModel::deleteCharacter,
                            onOpenChatClick = { characterId ->
                                mainViewModel.openOrCreateChatForCharacter(characterId) { sessionId ->
                                    navController.navigate("$ROUTE_CHAT/$sessionId")
                                }
                            },
                            onAccountClick = {
                                navController.navigate(ROUTE_PERSONA) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(ROUTE_CHATS) {
                        ChatsListScreen(
                            sessions = chatSessions,
                            onOpenSession = { sessionId ->
                                navController.navigate("$ROUTE_CHAT/$sessionId")
                            },
                            onDeleteSession = mainViewModel::deleteChatSession
                        )
                    }

                    composable(ROUTE_PERSONA) {
                        PersonaAndAccountScreen(
                            personas = personas,
                            activePersona = activePersona,
                            geminiApiKey = geminiApiKey,
                            onSaveGeminiApiKey = apiKeyManager::saveApiKey,
                            onClearGeminiApiKey = apiKeyManager::clearApiKey,
                            googleDisplayName = currentUser?.displayName,
                            googleEmail = currentUser?.email,
                            googlePhotoUrl = currentUser?.photoUrl?.toString(),
                            isGoogleSignedIn = currentUser != null,
                            isAuthLoading = isAuthLoading,
                            authErrorMessage = authErrorMessage,
                            onGoogleSignInClick = triggerGoogleSignIn,
                            onGoogleSignOutClick = triggerGoogleSignOut,
                            persistPickedImage = mainViewModel::persistPickedImage,
                            onSavePersona = { persona -> mainViewModel.savePersona(persona, true) },
                            onSelectPersona = mainViewModel::setActivePersona,
                            onDeletePersona = mainViewModel::deletePersona
                        )
                    }

                    composable(
                        route = "$ROUTE_CHARACTER_EDITOR/{characterId}",
                        arguments = listOf(navArgument("characterId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val characterId = backStackEntry.arguments?.getLong("characterId") ?: 0L
                        CharacterEditorScreen(
                            characterId = if (characterId > 0L) characterId else null,
                            loadCharacter = mainViewModel::getCharacter,
                            persistPickedImage = mainViewModel::persistPickedImage,
                            onSave = { entity ->
                                mainViewModel.saveCharacter(entity) {
                                    navController.popBackStack()
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = "$ROUTE_CHAT/{sessionId}",
                        arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: 0L
                        val chatViewModel: ChatViewModel = viewModel(
                            key = "chat_$sessionId",
                            factory = ChatViewModelFactory(sessionId, repository, apiKeyManager)
                        )
                        val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()

                        ChatScreen(
                            uiState = chatUiState,
                            onSendMessage = chatViewModel::sendMessage,
                            onRegenerate = chatViewModel::regenerateResponse,
                            onContinue = chatViewModel::continueResponse,
                            onResetChat = chatViewModel::resetChat,
                            onDeleteMessage = chatViewModel::deleteMessage,
                            onDismissError = chatViewModel::dismissError,
                            onRetryError = chatViewModel::retryLastTurn,
                            onOpenApiKeyPrompt = chatViewModel::openApiKeyPrompt,
                            onDismissApiKeyPrompt = chatViewModel::dismissApiKeyPrompt,
                            onSaveApiKey = chatViewModel::saveApiKey,
                            onEditCharacter = { charId ->
                                navController.navigate("$ROUTE_CHARACTER_EDITOR/$charId")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
