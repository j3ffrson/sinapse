package com.example.ui.auth

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.R
import com.example.data.model.formatDisplayNameFromEmail
import com.example.data.model.isRawEmailDerivedPlaceholderName
import com.example.ui.theme.SynapseBorder
import com.example.ui.theme.SynapseCardSurface
import com.example.ui.theme.SynapseCyan
import com.example.ui.theme.SynapseElevatedSurface
import com.example.ui.theme.SynapseObsidian
import com.example.ui.theme.SynapseTextMuted
import com.example.ui.theme.SynapseTextSecondary
import com.example.ui.theme.isSynapseDarkMode
import com.google.android.gms.common.AccountPicker
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CampusSession(
    val userId: String,
    val displayName: String,
    val email: String,
    val photoUrl: String,
    val isFirebaseAuthenticated: Boolean
)

object SessionPrefs {
    private const val PREFS_NAME = "fesc_synapse_auth_session_v1"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_EMAIL = "email"
    private const val KEY_PHOTO_URL = "photo_url"
    private const val KEY_IS_FIREBASE_AUTH = "is_firebase_auth"

    fun saveSession(context: Context, session: CampusSession) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_PHOTO_URL, session.photoUrl)
            .putBoolean(KEY_IS_FIREBASE_AUTH, session.isFirebaseAuthenticated)
            .apply()
    }

    fun updateDisplayName(context: Context, newDisplayName: String) {
        val clean = newDisplayName.trim()
        if (clean.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISPLAY_NAME, clean)
            .apply()
    }

    fun loadSession(context: Context): CampusSession? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_IS_LOGGED_IN, false)) return null
        val uid = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val email = prefs.getString(KEY_EMAIL, "").orEmpty()
        val rawName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()
        val displayName = if (rawName.isNotBlank() && !rawName.startsWith("Est ", ignoreCase = true)) {
            rawName
        } else {
            formatDisplayNameFromEmail(email)
        }
        val photoUrl = prefs.getString(KEY_PHOTO_URL, "").orEmpty()
        val isFirebase = prefs.getBoolean(KEY_IS_FIREBASE_AUTH, false)
        return CampusSession(
            userId = uid,
            displayName = displayName,
            email = email,
            photoUrl = photoUrl,
            isFirebaseAuthenticated = isFirebase
        )
    }

    fun clearSession(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

fun safeFirebaseAuth(context: Context? = null): FirebaseAuth? = runCatching {
    if (context != null && FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
    }
    FirebaseAuth.getInstance()
}.getOrNull()

private fun resolveWebClientId(context: Context): String =
    runCatching { context.getString(R.string.default_web_client_id) }.getOrNull().orEmpty()

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun buildDeterministicUserIdFromEmail(email: String): String {
    val normalized = email.trim().lowercase().replace(Regex("[^a-z0-9]"), "_").take(64)
    return if (normalized.isNotBlank()) "fesc_$normalized" else "fesc_campus_student"
}

private suspend fun handleGoogleCredentialResult(
    context: Context,
    credentialData: android.os.Bundle,
    onSessionEstablished: (CampusSession) -> Unit
) {
    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credentialData)
    val googleIdToken = googleIdTokenCredential.idToken
    val rawEmail = googleIdTokenCredential.id.trim()
    val googlePhotoUrl = googleIdTokenCredential.profilePictureUri?.toString().orEmpty()
    val googleDisplayName = googleIdTokenCredential.displayName
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: formatDisplayNameFromEmail(rawEmail)

    val auth = safeFirebaseAuth(context)
    if (auth != null) {
        try {
            val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
            auth.signInWithCredential(authCredential).await()
            val fbUser = auth.currentUser
            val finalEmail = fbUser?.email?.takeIf { it.isNotBlank() } ?: rawEmail
            val finalName = googleDisplayName.takeIf { !isRawEmailDerivedPlaceholderName(it) }
                ?: fbUser?.displayName?.takeIf { it.isNotBlank() }
                ?: formatDisplayNameFromEmail(finalEmail)
            val finalPhoto = googlePhotoUrl.ifBlank { fbUser?.photoUrl?.toString().orEmpty() }
            val finalUid = fbUser?.uid ?: buildDeterministicUserIdFromEmail(finalEmail)
            val session = CampusSession(
                userId = finalUid,
                displayName = finalName,
                email = finalEmail,
                photoUrl = finalPhoto,
                isFirebaseAuthenticated = fbUser != null
            )
            SessionPrefs.saveSession(context, session)
            onSessionEstablished(session)
        } catch (firebaseEx: Exception) {
            Log.w("Auth", "Firebase signInWithCredential fallback to persistent local session", firebaseEx)
            val session = CampusSession(
                userId = buildDeterministicUserIdFromEmail(rawEmail),
                displayName = googleDisplayName,
                email = rawEmail,
                photoUrl = googlePhotoUrl,
                isFirebaseAuthenticated = false
            )
            SessionPrefs.saveSession(context, session)
            onSessionEstablished(session)
        }
    } else {
        val session = CampusSession(
            userId = buildDeterministicUserIdFromEmail(rawEmail),
            displayName = googleDisplayName,
            email = rawEmail,
            photoUrl = googlePhotoUrl,
            isFirebaseAuthenticated = false
        )
        SessionPrefs.saveSession(context, session)
        onSessionEstablished(session)
    }
}

