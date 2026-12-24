package com.brainguard.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.R
import com.brainguard.app.data.ApiResult
import com.brainguard.app.data.AuthSession
import com.brainguard.app.data.BattleOutcome
import com.brainguard.app.data.BrainMood
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.FriendCardData
import com.brainguard.app.data.FriendsDashboard
import com.brainguard.app.data.FriendsRules
import com.brainguard.app.data.FriendsSyncWorker
import com.brainguard.app.data.PendingRequestData
import com.brainguard.app.ui.components.BrainMascot
import com.brainguard.app.ui.components.ConnectedToggleGroup
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.DarkCard
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.FlameGlyph
import com.brainguard.app.ui.components.SectionHeading
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.mascotDrawableForMood
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class AuthMode(val label: String) {
    REGISTER("Create account"),
    LOGIN("Sign in")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FriendsScreen(
    app: BrainGuardApp,
    todayReels: Int,
    dailyLimit: Int,
    currentStreak: Int,
    allDays: List<DailyStatEntity>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()

    val session by app.authStore.sessionFlow.collectAsState()
    val lastSyncedAt by app.authStore.lastSyncedAtFlow.collectAsState()
    val cachedDashboard by app.authStore.cachedDashboardFlow.collectAsState()

    val isConfigured = app.friendsClient.isConfigured
    var isLoading by remember { mutableStateOf(false) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerIsError by remember { mutableStateOf(false) }

    var recoveryKeyToShow by remember { mutableStateOf<String?>(null) }
    var showResetSheet by remember { mutableStateOf(false) }
    var selectedFriend by remember { mutableStateOf<FriendCardData?>(null) }
    var showDisplayNameDialog by remember { mutableStateOf(false) }
    var deleteConfirmArmed by remember { mutableStateOf(false) }

    fun showStatus(msg: String, isError: Boolean = false) {
        bannerMessage = msg
        bannerIsError = isError
    }

    fun refreshAll(pushFirst: Boolean = true) {
        val currentSession = app.authStore.getSession() ?: return
        if (!isConfigured) {
            showStatus("Add SUPABASE_URL & SUPABASE_ANON_KEY to enable syncing.", isError = true)
            return
        }
        scope.launch {
            isLoading = true
            if (pushFirst) {
                FriendsSyncWorker.triggerImmediate(context)
            }
            when (val res = app.friendsClient.fetchDashboard(todayReels)) {
                is ApiResult.Success -> {
                    if (bannerIsError) bannerMessage = null
                }
                is ApiResult.Error -> {
                    showStatus(res.message, isError = true)
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(session?.userId, isConfigured) {
        if (session != null && isConfigured) {
            refreshAll(pushFirst = false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        // Soft warm ambient glow matching TodayScreen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            BrainColors.AmbientGlowSoft,
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Friends",
                    color = scheme.onSurface,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )

                if (session != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(BrainColors.SurfaceElevated)
                            .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isLoading) "Syncing…" else FriendsRules.formatRelativeSync(lastSyncedAt),
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        enabled = !isLoading,
                        onClick = {
                            performCrispHaptic(context)
                            refreshAll(pushFirst = true)
                        }
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = scheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh friends",
                                tint = scheme.primary
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(BrainColors.HealthyGreen.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "No email needed",
                            color = BrainColors.HealthyGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isConfigured) {
                Spacer(Modifier.height(12.dp))
                DarkCard(containerColor = Color(0xFF2A1C10)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = BrainColors.WarningOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Backend not linked yet. Local reel tracking works normally — add your free Supabase URL & anon key (see supabase/README.md) to activate Friends.",
                            color = BrainColors.CreamTop,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            bannerMessage?.let { msg ->
                Spacer(Modifier.height(12.dp))
                val bg = if (bannerIsError) BrainColors.AlertRed.copy(alpha = 0.16f) else BrainColors.HealthyGreen.copy(alpha = 0.15f)
                val fg = if (bannerIsError) BrainColors.AlertRed else BrainColors.HealthyGreen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = msg,
                        color = fg,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            performCrispHaptic(context)
                            bannerMessage = null
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = fg, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = session,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "friendsAuthState"
            ) { activeSession ->
                if (activeSession == null) {
                    SignedOutAuthContent(
                        app = app,
                        isConfigured = isConfigured,
                        onRegistered = { recoveryKey ->
                            recoveryKeyToShow = recoveryKey
                            FriendsSyncWorker.schedulePeriodic(context)
                            FriendsSyncWorker.triggerImmediate(context)
                            showStatus("Welcome to Monk Friends! Save your recovery key.")
                        },
                        onSignedIn = {
                            FriendsSyncWorker.schedulePeriodic(context)
                            FriendsSyncWorker.triggerImmediate(context)
                            showStatus("Signed in! Syncing your circle…")
                            refreshAll(pushFirst = false)
                        },
                        onError = { showStatus(it, isError = true) },
                        onOpenForgotPassword = { showResetSheet = true }
                    )
                } else {
                    SignedInFriendsContent(
                        session = activeSession,
                        dashboard = cachedDashboard,
                        todayReels = todayReels,
                        dailyLimit = dailyLimit,
                        currentStreak = currentStreak,
                        deleteConfirmArmed = deleteConfirmArmed,
                        onCopyCode = { code ->
                            copyToClipboard(context, "Monk Friend Code", FriendsRules.formatFriendCode(code))
                            showStatus("Copied friend code ${FriendsRules.formatFriendCode(code)}")
                        },
                        onShareCode = { code ->
                            val formatted = FriendsRules.formatFriendCode(code)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Join me on Monk App and let's see who scrolls fewer reels! Add my friend code: $formatted"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share friend code"))
                        },
                        onRotateCode = {
                            scope.launch {
                                isLoading = true
                                when (val res = app.friendsClient.rotateFriendCode()) {
                                    is ApiResult.Success -> showStatus("New code: ${FriendsRules.formatFriendCode(res.data)}")
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                                isLoading = false
                            }
                        },
                        onAddFriendByCode = { code, clearInput ->
                            scope.launch {
                                isLoading = true
                                when (val res = app.friendsClient.inviteByCode(code)) {
                                    is ApiResult.Success -> {
                                        clearInput()
                                        showStatus(res.data.message)
                                        refreshAll(pushFirst = false)
                                    }
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                                isLoading = false
                            }
                        },
                        onFriendAction = { targetId, action, feedback ->
                            scope.launch {
                                isLoading = true
                                when (val res = app.friendsClient.friendAction(targetId, action)) {
                                    is ApiResult.Success -> {
                                        showStatus(feedback)
                                        refreshAll(pushFirst = false)
                                    }
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                                isLoading = false
                            }
                        },
                        onOpenFriendDetail = { selectedFriend = it },
                        onEditDisplayName = { showDisplayNameDialog = true },
                        onToggleAutoAccept = { enabled ->
                            scope.launch {
                                when (val res = app.friendsClient.updatePrivacySettings(autoAcceptFriends = enabled)) {
                                    is ApiResult.Success -> showStatus(
                                        if (enabled) "Valid codes now connect instantly." else "New friend codes now need approval."
                                    )
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                            }
                        },
                        onToggleShareBreakdown = { enabled ->
                            scope.launch {
                                when (val res = app.friendsClient.updatePrivacySettings(sharePlatformBreakdown = enabled)) {
                                    is ApiResult.Success -> {
                                        FriendsSyncWorker.triggerImmediate(context)
                                        showStatus(
                                            if (enabled) "Friends can now view IG/YT breakdowns." else "Platform breakdown hidden from friends."
                                        )
                                    }
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                            }
                        },
                        onSignOut = {
                            FriendsSyncWorker.cancel(context)
                            app.authStore.clearSession()
                            deleteConfirmArmed = false
                            showStatus("Signed out. All local stats remain on your device.")
                        },
                        onDeleteAccount = {
                            if (!deleteConfirmArmed) {
                                deleteConfirmArmed = true
                            } else {
                                scope.launch {
                                    isLoading = true
                                    when (val res = app.friendsClient.deleteAccount()) {
                                        is ApiResult.Success -> {
                                            FriendsSyncWorker.cancel(context)
                                            deleteConfirmArmed = false
                                            showStatus("Cloud account deleted. Local stats are kept.")
                                        }
                                        is ApiResult.Error -> showStatus(res.message, isError = true)
                                    }
                                    isLoading = false
                                }
                            }
                        }
                    )
                }
            }

            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(104.dp)
            )
        }
    }

    // One-time recovery key dialog
    recoveryKeyToShow?.let { key ->
        RecoveryKeyDialog(
            recoveryKey = key,
            onCopy = {
                performCrispHaptic(context)
                copyToClipboard(context, "Monk Recovery Key", key)
            },
            onDismiss = { recoveryKeyToShow = null }
        )
    }

    // Forgot password / reset with recovery key
    if (showResetSheet) {
        ResetPasswordSheet(
            app = app,
            onDismiss = { showResetSheet = false },
            onResetSuccess = { message, newKey ->
                showResetSheet = false
                recoveryKeyToShow = newKey
                showStatus(message)
            },
            onError = { showStatus(it, isError = true) }
        )
    }

    // Edit display name dialog
    if (showDisplayNameDialog && session != null) {
        var nameInput by remember { mutableStateOf(session!!.profile.displayName) }
        AlertDialog(
            onDismissRequest = { showDisplayNameDialog = false },
            containerColor = BrainColors.SurfaceElevated,
            title = { Text("Display name", color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(28) },
                    label = { Text("Shown to friends") },
                    singleLine = true,
                    colors = monkFieldColors()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        performCrispHaptic(context)
                        val trimmed = nameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            scope.launch {
                                when (val res = app.friendsClient.updatePrivacySettings(displayName = trimmed)) {
                                    is ApiResult.Success -> showStatus("Display name updated.")
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                            }
                        }
                        showDisplayNameDialog = false
                    }
                ) {
                    Text("Save", color = scheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    performCrispHaptic(context)
                    showDisplayNameDialog = false
                }) {
                    Text("Cancel", color = scheme.onSurfaceVariant)
                }
            }
        )
    }

    // Friend 7-day battle comparison sheet
    selectedFriend?.let { friend ->
        FriendDetailSheet(
            friend = friend,
            myTodayReels = todayReels,
            myDailyLimit = dailyLimit,
            allDays = allDays,
            onDismiss = { selectedFriend = null },
            onRemove = {
                val id = friend.profile.id
                val name = friend.profile.username
                selectedFriend = null
                scope.launch {
                    when (val res = app.friendsClient.friendAction(id, "remove")) {
                        is ApiResult.Success -> {
                            showStatus("Removed @$name")
                            refreshAll(pushFirst = false)
                        }
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            },
            onBlock = {
                val id = friend.profile.id
                val name = friend.profile.username
                selectedFriend = null
                scope.launch {
                    when (val res = app.friendsClient.friendAction(id, "block")) {
                        is ApiResult.Success -> {
                            showStatus("Blocked @$name")
                            refreshAll(pushFirst = false)
                        }
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            }
        )
    }
}

@Composable
private fun SignedOutAuthContent(
    app: BrainGuardApp,
    isConfigured: Boolean,
    onRegistered: (String) -> Unit,
    onSignedIn: () -> Unit,
    onError: (String) -> Unit,
    onOpenForgotPassword: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var mode by remember { mutableStateOf(AuthMode.REGISTER) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var localHint by remember { mutableStateOf<String?>(null) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BrainMascot(
            drawableRes = R.drawable.brain_healthy,
            size = 148.dp,
            showSparkles = true
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Scroll less, together",
            color = scheme.onSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "No email, phone, or Google login. Just a unique username and a strong password — local tracking stays yours either way.",
            color = scheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(Modifier.height(18.dp))

        ConnectedToggleGroup(
            options = AuthMode.entries,
            selected = mode,
            labelOf = { it.label },
            onSelect = {
                mode = it
                localHint = null
            }
        )

        Spacer(Modifier.height(16.dp))

        DarkCard {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { raw ->
                        username = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(20)
                        localHint = null
                    },
                    label = { Text("Username (unique)") },
                    prefix = { Text("@", color = scheme.primary, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        keyboardType = KeyboardType.Ascii
                    ),
                    colors = monkFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == AuthMode.REGISTER) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(28) },
                        label = { Text("Display name (optional)") },
                        singleLine = true,
                        colors = monkFieldColors(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localHint = null
                    },
                    label = { Text(if (mode == AuthMode.REGISTER) "Password (10+ chars)" else "Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = {
                            performCrispHaptic(context)
                            passwordVisible = !passwordVisible
                        }) {
                            Icon(
                                if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password visibility",
                                tint = scheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = monkFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == AuthMode.REGISTER && password.isNotEmpty()) {
                    val strength = FriendsRules.passwordStrength(password)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        repeat(3) { idx ->
                            val filled = idx < strength
                            val barColor = when {
                                !filled -> BrainColors.SurfaceHighest
                                strength == 1 -> BrainColors.AlertRed
                                strength == 2 -> BrainColors.WarningOrange
                                else -> BrainColors.HealthyGreen
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when (strength) {
                                0, 1 -> "Weak"
                                2 -> "Good"
                                else -> "Strong"
                            },
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                localHint?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = err,
                        color = BrainColors.AlertRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(16.dp))

                Cream3DButton(
                    text = when {
                        submitting -> "Please wait…"
                        mode == AuthMode.REGISTER -> "Create account"
                        else -> "Sign in"
                    },
                    enabled = !submitting && isConfigured,
                    strongHaptic = true,
                    onClick = {
                        val userErr = FriendsRules.validateUsername(username)
                        if (userErr != null) {
                            localHint = userErr
                            return@Cream3DButton
                        }
                        if (mode == AuthMode.REGISTER) {
                            val passErr = FriendsRules.validatePassword(password, username)
                            if (passErr != null) {
                                localHint = passErr
                                return@Cream3DButton
                            }
                        } else if (password.isBlank()) {
                            localHint = "Enter your password"
                            return@Cream3DButton
                        }
                        submitting = true
                        scope.launch {
                            if (mode == AuthMode.REGISTER) {
                                when (val res = app.friendsClient.register(username, displayName, password)) {
                                    is ApiResult.Success -> onRegistered(res.data.recoveryKey)
                                    is ApiResult.Error -> onError(res.message)
                                }
                            } else {
                                when (val res = app.friendsClient.login(username, password)) {
                                    is ApiResult.Success -> onSignedIn()
                                    is ApiResult.Error -> onError(res.message)
                                }
                            }
                            submitting = false
                        }
                    }
                )

                if (mode == AuthMode.LOGIN) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            performCrispHaptic(context)
                            onOpenForgotPassword()
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Forgot password? Use recovery key",
                            color = scheme.primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedInFriendsContent(
    session: AuthSession,
    dashboard: FriendsDashboard?,
    todayReels: Int,
    dailyLimit: Int,
    currentStreak: Int,
    deleteConfirmArmed: Boolean,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onRotateCode: () -> Unit,
    onAddFriendByCode: (String, () -> Unit) -> Unit,
    onFriendAction: (String, String, String) -> Unit,
    onOpenFriendDetail: (FriendCardData) -> Unit,
    onEditDisplayName: () -> Unit,
    onToggleAutoAccept: (Boolean) -> Unit,
    onToggleShareBreakdown: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val profile = session.profile
    val myMood = BrainMood.forCount(todayReels, dailyLimit)
    var codeInput by remember { mutableStateOf("") }

    val accepted = dashboard?.acceptedFriends.orEmpty()
    val incoming = dashboard?.incomingRequests.orEmpty()
    val outgoing = dashboard?.outgoingRequests.orEmpty()

    Column {
        // Your Friend Code Card
        DarkCard(containerColor = BrainColors.SurfaceElevated) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrainMascot(
                        drawableRes = R.drawable.brain_referee,
                        size = 54.dp,
                        showShadow = false
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifBlank { profile.username },
                            color = scheme.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${profile.username}",
                            color = scheme.primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(BrainColors.SurfaceHigh)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        FlameGlyph(size = 15.dp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$currentStreak",
                            color = scheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(BrainColors.ObsidianBg)
                        .border(1.dp, BrainColors.SurfaceStroke, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOUR FRIEND CODE",
                            color = scheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = FriendsRules.formatFriendCode(profile.friendCode).ifBlank { "--------" },
                            color = BrainColors.CreamTop,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp
                        )
                    }
                    IconButton(onClick = {
                        performCrispHaptic(context)
                        onCopyCode(profile.friendCode)
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = scheme.primary)
                    }
                    IconButton(onClick = {
                        performCrispHaptic(context)
                        onShareCode(profile.friendCode)
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share code", tint = scheme.primary)
                    }
                    IconButton(onClick = {
                        performCrispHaptic(context, strong = true)
                        onRotateCode()
                    }) {
                        Icon(Icons.Rounded.Autorenew, contentDescription = "Regenerate code", tint = scheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Add Friend Bar
        SectionHeading("Add a Friend")
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = FriendsRules.normalizeFriendCode(it) },
                placeholder = { Text("MNK48Q2X", fontFamily = FontFamily.Monospace) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii
                ),
                colors = monkFieldColors(),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Cream3DButton(
                text = "Add",
                leadingIcon = Icons.Rounded.PersonAdd,
                height = 54.dp,
                enabled = codeInput.length == 8,
                modifier = Modifier.width(108.dp),
                onClick = { onAddFriendByCode(codeInput) { codeInput = "" } }
            )
        }

        // Pending Requests
        if (incoming.isNotEmpty() || outgoing.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SectionHeading("Pending Requests")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                incoming.forEach { req ->
                    PendingRequestRow(
                        req = req,
                        onAccept = { onFriendAction(req.profile.id, "accept", "You and @${req.profile.username} are now friends!") },
                        onDecline = { onFriendAction(req.profile.id, "decline", "Request declined.") }
                    )
                }
                outgoing.forEach { req ->
                    PendingRequestRow(
                        req = req,
                        onAccept = null,
                        onDecline = { onFriendAction(req.profile.id, "remove", "Canceled request to @${req.profile.username}.") }
                    )
                }
            }
        }

        // Scroll Battles List
        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            SectionHeading("Today's Circle", modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrainColors.CreamTop.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Lower count wins",
                    color = BrainColors.CreamTop,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (accepted.isEmpty()) {
            DarkCard {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 18.dp)
                ) {
                    BrainMascot(
                        drawableRes = if (todayReels == 0) R.drawable.brain_starry else R.drawable.brain_healthy,
                        size = 86.dp,
                        showShadow = false
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Your circle is quiet for now",
                        color = scheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Share your code ${FriendsRules.formatFriendCode(profile.friendCode)} with a friend to compare daily reels side by side.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accepted.forEach { card ->
                    FriendBattleCard(
                        card = card,
                        myReels = todayReels,
                        myMood = myMood,
                        onClick = { onOpenFriendDetail(card) }
                    )
                }
            }
        }

        // Account & Privacy Group
        Spacer(Modifier.height(22.dp))
        SectionHeading("Account & Privacy")
        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ExpressiveSegmentedSurface(
                position = SegmentPosition.FIRST,
                onClick = onEditDisplayName,
                containerColor = scheme.surfaceContainerLow
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.Edit, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Display name", color = scheme.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(profile.displayName.ifBlank { profile.username }, color = scheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                }
            }

            ExpressiveSegmentedSurface(
                position = SegmentPosition.MIDDLE,
                containerColor = scheme.surfaceContainerLow
            ) {
                FriendsToggleRow(
                    title = "Auto-accept friend codes",
                    subtitle = "Anyone with your code joins instantly",
                    checked = profile.autoAcceptFriends,
                    onCheckedChange = onToggleAutoAccept
                )
            }

            ExpressiveSegmentedSurface(
                position = SegmentPosition.MIDDLE,
                containerColor = scheme.surfaceContainerLow
            ) {
                FriendsToggleRow(
                    title = "Share IG / YT breakdown",
                    subtitle = "Off by default — only totals share",
                    checked = profile.sharePlatformBreakdown,
                    onCheckedChange = onToggleShareBreakdown
                )
            }

            ExpressiveSegmentedSurface(
                position = SegmentPosition.MIDDLE,
                onClick = onSignOut,
                containerColor = scheme.surfaceContainerLow
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Sign out", color = scheme.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text("Keeps local stats", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }

            ExpressiveSegmentedSurface(
                position = SegmentPosition.LAST,
                onClick = onDeleteAccount,
                containerColor = scheme.surfaceContainerLow
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = BrainColors.AlertRed, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (deleteConfirmArmed) "Tap again to delete cloud account" else "Delete account & cloud data",
                        color = BrainColors.AlertRed,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (deleteConfirmArmed) {
                        Text("Confirm", color = BrainColors.AlertRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingRequestRow(
    req: PendingRequestData,
    onAccept: (() -> Unit)?,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    DarkCard(cornerRadius = 20.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = req.profile.displayName.ifBlank { req.profile.username },
                    color = scheme.onSurface,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (req.incoming) "@${req.profile.username} wants to connect" else "Waiting for @${req.profile.username}",
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            if (onAccept != null) {
                IconButton(onClick = {
                    performCrispHaptic(context, strong = true)
                    onAccept()
                }) {
                    Icon(Icons.Rounded.Check, contentDescription = "Accept", tint = BrainColors.HealthyGreen)
                }
            }
            IconButton(onClick = {
                performCrispHaptic(context)
                onDecline()
            }) {
                Icon(Icons.Rounded.Close, contentDescription = if (onAccept != null) "Decline" else "Cancel", tint = BrainColors.AlertRed)
            }
        }
    }
}

@Composable
private fun FriendBattleCard(
    card: FriendCardData,
    myReels: Int,
    myMood: BrainMood,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val (badgeText, badgeColor) = when (card.outcomeVsMe) {
        BattleOutcome.WINNING -> "You lead" to BrainColors.HealthyGreen
        BattleOutcome.TIED -> "Tied" to BrainColors.CreamTop
        BattleOutcome.TRAILING -> "Behind" to BrainColors.WarningOrange
    }

    DarkCard(onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.profile.displayName.ifBlank { card.profile.username },
                        color = scheme.onSurface,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${card.profile.username}",
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrainColors.SurfaceHigh)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    FlameGlyph(size = 13.dp)
                    Spacer(Modifier.width(3.dp))
                    Text("${card.profile.currentStreak}", color = scheme.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(badgeText, color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrainColors.ObsidianBg)
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                MiniBattleSide(
                    label = "YOU",
                    count = myReels,
                    drawable = if (myReels == 0 && card.outcomeVsMe == BattleOutcome.WINNING) R.drawable.brain_starry else mascotDrawableForMood(myMood),
                    highlight = card.outcomeVsMe == BattleOutcome.WINNING
                )
                Text(
                    text = "VS",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                MiniBattleSide(
                    label = card.profile.username.take(8).uppercase(),
                    count = card.todayCount,
                    drawable = mascotDrawableForMood(card.profile.brainMood()),
                    highlight = card.outcomeVsMe == BattleOutcome.TRAILING
                )
            }
        }
    }
}

@Composable
private fun MiniBattleSide(
    label: String,
    count: Int,
    drawable: Int,
    highlight: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrainMascot(drawableRes = drawable, size = 40.dp, showShadow = false)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = "$count",
                color = if (highlight) BrainColors.HealthyGreen else BrainColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = BrainColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun FriendsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = scheme.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                performCrispHaptic(context)
                onCheckedChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = BrainColors.EspressoInk,
                checkedTrackColor = scheme.primary
            )
        )
    }
}

@Composable
private fun RecoveryKeyDialog(
    recoveryKey: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var acknowledged by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (acknowledged) onDismiss() },
        containerColor = BrainColors.SurfaceElevated,
        title = {
            Text("Save Your Recovery Key", color = BrainColors.TextPrimary, fontWeight = FontWeight.ExtraBold)
        },
        text = {
            Column {
                Text(
                    "Since Monk App does not use email or phone login, this key is shown ONLY ONCE and is the sole way to reset a forgotten password.",
                    color = BrainColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BrainColors.ObsidianBg)
                        .border(1.dp, BrainColors.CreamOutline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = recoveryKey,
                        color = BrainColors.CreamTop,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy recovery key", tint = BrainColors.CreamTop)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val checkInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = checkInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context)
                                acknowledged = !acknowledged
                            }
                        )
                ) {
                    Checkbox(
                        checked = acknowledged,
                        onCheckedChange = {
                            performCrispHaptic(context)
                            acknowledged = it
                        },
                        colors = CheckboxDefaults.colors(checkedColor = BrainColors.CreamTop, checkmarkColor = BrainColors.EspressoInk)
                    )
                    Text("I saved this recovery key somewhere safe", color = BrainColors.TextPrimary, fontSize = 12.5.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = acknowledged,
                onClick = {
                    performCrispHaptic(context, strong = true)
                    onDismiss()
                }
            ) {
                Text(
                    "Done",
                    color = if (acknowledged) BrainColors.CreamTop else BrainColors.TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResetPasswordSheet(
    app: BrainGuardApp,
    onDismiss: () -> Unit,
    onResetSuccess: (String, String) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var recoveryKey by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var localErr by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrainColors.SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Reset Password", color = BrainColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Enter your username and one-time recovery key to set a new password.",
                color = BrainColors.TextSecondary,
                fontSize = 12.5.sp
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                label = { Text("Username") },
                singleLine = true,
                colors = monkFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = recoveryKey,
                onValueChange = { recoveryKey = it.uppercase().take(19) },
                label = { Text("Recovery key (MONK-XXXX-XXXX-XXXX)") },
                singleLine = true,
                colors = monkFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("New password (10+ chars)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = monkFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            localErr?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = BrainColors.AlertRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
            Cream3DButton(
                text = if (submitting) "Resetting…" else "Update password",
                enabled = !submitting,
                strongHaptic = true,
                onClick = {
                    val uErr = FriendsRules.validateUsername(username)
                    if (uErr != null) {
                        localErr = uErr
                        return@Cream3DButton
                    }
                    val pErr = FriendsRules.validatePassword(newPassword, username)
                    if (pErr != null) {
                        localErr = pErr
                        return@Cream3DButton
                    }
                    submitting = true
                    scope.launch {
                        when (val res = app.friendsClient.resetPassword(username, recoveryKey, newPassword)) {
                            is ApiResult.Success -> onResetSuccess(res.data.message, res.data.newRecoveryKey)
                            is ApiResult.Error -> {
                                localErr = res.message
                                onError(res.message)
                            }
                        }
                        submitting = false
                    }
                }
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FriendDetailSheet(
    friend: FriendCardData,
    myTodayReels: Int,
    myDailyLimit: Int,
    allDays: List<DailyStatEntity>,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val myByDate = remember(allDays) { allDays.associateBy { LocalDate.ofEpochDay(it.epochDay).toString() } }
    val friendByDate = remember(friend.weekHistory) { friend.weekHistory.associateBy { it.statDate } }
    val dates = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val maxVal = remember(dates, friendByDate, myByDate, myTodayReels) {
        val peaks = dates.flatMap { d ->
            val key = d.toString()
            listOf(
                myByDate[key]?.totalReels ?: if (d == today) myTodayReels else 0,
                friendByDate[key]?.totalReels ?: 0
            )
        }
        (peaks.maxOrNull() ?: 10).coerceAtLeast(10)
    }

    val todayEntry = friendByDate[today.toString()]

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrainColors.SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrainMascot(drawableRes = mascotDrawableForMood(friend.profile.brainMood()), size = 56.dp, showShadow = false)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        friend.profile.displayName.ifBlank { friend.profile.username },
                        color = BrainColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "@${friend.profile.username} · Streak ${friend.profile.currentStreak}d · Limit ${friend.profile.dailyLimit}",
                        color = BrainColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Last 7 Days (You vs ${friend.profile.username})", color = BrainColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrainColors.ObsidianBg)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                dates.forEach { d ->
                    val key = d.toString()
                    val mine = myByDate[key]?.totalReels ?: if (d == today) myTodayReels else 0
                    val theirs = friendByDate[key]?.totalReels ?: 0
                    val myFrac = (mine.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                    val theirFrac = (theirs.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.height(74.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .height((74 * myFrac).dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(BrainColors.CreamTop)
                            )
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .height((74 * theirFrac).dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(BrainColors.StreakOrange.copy(alpha = 0.85f))
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            d.dayOfWeek.name.take(1),
                            color = if (d == today) BrainColors.CreamTop else BrainColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("■ You ($myTodayReels / $myDailyLimit today)", color = BrainColors.CreamTop, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("■ @${friend.profile.username} (${friend.todayCount})", color = BrainColors.StreakOrange, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            if (todayEntry?.igReels != null || todayEntry?.ytReels != null) {
                Spacer(Modifier.height(14.dp))
                Text("Today's Breakdown (shared)", color = BrainColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Instagram: ${todayEntry.igReels ?: 0} · YouTube Shorts: ${todayEntry.ytReels ?: 0} · Facebook: ${todayEntry.fbReels ?: 0} · Snapchat: ${todayEntry.snapReels ?: 0} · TikTok: ${todayEntry.tiktokReels ?: 0}",
                    color = BrainColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                val removeInteraction = remember { MutableInteractionSource() }
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .expressivePressScale(removeInteraction, 0.96f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(BrainColors.SurfaceElevated)
                        .clickable(
                            interactionSource = removeInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context)
                                onRemove()
                            }
                        )
                ) {
                    Text("Remove friend", color = BrainColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                val blockInteraction = remember { MutableInteractionSource() }
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .expressivePressScale(blockInteraction, 0.96f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(BrainColors.AlertRed.copy(alpha = 0.16f))
                        .clickable(
                            interactionSource = blockInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = true)
                                onBlock()
                            }
                        )
                ) {
                    Icon(Icons.Rounded.Block, null, tint = BrainColors.AlertRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Block", color = BrainColors.AlertRed, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun monkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BrainColors.CreamTop,
    unfocusedBorderColor = BrainColors.SurfaceStroke,
    focusedLabelColor = BrainColors.CreamTop,
    unfocusedLabelColor = BrainColors.TextMuted,
    focusedTextColor = BrainColors.TextPrimary,
    unfocusedTextColor = BrainColors.TextPrimary,
    cursorColor = BrainColors.CreamTop
)

private fun copyToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}
