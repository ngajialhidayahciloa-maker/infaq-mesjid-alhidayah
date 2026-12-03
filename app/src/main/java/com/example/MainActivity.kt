package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.BendaharaRepository
import com.example.data.PengurusRepository
import com.example.data.PetugasRepository
import com.example.data.PinPreferencesRepository
import com.example.data.SekretarisRepository
import com.example.data.remote.FirestoreMasjidDataSource
import com.example.data.remote.GoogleAuthManager
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.MasjidWorkspaceRepository
import com.example.data.remote.UserProfile
import com.example.data.remote.WorkspaceGateState
import com.example.data.remote.friendlyFirestoreMessage
import com.example.model.MosqueRole
import com.example.ui.AuthNavigationEvent
import com.example.ui.BendaharaViewModel
import com.example.ui.InfaqAuthViewModel
import com.example.ui.PengurusViewModel
import com.example.ui.PetugasViewModel
import com.example.ui.SekretarisViewModel
import com.example.ui.screens.AuthAndMasjidGateScreen
import com.example.ui.screens.BendaharaWorkspaceScreen
import com.example.ui.screens.PengurusWorkspaceScreen
import com.example.ui.screens.PetugasWorkspaceScreen
import com.example.ui.screens.PinEntryScreen
import com.example.ui.screens.SekretarisWorkspaceScreen
import com.example.ui.screens.UserSelectionScreen
import com.example.ui.theme.AlHidayahTheme
import com.example.util.BkuReportProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

const val ROUTE_USER_SELECTION = "user_selection"
const val ROUTE_PIN_ENTRY = "pin_entry/{roleId}"
const val ROUTE_ROLE_WORKSPACE = "role_workspace/{roleId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pinRepository = PinPreferencesRepository(applicationContext)
        val workspaceRepository = MasjidWorkspaceRepository(applicationContext)

        setContent {
            AlHidayahTheme {
                AlHidayahCloudRoot(
                    pinRepository = pinRepository,
                    workspaceRepository = workspaceRepository
                )
            }
        }
    }
}

