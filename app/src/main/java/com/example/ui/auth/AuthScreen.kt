package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.model.formatDisplayNameFromEmail
import com.example.ui.theme.SynapseBorder
import com.example.ui.theme.SynapseCardSurface
import com.example.ui.theme.SynapseCoralSos
import com.example.ui.theme.SynapseCyan
import com.example.ui.theme.SynapseElevatedSurface
import com.example.ui.theme.SynapseEmerald
import com.example.ui.theme.SynapseObsidian
import com.example.ui.theme.SynapseTextMuted
import com.example.ui.theme.SynapseTextSecondary
import com.example.ui.theme.isSynapseDarkMode
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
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
        val displayName = rawName.ifBlank { formatDisplayNameFromEmail(email) }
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
            val finalName = googleDisplayName.takeIf { it != "Estudiante FESC" }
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

suspend fun attemptSilentAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onSessionEstablished: (CampusSession) -> Unit
) {
    val clientId = resolveWebClientId(context)
    if (clientId.isBlank()) return
    val activityContext = context.findActivity() ?: return
    try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(activityContext, request)
        val credential = result.credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            handleGoogleCredentialResult(context, credential.data, onSessionEstablished)
        }
    } catch (e: Exception) {
        Log.d("Auth", "Silent auto sign-in not available: ${e.javaClass.simpleName}")
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onSessionEstablished: (CampusSession) -> Unit,
    onRequireInstitutionalFallback: (String) -> Unit,
    onCancelled: () -> Unit,
    scope: CoroutineScope
) {
    val clientId = resolveWebClientId(context)
    if (clientId.isBlank()) {
        onRequireInstitutionalFallback("Ingresa tu correo institucional @fesc.edu.co para vincular tu perfil en este dispositivo.")
        return
    }

    val activityContext = context.findActivity() ?: context
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    scope.launch {
        try {
            val result = try {
                credentialManager.getCredential(activityContext, primaryRequest)
            } catch (cancelEx: GetCredentialCancellationException) {
                Log.w("Auth", "User cancelled Google Sign-In sheet", cancelEx)
                onCancelled()
                return@launch
            } catch (primaryError: Exception) {
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed, trying GetGoogleIdOption", primaryError)
                val fallbackGoogleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackGoogleIdOption)
                    .build()
                credentialManager.getCredential(activityContext, fallbackRequest)
            }

            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                handleGoogleCredentialResult(context, credential.data, onSessionEstablished)
            } else {
                onRequireInstitutionalFallback("Confirma tu correo institucional @fesc.edu.co para cargar tu perfil académico.")
            }
        } catch (cancelEx: GetCredentialCancellationException) {
            Log.w("Auth", "User cancelled Google Sign-In", cancelEx)
            onCancelled()
        } catch (e: Exception) {
            Log.w(
                "Auth",
                "Google CredentialManager token exchange failed on this build (${e.javaClass.simpleName}: ${e.message}). Showing institutional profile setup.",
                e
            )
            onRequireInstitutionalFallback(
                "Completa tu correo institucional (@fesc.edu.co) y tu nombre por única vez para mantener tu sesión e historial guardados en este dispositivo."
            )
        }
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
    var showInstitutionalForm by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var institutionalEmail by remember { mutableStateOf("") }
    var institutionalName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val existingSaved = SessionPrefs.loadSession(context)
        if (existingSaved != null) {
            onSessionEstablished(existingSaved)
            return@LaunchedEffect
        }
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
        attemptSilentAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onSessionEstablished = onSessionEstablished
        )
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

                Spacer(modifier = Modifier.height(22.dp))

                if (infoMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        color = SynapseElevatedSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SynapseCyan.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = infoMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        infoMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onSessionEstablished = { session ->
                                isLoading = false
                                onSessionEstablished(session)
                            },
                            onRequireInstitutionalFallback = { msg ->
                                isLoading = false
                                showInstitutionalForm = true
                                infoMessage = msg
                            },
                            onCancelled = {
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
                            text = "Continuar con Google (@fesc.edu.co)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!showInstitutionalForm) {
                    OutlinedButton(
                        onClick = { showInstitutionalForm = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SynapseBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("toggle_institutional_email_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = SynapseCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ingresar con correo @fesc.edu.co",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                AnimatedVisibility(visible = showInstitutionalForm) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = institutionalEmail,
                            onValueChange = { newEmail ->
                                institutionalEmail = newEmail
                                if (institutionalName.isBlank() ||
                                    institutionalName == formatDisplayNameFromEmail(institutionalEmail.dropLast(1), "")
                                ) {
                                    val suggested = formatDisplayNameFromEmail(newEmail, "")
                                    if (suggested.isNotBlank()) {
                                        institutionalName = suggested
                                    }
                                }
                            },
                            label = { Text("Correo institucional FESC") },
                            placeholder = { Text("usuario@fesc.edu.co") },
                            leadingIcon = {
                                Icon(Icons.Default.Email, contentDescription = null, tint = SynapseCyan)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("institutional_email_input")
                        )

                        OutlinedTextField(
                            value = institutionalName,
                            onValueChange = { institutionalName = it },
                            label = { Text("Tu nombre y apellido") },
                            placeholder = { Text("Ej: Camila Vargas") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = SynapseCyan)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("institutional_name_input")
                        )

                        Button(
                            onClick = {
                                val cleanEmail = institutionalEmail.trim().ifBlank { "estudiante@fesc.edu.co" }
                                val cleanName = institutionalName.trim()
                                    .ifBlank { formatDisplayNameFromEmail(cleanEmail) }
                                val session = CampusSession(
                                    userId = buildDeterministicUserIdFromEmail(cleanEmail),
                                    displayName = cleanName,
                                    email = cleanEmail,
                                    photoUrl = "",
                                    isFirebaseAuthenticated = false
                                )
                                SessionPrefs.saveSession(context, session)
                                onSessionEstablished(session)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SynapseEmerald,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("confirm_institutional_login_button")
                        ) {
                            Text(
                                text = "Iniciar Sesión Institucional",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Tu sesión, perfil, mesas y alertas SOS permanecerán guardadas automáticamente en tu dispositivo.",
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