/**
 * Performs a real Firebase OAuth2 Web Sign-In with Google (`OAuthProvider("google.com")`).
 * Unlike CredentialManager, this uses Firebase's Web OAuth client directly in a single step
 * (no Android SHA-1 certificate mismatch on local Android Studio builds) AND returns the user's
 * full `FirebaseUser.displayName` ("Jefferson Chaustre"), `email` ("est_jr_chaustre@fesc.edu.co"),
 * and `photoUrl` (Google profile picture)!
 */
private suspend fun tryFirebaseWebOAuthSignIn(
    context: Context,
    loginHintEmail: String? = null,
    onSessionEstablished: (CampusSession) -> Unit
): Boolean {
    val activity = context.findActivity() ?: return false
    val auth = safeFirebaseAuth(context) ?: return false
    return try {
        val provider = OAuthProvider.newBuilder("google.com").apply {
            if (!loginHintEmail.isNullOrBlank()) {
                addCustomParameter("login_hint", loginHintEmail)
            } else {
                addCustomParameter("prompt", "select_account")
            }
            scopes = listOf("email", "profile")
        }.build()

        val pendingTask = auth.pendingAuthResult
        val authResult = if (pendingTask != null) {
            pendingTask.await()
        } else {
            auth.startActivityForSignInWithProvider(activity, provider).await()
        }

        val fbUser = authResult.user ?: auth.currentUser ?: return false
        val profileInfo = authResult.additionalUserInfo?.profile
        val rawNameFromProfile = (profileInfo?.get("name") as? String)?.trim()
        val rawPictureFromProfile = (profileInfo?.get("picture") as? String)?.trim()
        val rawEmailFromProfile = (profileInfo?.get("email") as? String)?.trim()

        val email = fbUser.email?.takeIf { it.isNotBlank() }
            ?: rawEmailFromProfile?.takeIf { it.isNotBlank() }
            ?: loginHintEmail.orEmpty()
        val displayName = fbUser.displayName?.takeIf { it.isNotBlank() }
            ?: rawNameFromProfile?.takeIf { it.isNotBlank() }
            ?: formatDisplayNameFromEmail(email)
        val photoUrl = fbUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
            ?: rawPictureFromProfile.orEmpty()

        val session = CampusSession(
            userId = fbUser.uid,
            displayName = displayName,
            email = email,
            photoUrl = photoUrl,
            isFirebaseAuthenticated = true
        )
        SessionPrefs.saveSession(context, session)
        onSessionEstablished(session)
        true
    } catch (e: Exception) {
        Log.w("Auth", "Firebase OAuthProvider web flow did not complete: ${e.javaClass.simpleName}: ${e.message}", e)
        false
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onSessionEstablished: (CampusSession) -> Unit,
    onLaunchSystemGoogleAccountPicker: () -> Unit,
    onFinished: () -> Unit,
    scope: CoroutineScope
) {
    val clientId = resolveWebClientId(context)
    val activityContext = context.findActivity() ?: context

    scope.launch {
        // 1. First attempt: Jetpack CredentialManager (Single-tap native sheet when SHA-1 matches, e.g. AI Studio Preview & signed APK)
        if (clientId.isNotBlank()) {
            try {
                val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                val primaryRequest = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

                val result = try {
                    credentialManager.getCredential(activityContext, primaryRequest)
                } catch (primaryError: Exception) {
                    val msg = primaryError.message.orEmpty()
                    // Only retry with GetGoogleIdOption if it wasn't a 28444 developer console SHA-1 rejection
                    if (!msg.contains("28444") && !msg.contains("Developer console", ignoreCase = true)) {
                        val fallbackGoogleIdOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(clientId)
                            .setAutoSelectEnabled(false)
                            .build()
                        val fallbackRequest = GetCredentialRequest.Builder()
                            .addCredentialOption(fallbackGoogleIdOption)
                            .build()
                        credentialManager.getCredential(activityContext, fallbackRequest)
                    } else {
                        throw primaryError
                    }
                }

                val credential = result.credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    handleGoogleCredentialResult(context, credential.data, onSessionEstablished)
                    onFinished()
                    return@launch
                }
            } catch (e: Exception) {
                Log.w(
                    "Auth",
                    "CredentialManager did not return ID token (${e.javaClass.simpleName}: ${e.message}). Using Firebase OAuthProvider.",
                    e
                )
            }
        }

        // 2. Second attempt: Firebase OAuthProvider("google.com") Web OAuth2 flow.
        // Works on any local debug device regardless of local SHA-1 AND retrieves full Google Name + Photo + Email!
        val webOAuthSucceeded = tryFirebaseWebOAuthSignIn(
            context = context,
            onSessionEstablished = onSessionEstablished
        )
        if (webOAuthSucceeded) {
            onFinished()
            return@launch
        }

        // 3. Last resort fallback if browser/CustomTabs is disabled on the device: system AccountPicker
        onLaunchSystemGoogleAccountPicker()
    }
}