@Composable
private fun AlHidayahCloudRoot(
    pinRepository: PinPreferencesRepository,
    workspaceRepository: MasjidWorkspaceRepository
) {
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }
    val appScope = rememberCoroutineScope()
    val firebaseAuth = remember { Firebase.auth }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(firebaseAuth.currentUser) }
    var autoSignInSettled by remember { mutableStateOf(firebaseAuth.currentUser != null) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    var bootstrapNonce by remember { mutableIntStateOf(0) }
    var isBootstrapping by remember { mutableStateOf(false) }
    var bootstrapError by remember { mutableStateOf<String?>(null) }
    var isSwitchingMasjid by remember { mutableStateOf(false) }
    var isMutatingWorkspace by remember { mutableStateOf(false) }
    var workspaceActionError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                autoSignInSettled = true
                authErrorMessage = null
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        GoogleAuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                currentUser = firebaseAuth.currentUser
                autoSignInSettled = true
            },
            onUnauthenticated = {
                autoSignInSettled = true
            },
            scope = appScope
        )
    }

    val activeUid = currentUser?.uid

    LaunchedEffect(activeUid, bootstrapNonce) {
        val user = currentUser
        if (user == null) {
            isBootstrapping = false
            bootstrapError = null
            isSwitchingMasjid = false
            return@LaunchedEffect
        }
        isBootstrapping = true
        bootstrapError = null
        workspaceRepository.ensureUserProfile(user)
            .onFailure { error ->
                bootstrapError = friendlyFirestoreMessage(
                    error,
                    "Gagal menyiapkan profil akun Google."
                )
            }
        isBootstrapping = false
    }

    val userProfileFlow = remember(activeUid, bootstrapNonce) {
        if (activeUid.isNullOrBlank()) {
            flowOf(null)
        } else {
            workspaceRepository.observeUserProfile(activeUid)
                .catch { emit(null) }
        }
    }
    val memberMasjidsFlow = remember(activeUid, bootstrapNonce) {
        if (activeUid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            workspaceRepository.observeMemberMasjids(activeUid)
                .catch { error ->
                    bootstrapError = friendlyFirestoreMessage(
                        error,
                        "Gagal memuat daftar ruang kerja masjid."
                    )
                    emit(emptyList())
                }
        }
    }

    val userProfile: UserProfile? by userProfileFlow.collectAsStateWithLifecycle(initialValue = null)
    val memberMasjids: List<MasjidWorkspace> by memberMasjidsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val displayName = userProfile?.displayName?.ifBlank { null }
        ?: currentUser?.displayName?.ifBlank { null }
        ?: "Pengurus Masjid"
    val email = userProfile?.email?.ifBlank { null }
        ?: currentUser?.email.orEmpty()

    val resolvedActiveMasjid = remember(memberMasjids, userProfile) {
        val preferredId = userProfile?.activeMasjidId
        when {
            !preferredId.isNullOrBlank() ->
                memberMasjids.firstOrNull { it.id == preferredId }
                    ?: if (memberMasjids.size == 1) memberMasjids.first() else null
            memberMasjids.size == 1 -> memberMasjids.first()
            else -> null
        }
    }

    LaunchedEffect(activeUid, resolvedActiveMasjid?.id, userProfile?.activeMasjidId) {
        val uid = activeUid
        val masjidId = resolvedActiveMasjid?.id
        if (!uid.isNullOrBlank() && !masjidId.isNullOrBlank() && userProfile != null && userProfile?.activeMasjidId != masjidId) {
            workspaceRepository.setActiveMasjid(uid, masjidId)
        }
    }

    val gateState: WorkspaceGateState = when {
        !autoSignInSettled -> WorkspaceGateState.Loading
        currentUser == null || activeUid.isNullOrBlank() -> WorkspaceGateState.SignedOut
        isBootstrapping -> WorkspaceGateState.Loading
        bootstrapError != null -> WorkspaceGateState.Error(bootstrapError!!)
        isSwitchingMasjid || resolvedActiveMasjid == null -> WorkspaceGateState.NeedsMasjidSetup(
            userId = activeUid,
            displayName = displayName,
            email = email,
            memberMasjids = memberMasjids
        )
        else -> WorkspaceGateState.Ready(
            userId = activeUid,
            displayName = displayName,
            email = email,
            activeMasjid = resolvedActiveMasjid,
            memberMasjids = memberMasjids
        )
    }

    when (gateState) {
        is WorkspaceGateState.Ready -> {
            androidx.compose.runtime.key(gateState.userId, gateState.activeMasjid.id) {
                val activeMasjidFlow = remember { MutableStateFlow(gateState.activeMasjid) }
                LaunchedEffect(gateState.activeMasjid) {
                    activeMasjidFlow.value = gateState.activeMasjid
                }

                var latestMemberUids by remember { mutableStateOf(gateState.activeMasjid.memberUids) }
                SideEffect {
                    latestMemberUids = gateState.activeMasjid.memberUids
                }

                LaunchedEffect(gateState.activeMasjid.id, gateState.activeMasjid.memberUids) {
                    workspaceRepository.syncMemberUidsAcrossCollections(gateState.activeMasjid)
                }

                val appContext = context.applicationContext
                val dataSource = remember(gateState.userId, gateState.activeMasjid.id) {
                    FirestoreMasjidDataSource(
                        context = appContext,
                        masjidId = gateState.activeMasjid.id,
                        memberUidsProvider = { latestMemberUids }
                    )
                }
                val petugasRepository = remember(dataSource) {
                    PetugasRepository(
                        kkDao = dataSource,
                        infaqEntryDao = dataSource,
                        donaturDao = dataSource,
                        setoranDao = dataSource
                    )
                }
                val sekretarisRepository = remember(dataSource) {
                    SekretarisRepository(
                        infaqEntryDao = dataSource,
                        donaturDao = dataSource,
                        setoranDao = dataSource,
                        pemasukanLainDao = dataSource,
                        pengeluaranDao = dataSource,
                        kkDao = dataSource
                    )
                }
                val bendaharaRepository = remember(dataSource) {
                    BendaharaRepository(
                        infaqEntryDao = dataSource,
                        donaturDao = dataSource,
                        setoranDao = dataSource,
                        pemasukanLainDao = dataSource,
                        pengeluaranDao = dataSource,
                        anggaranPosDao = dataSource
                    )
                }
                val pengurusRepository = remember(dataSource) {
                    PengurusRepository(
                        kkDao = dataSource,
                        infaqEntryDao = dataSource,
                        donaturDao = dataSource,
                        setoranDao = dataSource,
                        pemasukanLainDao = dataSource,
                        pengeluaranDao = dataSource,
                        anggaranPosDao = dataSource
                    )
                }

                AlHidayahApp(
                    readyState = gateState,
                    activeMasjidFlow = activeMasjidFlow,
                    pinRepository = pinRepository,
                    workspaceRepository = workspaceRepository,
                    petugasRepository = petugasRepository,
                    sekretarisRepository = sekretarisRepository,
                    bendaharaRepository = bendaharaRepository,
                    pengurusRepository = pengurusRepository,
                    onSwitchMasjid = {
                        workspaceActionError = null
                        isSwitchingMasjid = true
                    },
                    onSignOutGoogle = {
                        GoogleAuthManager.signOut(credentialManager, appScope) {
                            currentUser = null
                            isSwitchingMasjid = false
                        }
                    }
                )
            }
        }

        else -> {
            AuthAndMasjidGateScreen(
                gateState = gateState,
                isSigningIn = isSigningIn,
                authErrorMessage = authErrorMessage,
                isMutatingWorkspace = isMutatingWorkspace,
                workspaceActionError = workspaceActionError,
                onGoogleSignInClick = {
                    isSigningIn = true
                    authErrorMessage = null
                    GoogleAuthManager.onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isSigningIn = false
                            currentUser = firebaseAuth.currentUser
                        },
                        onAuthError = { message ->
                            isSigningIn = false
                            authErrorMessage = message
                        },
                        scope = appScope,
                        onAuthCancelled = {
                            isSigningIn = false
                        }
                    )
                },
                onRetryBootstrap = {
                    bootstrapNonce++
                },
                onSelectMasjid = { masjid ->
                    val uid = activeUid ?: return@AuthAndMasjidGateScreen
                    appScope.launch {
                        isMutatingWorkspace = true
                        workspaceActionError = null
                        workspaceRepository.setActiveMasjid(uid, masjid.id)
                            .onSuccess {
                                isSwitchingMasjid = false
                            }
                            .onFailure { error ->
                                workspaceActionError = friendlyFirestoreMessage(
                                    error,
                                    "Gagal membuka ruang kerja masjid."
                                )
                            }
                        isMutatingWorkspace = false
                    }
                },
                onCreateMasjid = { name, officer1Name, officer2Name ->
                    appScope.launch {
                        isMutatingWorkspace = true
                        workspaceActionError = null
                        workspaceRepository.createMasjid(
                            name = name,
                            officer1Name = officer1Name,
                            officer2Name = officer2Name
                        ).onSuccess {
                            isSwitchingMasjid = false
                        }.onFailure { error ->
                            workspaceActionError = friendlyFirestoreMessage(
                                error,
                                "Gagal membuat ruang kerja masjid."
                            )
                        }
                        isMutatingWorkspace = false
                    }
                },
                onJoinMasjidByCode = { code ->
                    appScope.launch {
                        isMutatingWorkspace = true
                        workspaceActionError = null
                        workspaceRepository.joinMasjidByCode(code)
                            .onSuccess {
                                isSwitchingMasjid = false
                            }
                            .onFailure { error ->
                                workspaceActionError = friendlyFirestoreMessage(
                                    error,
                                    "Gagal bergabung dengan kode undangan."
                                )
                            }
                        isMutatingWorkspace = false
                    }
                },
                onSignOutClick = {
                    GoogleAuthManager.signOut(credentialManager, appScope) {
                        currentUser = null
                        isSwitchingMasjid = false
                        workspaceActionError = null
                    }
                }
            )
        }
    }
}

