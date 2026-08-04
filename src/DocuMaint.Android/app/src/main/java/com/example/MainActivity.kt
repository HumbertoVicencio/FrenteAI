package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import com.example.ui.screens.*
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.PulsoTheme
import com.example.viewmodels.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.data.local.DatabaseProvider.init(this)
        com.example.data.network.ConnectivityObserver.init(this)
        com.example.data.local.SyncPreferences.init(this)
        enableEdgeToEdge()
        setContent {
            val userProfileViewModel: UserProfileViewModel = viewModel { UserProfileViewModel() }
            val appTheme by SessionManager.instance.appTheme.collectAsState()
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val useDarkTheme = when (appTheme) {
                "Mine-Dark" -> true
                "Daylight" -> false
                "Oscuro" -> true
                "Claro" -> false
                "Automático (Sistema)" -> isSystemDark
                else -> true
            }

            PulsoTheme(darkTheme = useDarkTheme) {
                val navController = rememberNavController()
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val coroutineScope = rememberCoroutineScope()
                // Estado del panel de historial de chat, levantado acá (en vez de vivir dentro
                // de SignageChatScreen) para que un mismo trigger sirva tanto desde el header del
                // Chat como desde "Conversaciones recientes" del Dashboard, y para que el panel
                // se renderice fuera del Scaffold (ver más abajo) y así pueda ocupar el 100% del
                // alto de la pantalla, sobreponiéndose al footer de navegación como en el
                // prototipo — dentro del Scaffold, el área de contenido ya está recortada por el
                // padding inferior que reserva la barra de navegación.
                var showHistoryPanel by remember { mutableStateOf(false) }

                // Instantiate ViewModels
                val loginViewModel: LoginViewModel = viewModel { LoginViewModel() }
                val faenaSelectionViewModel: FaenaSelectionViewModel = viewModel { FaenaSelectionViewModel() }
                val dashboardViewModel: DashboardViewModel = viewModel { DashboardViewModel() }
                val chatViewModel: ChatViewModel = viewModel { ChatViewModel() }
                val libraryViewModel: LibraryViewModel = viewModel { LibraryViewModel() }
                val maintainersViewModel: MaintainersViewModel = viewModel { MaintainersViewModel() }
                val documentManagementViewModel: DocumentManagementViewModel = viewModel { DocumentManagementViewModel() }
                val adminViewModel: AdminViewModel = viewModel { AdminViewModel() }
                val dataViewModel: DataViewModel = viewModel { DataViewModel() }

                // Authentication session state observer
                val currentUser by SessionManager.instance.currentUser.collectAsState()
                val dashboardUiState by dashboardViewModel.uiState.collectAsState()

                // El footer de navegación del prototipo cambia por rol: Técnico/VisualizadorDocumento
                // ve Inicio/Chat IA/Biblioteca; los roles admin-ish (mismo criterio que isAdminIsh en
                // DashboardScreen.kt) ven Panel/Validaciones/Documentos/Parámetros — cada ítem admin
                // oculto si el rol no lo habilita, mismo criterio que ya usa el drawer (MainDrawerLayout.kt).
                val isAdminIsh = currentUser?.let {
                    it.hasRole("AdminDocumentos") || it.hasRole("ValidadorDocumentos") ||
                        it.hasRole("AdminEmpresa") || it.hasRole("SysAdmin")
                } == true
                val canValidate = currentUser?.hasRole("ValidadorDocumentos") == true
                val canManageDocuments = currentUser?.hasRole("AdminDocumentos") == true
                val pendingValidationsCount = (dashboardUiState as? DashboardUiState.Success)?.pendingValidationsCount ?: 0

                // Antes esto bloqueaba toda la app con un velo opaco + spinner de 400ms en
                // CADA navegación (aunque no hubiera ninguna carga real en curso) — se
                // reemplaza por transiciones animadas reales en el NavHost (fade + slide),
                // que no bloquean taps y solo duran lo que dura la animación de entrada/salida.
                val navBackStackEntry by navController.currentBackStackEntryAsState()

                // Box raíz: el panel de historial de chat se dibuja acá como hermano del
                // Scaffold (no dentro de su content lambda) para que su fillMaxSize() abarque
                // la ventana completa, incluida el área del footer de navegación.
                Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    bottomBar = {
                        val currentRoute = navBackStackEntry?.destination?.route
                        if (currentRoute != null && currentRoute != "login" && currentRoute != ROUTE_SELECT_FAENA) {
                            SignageBottomNav(
                                items = if (isAdminIsh) {
                                    listOfNotNull(
                                        SignageBottomNavItem("Panel", Icons.Default.BarChart, ROUTE_DASHBOARD),
                                        if (canValidate) SignageBottomNavItem("Validaciones", Icons.AutoMirrored.Filled.FactCheck, ROUTE_VALIDATIONS, badgeCount = pendingValidationsCount) else null,
                                        if (canManageDocuments) SignageBottomNavItem("Documentos", Icons.Default.Description, ROUTE_MANAGE_DOCS) else null,
                                        if (canManageDocuments) SignageBottomNavItem("Parámetros", Icons.Default.GridView, ROUTE_EQUIPMENT_MAINT) else null
                                    )
                                } else {
                                    listOf(
                                        SignageBottomNavItem("Inicio", Icons.Default.Dashboard, ROUTE_DASHBOARD),
                                        SignageBottomNavItem("Chat IA", Icons.Default.SmartToy, ROUTE_CHAT),
                                        SignageBottomNavItem("Biblioteca", Icons.AutoMirrored.Filled.MenuBook, ROUTE_LIBRARY)
                                    )
                                },
                                currentRoute = currentRoute,
                                onNavigate = { route ->
                                    navController.navigate(route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    // Solo el padding inferior (alto medido de la SignageBottomNav) — cada
                    // pantalla ya reserva su propio espacio superior con systemBarsPadding(),
                    // así que sumar también el padding superior de Scaffold duplicaba el inset
                    // de la barra de estado y dejaba un espacio vacío extra arriba del header.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = "login",
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = {
                                fadeIn(tween(220)) + slideInHorizontally(tween(220)) { fullWidth -> fullWidth / 8 }
                            },
                            exitTransition = {
                                fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { fullWidth -> -fullWidth / 8 }
                            },
                            popEnterTransition = {
                                fadeIn(tween(220)) + slideInHorizontally(tween(220)) { fullWidth -> -fullWidth / 8 }
                            },
                            popExitTransition = {
                                fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { fullWidth -> fullWidth / 8 }
                            }
                        ) {
                    // 1. LOGIN DESTINATION
                    composable("login") {
                        LoginScreen(
                            viewModel = loginViewModel,
                            onLoginSuccess = {
                                // El backend solo embebe FaenaId en el JWT cuando el usuario tiene
                                // exactamente una faena; con más de una, hay que elegir antes de
                                // entrar al Dashboard (AuthController.Login/select-tenant).
                                val sitesCount = SessionManager.instance.currentUser.value?.sites?.size ?: 0
                                val destination = if (sitesCount > 1) ROUTE_SELECT_FAENA else ROUTE_DASHBOARD
                                navController.navigate(destination) {
                                    popUpTo("login") { inclusive = true }
                                }
                            }
                        )
                    }

                    // 1.5. SELECCIÓN DE FAENA — obligatoria post-login si el usuario tiene más de
                    // una faena (sin MainDrawerLayout, mismo criterio que Perfil/pantallas de
                    // detalle); también se reutiliza desde "CAMBIAR" en el drawer.
                    composable(ROUTE_SELECT_FAENA) {
                        FaenaSelectionScreen(
                            viewModel = faenaSelectionViewModel,
                            libraryViewModel = libraryViewModel,
                            canGoBack = navController.previousBackStackEntry != null,
                            onBack = { navController.popBackStack() },
                            onFaenaSelected = {
                                navController.navigate(ROUTE_DASHBOARD) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        )
                    }

                    // 2. DASHBOARD DESTINATION
                    composable(ROUTE_DASHBOARD) {
                        MainDrawerLayout(
                            navController = navController,
                            drawerState = drawerState,
                            onLogout = {
                                SessionManager.instance.logout()
                                navController.navigate("login") {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        ) {
                            DashboardScreen(
                                viewModel = dashboardViewModel,
                                dataViewModel = dataViewModel,
                                libraryViewModel = libraryViewModel,
                                chatViewModel = chatViewModel,
                                drawerState = drawerState,
                                onNavigateToChat = {
                                    // Mismo patrón que la barra inferior/drawer (MainActivity.kt) —
                                    // navegar sin popUpTo/launchSingleTop apilaba una instancia
                                    // duplicada de Chat en el back stack y dejaba al usuario sin
                                    // poder salir de la pantalla con los botones de navegación.
                                    navController.navigate(ROUTE_CHAT) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToLibrary = {
                                    navController.navigate(ROUTE_LIBRARY) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToProfile = {
                                    navController.navigate(ROUTE_PROFILE) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToValidations = {
                                    navController.navigate(ROUTE_VALIDATIONS) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onAskAboutDoc = { doc ->
                                    // Mismo flujo que Biblioteca (ver ROUTE_LIBRARY más abajo) —
                                    // preselecciona equipo/componente del documento en el chat.
                                    chatViewModel.prefillFromDocument(doc)
                                    navController.navigate(ROUTE_CHAT) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onResumeChatSession = { sessionId ->
                                    // Mismo patrón que el Historial dentro de Chat IA (ChatScreen.kt) —
                                    // selecciona la sesión guardada y navega al chat para continuarla.
                                    chatViewModel.selectSession(sessionId)
                                    navController.navigate(ROUTE_CHAT) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenHistory = { showHistoryPanel = true }
                            )
                        }
                    }

                    // 3. TECHNICAL LIBRARY DESTINATION
                    composable(ROUTE_LIBRARY) {
                        MainDrawerLayout(
                            navController = navController,
                            drawerState = drawerState,
                            onLogout = {
                                SessionManager.instance.logout()
                                navController.navigate("login") {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        ) {
                            LibraryScreen(
                                viewModel = libraryViewModel,
                                drawerState = drawerState,
                                onNavigateToUpload = {
                                    documentManagementViewModel.selectDocumentForNewVersion(null)
                                    navController.navigate(ROUTE_UPLOAD_DOC)
                                },
                                onNavigateToChat = {
                                    navController.navigate(ROUTE_CHAT) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onAskAboutDoc = { doc ->
                                    // Preselecciona equipo/componente del documento en los filtros
                                    // del chat y precarga la pregunta (ChatViewModel.prefillFromDocument).
                                    chatViewModel.prefillFromDocument(doc)
                                    // Mismo patrón que la barra inferior/drawer — navegar sin
                                    // popUpTo/launchSingleTop apilaba una instancia duplicada de
                                    // Chat en el back stack y dejaba atrapado al usuario ahí.
                                    navController.navigate(ROUTE_CHAT) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }

                    // 4. CHAT DESTINATION
                    composable(ROUTE_CHAT) {
                        MainDrawerLayout(
                            navController = navController,
                            drawerState = drawerState,
                            onLogout = {
                                SessionManager.instance.logout()
                                navController.navigate("login") {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        ) {
                            SignageChatScreen(
                                viewModel = chatViewModel,
                                onBackClick = { navController.popBackStack() },
                                onOpenHistory = { showHistoryPanel = true }
                            )
                        }
                    }

                    // 4.6. PROFILE DESTINATION
                    composable(ROUTE_PROFILE) {
                        SignageProfileScreen(
                            userProfileViewModel = userProfileViewModel,
                            libraryViewModel = libraryViewModel,
                            onBackClick = { navController.popBackStack() },
                            onLogout = {
                                SessionManager.instance.logout()
                                navController.navigate("login") {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        )
                    }

                    // 5. ADMINISTRATIVE MAINTAINERS DESTINATIONS (MAPS EACH DRAWER LINK NATIVELY)
                    composable(ROUTE_VALIDATIONS) {
                        MainDrawerLayout(navController, drawerState, onLogout = { logoutSession(navController) }) {
                            SignageValidationsListScreen(
                                viewModel = maintainersViewModel,
                                drawerState = drawerState,
                                onOpenReview = { doc ->
                                    maintainersViewModel.selectPendingDocumentForReview(doc)
                                    navController.navigate(ROUTE_VALIDATION_REVIEW)
                                }
                            )
                        }
                    }

                    // 5b. REVISIÓN DE VERSIÓN — pantalla de detalle empujada al back stack
                    // (sin drawer, mismo criterio que ROUTE_PROFILE/ROUTE_CHAT), el documento a
                    // revisar se lee de MaintainersViewModel.selectedPendingDocument en vez de un
                    // argumento de ruta (este proyecto no usa argumentos de navegación en ningún lado).
                    composable(ROUTE_VALIDATION_REVIEW) {
                        val selectedDoc by maintainersViewModel.selectedPendingDocument.collectAsState()
                        val doc = selectedDoc
                        if (doc == null) {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        } else {
                            SignageValidationReviewScreen(
                                doc = doc,
                                viewModel = maintainersViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    // Sin MainDrawerLayout (mismo criterio que ROUTE_PROFILE/ROUTE_VALIDATION_REVIEW):
                    // pantalla de detalle empujada al back stack, con su propio header de solo
                    // volver, no un tab del drawer/footer. El documento objetivo (si es "subir
                    // nueva versión" en vez de "documento nuevo") se lee de
                    // documentManagementViewModel.selectedDocumentForNewVersion.
                    composable(ROUTE_UPLOAD_DOC) {
                        val targetDocument by documentManagementViewModel.selectedDocumentForNewVersion.collectAsState()
                        UploadDocumentScreen(
                            viewModel = libraryViewModel,
                            documentManagementViewModel = documentManagementViewModel,
                            navController = navController,
                            targetDocument = targetDocument
                        )
                    }

                    composable(ROUTE_MANAGE_DOCS) {
                        MainDrawerLayout(navController, drawerState, onLogout = { logoutSession(navController) }) {
                            DocumentManagementScreen(
                                viewModel = documentManagementViewModel,
                                drawerState = drawerState,
                                onCreateDocument = {
                                    documentManagementViewModel.selectDocumentForNewVersion(null)
                                    navController.navigate(ROUTE_UPLOAD_DOC)
                                },
                                onUploadVersion = { doc ->
                                    documentManagementViewModel.selectDocumentForNewVersion(doc)
                                    navController.navigate(ROUTE_UPLOAD_DOC)
                                }
                            )
                        }
                    }

                    composable(ROUTE_EQUIPMENT_MAINT) {
                        MainDrawerLayout(navController, drawerState, onLogout = { logoutSession(navController) }) {
                            MaintainersScreen(viewModel = maintainersViewModel, drawerState = drawerState, initialTab = 0)
                        }
                    }

                    composable(ROUTE_COMPONENTS_MAINT) {
                        MainDrawerLayout(navController, drawerState, onLogout = { logoutSession(navController) }) {
                            MaintainersScreen(viewModel = maintainersViewModel, drawerState = drawerState, initialTab = 1)
                        }
                    }

                    composable(ROUTE_CATEGORIES_MAINT) {
                        MainDrawerLayout(navController, drawerState, onLogout = { logoutSession(navController) }) {
                            MaintainersScreen(viewModel = maintainersViewModel, drawerState = drawerState, initialTab = 2)
                        }
                    }

                    composable(ROUTE_ADMIN) {
                        MainDrawerLayout(navController, drawerState, onLogout = { logoutSession(navController) }) {
                            AdminScreen(viewModel = adminViewModel, drawerState = drawerState)
                        }
                    }
                }
            }
        }

                val chatSessionsList by chatViewModel.sessionsList.collectAsState()
                val chatActiveSessionId by chatViewModel.activeSessionId.collectAsState()
                SignageChatHistoryPanel(
                    visible = showHistoryPanel,
                    sessions = chatSessionsList,
                    activeSessionId = chatActiveSessionId,
                    onSelect = { sessionId ->
                        chatViewModel.selectSession(sessionId)
                        showHistoryPanel = false
                        navController.navigate(ROUTE_CHAT) {
                            popUpTo(ROUTE_DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onDelete = { sessionId -> chatViewModel.deleteSession(sessionId) },
                    onNewSession = {
                        chatViewModel.startNewSession()
                        showHistoryPanel = false
                        navController.navigate(ROUTE_CHAT) {
                            popUpTo(ROUTE_DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onDismiss = { showHistoryPanel = false }
                )
            }
        }
    }
    }

    private fun logoutSession(navController: androidx.navigation.NavController) {
        SessionManager.instance.logout()
        navController.navigate("login") {
            popUpTo(0) { inclusive = true }
        }
    }
}
