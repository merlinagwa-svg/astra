package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.astra.core.configureAppCheck
import com.example.astra.navigation.AstraApp
import com.example.astra.ui.auth.AuthScreen
import com.example.ui.theme.AstraTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        val firebaseReady = FirebaseApp.getApps(this).isNotEmpty()

        val startupError: String? = if (!firebaseReady) {
            "This APK was compiled without app/google-services.json, so Google Sign-In, cloud sync, and Gemini cannot initialize yet."
        } else {
            try {
                // Verify Auth instance can initialize cleanly on this device
                Firebase.auth.currentUser
                null
            } catch (e: Exception) {
                "Firebase failed to start on this device: ${e.message ?: e.javaClass.simpleName}"
            }
        }

        enableEdgeToEdge()

        setContent {
            AstraTheme {
                if (startupError != null) {
                    FirebaseConfigMissingScreen(detailMessage = startupError)
                } else {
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
                        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
                    } else {
                        key(user.uid) {
                            AstraApp(
                                userId = user.uid,
                                userName = user.displayName ?: "Operator",
                                userEmail = user.email.orEmpty()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FirebaseConfigMissingScreen(detailMessage: String) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("firebase_config_missing_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = "Firebase configuration missing",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Firebase Config Needed",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = detailMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add app/google-services.json to your GitHub repo (or set the GOOGLE_SERVICES_JSON GitHub Actions secret), then re-run Build Debug APK and install the new APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