@Composable
fun AlHidayahApp(
    readyState: WorkspaceGateState.Ready,
    activeMasjidFlow: MutableStateFlow<MasjidWorkspace>,
    pinRepository: PinPreferencesRepository,
    workspaceRepository: MasjidWorkspaceRepository,
    petugasRepository: PetugasRepository,
    sekretarisRepository: SekretarisRepository,
    bendaharaRepository: BendaharaRepository,
    pengurusRepository: PengurusRepository,
    onSwitchMasjid: () -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val navController = rememberNavController()
    val authViewModel: InfaqAuthViewModel = viewModel(
        key = "${readyState.userId}_${readyState.activeMasjid.id}_auth",
        factory = InfaqAuthViewModel.provideFactory(
            repository = pinRepository,
            workspaceFlow = activeMasjidFlow
        )
    )

    val pinEntryState by authViewModel.pinEntryState.collectAsStateWithLifecycle()
    val reportProfile by pinRepository.observeReportProfile()
        .collectAsStateWithLifecycle(initialValue = BkuReportProfile())
    val appScope = rememberCoroutineScope()

    val vmKeyPrefix = "${readyState.userId}_${readyState.activeMasjid.id}"

    LaunchedEffect(authViewModel) {
        authViewModel.navigationEvents.collect { event ->
            when (event) {
                is AuthNavigationEvent.NavigateToWorkspace -> {
                    navController.navigate("role_workspace/${event.role.id}") {
                        popUpTo(ROUTE_USER_SELECTION) { inclusive = false }
                    }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_USER_SELECTION,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() }
    ) {
        composable(ROUTE_USER_SELECTION) {
            UserSelectionScreen(
                activeMasjid = readyState.activeMasjid,
                accountDisplayName = readyState.displayName,
                accountEmail = readyState.email,
                onRoleSelected = { role ->
                    authViewModel.preparePinEntry(role)
                    navController.navigate("pin_entry/${role.id}")
                },
                onSwitchMasjid = onSwitchMasjid,
                onSignOutGoogle = onSignOutGoogle
            )
        }

        composable(
            route = ROUTE_PIN_ENTRY,
            arguments = listOf(navArgument("roleId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roleId = backStackEntry.arguments?.getString("roleId")
            val role = MosqueRole.fromId(roleId)
            LaunchedEffect(role) {
                if (role != null && pinEntryState.role != role) {
                    authViewModel.preparePinEntry(role)
                }
            }
            PinEntryScreen(
                uiState = pinEntryState,
                onDigitPressed = authViewModel::onDigitPressed,
                onBackspacePressed = authViewModel::onBackspacePressed,
                onClearPressed = authViewModel::onClearPinPressed,
                onBackClick = {
                    authViewModel.onClearPinPressed()
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = ROUTE_ROLE_WORKSPACE,
            arguments = listOf(navArgument("roleId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roleId = backStackEntry.arguments?.getString("roleId")
            val role = MosqueRole.fromId(roleId) ?: MosqueRole.SEKRETARIS

            when (role) {
                MosqueRole.PETUGAS -> {
                    val petugasViewModel: PetugasViewModel = viewModel(
                        key = "${vmKeyPrefix}_petugas",
                        factory = PetugasViewModel.provideFactory(
                            repository = petugasRepository,
                            pinPreferencesRepository = pinRepository,
                            workspaceRepository = workspaceRepository,
                            masjidId = readyState.activeMasjid.id,
                            workspaceFlow = activeMasjidFlow
                        )
                    )
                    PetugasWorkspaceScreen(
                        petugasViewModel = petugasViewModel,
                        onLogout = {
                            navController.popBackStack(ROUTE_USER_SELECTION, inclusive = false)
                        }
                    )
                }

                MosqueRole.SEKRETARIS -> {
                    val sekretarisViewModel: SekretarisViewModel = viewModel(
                        key = "${vmKeyPrefix}_sekretaris",
                        factory = SekretarisViewModel.provideFactory(
                            repository = sekretarisRepository,
                            workspaceRepository = workspaceRepository,
                            masjidId = readyState.activeMasjid.id,
                            workspaceFlow = activeMasjidFlow
                        )
                    )
                    SekretarisWorkspaceScreen(
                        sekretarisViewModel = sekretarisViewModel,
                        reportProfile = reportProfile,
                        onSaveReportProfile = { updatedProfile ->
                            appScope.launch {
                                pinRepository.updateReportProfile(updatedProfile)
                                sekretarisViewModel.showProfileSavedMessage()
                            }
                        },
                        onLogout = {
                            navController.popBackStack(ROUTE_USER_SELECTION, inclusive = false)
                        }
                    )
                }

                MosqueRole.BENDAHARA -> {
                    val bendaharaViewModel: BendaharaViewModel = viewModel(
                        key = "${vmKeyPrefix}_bendahara",
                        factory = BendaharaViewModel.provideFactory(
                            repository = bendaharaRepository,
                            workspaceFlow = activeMasjidFlow
                        )
                    )
                    BendaharaWorkspaceScreen(
                        bendaharaViewModel = bendaharaViewModel,
                        onLogout = {
                            navController.popBackStack(ROUTE_USER_SELECTION, inclusive = false)
                        }
                    )
                }

                MosqueRole.PENGURUS -> {
                    val pengurusViewModel: PengurusViewModel = viewModel(
                        key = "${vmKeyPrefix}_pengurus",
                        factory = PengurusViewModel.provideFactory(
                            repository = pengurusRepository,
                            pinRepository = pinRepository,
                            workspaceFlow = activeMasjidFlow
                        )
                    )
                    PengurusWorkspaceScreen(
                        pengurusViewModel = pengurusViewModel,
                        onLogout = {
                            navController.popBackStack(ROUTE_USER_SELECTION, inclusive = false)
                        }
                    )
                }
            }
        }
    }
}
