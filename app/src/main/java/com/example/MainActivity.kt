package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.CollegeRepository
import com.example.ui.admin.AdminPortalScreen
import com.example.ui.auth.GoogleAuthScreen
import com.example.ui.auth.PortalLoginScreen
import com.example.ui.auth.signOutGoogle
import com.example.ui.staff.StaffPortalScreen
import com.example.ui.student.StudentPortalScreen
import com.example.ui.theme.SmartAttendTheme
import com.example.ui.viewmodel.CollegeViewModel
import com.example.ui.viewmodel.PortalSession
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartAttendTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        GoogleAuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedCollegeWorkspace(
                currentUserId = user.uid,
                googleEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedCollegeWorkspace(
    currentUserId: String,
    googleEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: CollegeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CollegeViewModel(CollegeRepository(db), currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val portalSession by viewModel.portalSession.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { outerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(outerPadding)) {
            when (val state = uiState) {
                is UiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Loading SmartAttend workspace...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is UiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Database Sync Error", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(state.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { viewModel.seedIfNeeded() }) {
                            Text("Retry")
                        }
                    }
                }
                is UiState.Success -> {
                    val data = state.data
                    when (val session = portalSession) {
                        is PortalSession.Unselected -> {
                            PortalLoginScreen(
                                googleEmail = googleEmail,
                                data = data,
                                isBusy = isBusy,
                                onLogin = { role, id, pwd -> viewModel.loginToPortal(role, id, pwd, data) },
                                onResetPassword = { role, id, pwd -> viewModel.resetPortalPassword(role, id, pwd, data) },
                                onSignOutGoogle = {
                                    signOutGoogle(credentialManager, scope)
                                }
                            )
                        }
                        is PortalSession.Admin -> {
                            BackHandler { viewModel.logoutPortal() }
                            AdminPortalScreen(
                                adminUsername = session.username,
                                data = data,
                                viewModel = viewModel,
                                onLogoutPortal = { viewModel.logoutPortal() }
                            )
                        }
                        is PortalSession.Staff -> {
                            BackHandler { viewModel.logoutPortal() }
                            val staffMember = data.staff.firstOrNull { it.staffCode == session.staffId }
                            if (staffMember == null) {
                                viewModel.logoutPortal()
                            } else {
                                StaffPortalScreen(
                                    staff = staffMember,
                                    data = data,
                                    viewModel = viewModel,
                                    onLogoutPortal = { viewModel.logoutPortal() }
                                )
                            }
                        }
                        is PortalSession.StudentUser -> {
                            BackHandler { viewModel.logoutPortal() }
                            val student = data.students.firstOrNull { it.rollNumber == session.rollNumber }
                            if (student == null) {
                                viewModel.logoutPortal()
                            } else {
                                StudentPortalScreen(
                                    student = student,
                                    data = data,
                                    viewModel = viewModel,
                                    onLogoutPortal = { viewModel.logoutPortal() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
