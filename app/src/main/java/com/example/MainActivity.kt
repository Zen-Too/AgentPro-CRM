package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AgentAiAssistant
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutAgent
import com.google.firebase.auth.FirebaseAuth
import com.example.data.ocr.DocumentVaultManager
import com.example.data.ocr.OnDeviceOcrEngine
import com.example.data.reminders.ReminderReceiver
import com.example.data.reminders.ReminderScheduler
import com.example.data.repository.AgentCrmRepository
import com.example.data.repository.Phase2Repository
import com.example.data.repository.Phase3Repository
import com.example.ui.AgentProAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AgentProTheme
import com.example.viewmodel.CrmViewModel
import com.example.viewmodel.Phase2ViewModel
import com.example.viewmodel.Phase3ViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must install App Check before any Firebase service or Compose UI initializes.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        ReminderReceiver.ensureChannel(applicationContext)
        setContent {
            AgentProTheme {
                AgentProRoot()
            }
        }
    }
}

@Composable
private fun AgentProRoot() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser },
        )
    } else {
        key(user.uid) {
            val crmViewModel: CrmViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        CrmViewModel(
                            repository = AgentCrmRepository(db, auth),
                            vaultManager = DocumentVaultManager(app.applicationContext),
                            ocrEngine = OnDeviceOcrEngine(),
                            reminderScheduler = ReminderScheduler(app.applicationContext),
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName ?: "Insurance Advisor",
                            initialEmail = user.email ?: "",
                        )
                    }
                }
            )
            val phase2ViewModel: Phase2ViewModel = viewModel(
                key = "p2_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        Phase2ViewModel(
                            phase2Repo = Phase2Repository(db, auth),
                            crmRepo = AgentCrmRepository(db, auth),
                            reminderScheduler = ReminderScheduler(app.applicationContext),
                            currentUserId = user.uid,
                        )
                    }
                }
            )
            val phase3ViewModel: Phase3ViewModel = viewModel(
                key = "p3_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        Phase3ViewModel(
                            repo = Phase3Repository(db, auth),
                            aiAssistant = AgentAiAssistant(),
                            currentUserId = user.uid,
                        )
                    }
                }
            )
            AgentProAppShell(
                viewModel = crmViewModel,
                phase2ViewModel = phase2ViewModel,
                phase3ViewModel = phase3ViewModel,
                onSignOut = {
                    signOutAgent(
                        credentialManager = credentialManager,
                        scope = scope,
                    )
                },
            )
        }
    }
}