fun signOut(
    context: Context,
    credentialManager: CredentialManager,
    onSignOutComplete: () -> Unit,
    scope: CoroutineScope
) {
    SessionPrefs.clearSession(context)
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.e("Auth", "Failed to clear credential state", e)
            } finally {
                safeFirebaseAuth(context)?.signOut()
            }
        }
        onSignOutComplete()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onSessionEstablished: (CampusSession) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    val googleAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pickedAccountEmail = result.data
            ?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            ?.trim()
            .orEmpty()

        if (result.resultCode == Activity.RESULT_OK && pickedAccountEmail.isNotBlank()) {
            // Try exchanging via Firebase OAuth with login_hint first to get real displayName & photoUrl,
            // or establish session with cleaned display name if offline/unavailable
            coroutineScope.launch {
                val upgradedViaOAuth = tryFirebaseWebOAuthSignIn(
                    context = context,
                    loginHintEmail = pickedAccountEmail,
                    onSessionEstablished = onSessionEstablished
                )
                isLoading = false
                if (!upgradedViaOAuth) {
                    val derivedName = formatDisplayNameFromEmail(pickedAccountEmail)
                    val session = CampusSession(
                        userId = buildDeterministicUserIdFromEmail(pickedAccountEmail),
                        displayName = derivedName,
                        email = pickedAccountEmail,
                        photoUrl = "",
                        isFirebaseAuthenticated = false
                    )
                    SessionPrefs.saveSession(context, session)
                    onSessionEstablished(session)
                }
            }
        } else {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        val fbUser = safeFirebaseAuth(context)?.currentUser
        if (fbUser != null) {
            val email = fbUser.email.orEmpty()
            val name = fbUser.displayName?.takeIf { it.isNotBlank() }
                ?: formatDisplayNameFromEmail(email)
            val session = CampusSession(
                userId = fbUser.uid,
                displayName = name,
                email = email,
                photoUrl = fbUser.photoUrl?.toString().orEmpty(),
                isFirebaseAuthenticated = true
            )
            SessionPrefs.saveSession(context, session)
            onSessionEstablished(session)
            return@LaunchedEffect
        }
        val existingSaved = SessionPrefs.loadSession(context)
        if (existingSaved != null) {
            onSessionEstablished(existingSaved)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SynapseObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Light / Dark Mode Toggle Pill in Top-Right
        Surface(
            onClick = { isSynapseDarkMode = !isSynapseDarkMode },
            color = SynapseCardSurface,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("auth_theme_toggle_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isSynapseDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = "Cambiar tema claro u oscuro",
                    tint = SynapseCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isSynapseDarkMode) "Modo Claro" else "Modo Oscuro",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // High-Contrast Minimalist Card Container
        Card(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
            border = BorderStroke(1.dp, SynapseBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Minimalist Institutional Emblem
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(SynapseCyan.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        tint = SynapseCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "FESC • COMUNIDAD DE ESTUDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = SynapseCyan,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "FESC Synapse",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Conéctate en tiempo real con compañeros que estudian tus mismas materias en el campus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SynapseTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Lightweight Minimalist Feature Pills
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MinimalFeaturePill(
                        icon = Icons.Default.LocationOn,
                        label = "Mapa del Campus"
                    )
                    MinimalFeaturePill(
                        icon = Icons.Default.Groups,
                        label = "Mesas en Vivo"
                    )
                    MinimalFeaturePill(
                        icon = Icons.Default.Bolt,
                        label = "Alertas SOS"
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onSessionEstablished = { session ->
                                isLoading = false
                                onSessionEstablished(session)
                            },
                            onLaunchSystemGoogleAccountPicker = {
                                runCatching {
                                    val pickerIntent = AccountPicker.newChooseAccountIntent(
                                        AccountPicker.AccountChooserOptions.Builder()
                                            .setAllowableAccountsTypes(listOf("com.google"))
                                            .setAlwaysShowAccountPicker(true)
                                            .build()
                                    )
                                    googleAccountPickerLauncher.launch(pickerIntent)
                                }.onFailure {
                                    isLoading = false
                                }
                            },
                            onFinished = {
                                isLoading = false
                            },
                            scope = coroutineScope
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SynapseCyan,
                        contentColor = Color.White
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Continuar con Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Inicia sesión con tu cuenta institucional (@fesc.edu.co) o personal de Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SynapseTextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun MinimalFeaturePill(
    icon: ImageVector,
    label: String
) {
    Surface(
        color = SynapseElevatedSurface,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, SynapseBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SynapseCyan,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
