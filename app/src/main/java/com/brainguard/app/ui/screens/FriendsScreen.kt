package com.brainguard.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.R
import com.brainguard.app.data.ApiResult
import com.brainguard.app.data.AuthSession
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.FriendCardData
import com.brainguard.app.data.FriendsDashboard
import com.brainguard.app.data.FriendsRules
import com.brainguard.app.data.LeaderboardEntry
import com.brainguard.app.data.PendingRequestData
import com.brainguard.app.ui.components.BrainMascot
import com.brainguard.app.ui.components.ConnectedToggleGroup
import com.brainguard.app.ui.components.Cream3DButton
import com.brainguard.app.ui.components.DarkCard
import com.brainguard.app.ui.components.ExpressiveSegmentedSurface
import com.brainguard.app.ui.components.SegmentPosition
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.BrainColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    val cachedDashboard by app.authStore.cachedDashboardFlow.collectAsState()

    val isConfigured = app.friendsClient.isConfigured
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerIsError by remember { mutableStateOf(false) }

    var selectedDaysAgo by remember { mutableIntStateOf(0) }
    var showInviteSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var recoveryKeyToShow by remember { mutableStateOf<String?>(null) }
    var showResetSheet by remember { mutableStateOf(false) }
    var selectedFriend by remember { mutableStateOf<FriendCardData?>(null) }
    var showDisplayNameDialog by remember { mutableStateOf(false) }
    var deleteConfirmArmed by remember { mutableStateOf(false) }

    fun showStatus(msg: String, isError: Boolean = false) {
        bannerMessage = msg
        bannerIsError = isError
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        // Warm obsidian-amber ambient glow matching TodayScreen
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

            // Minimal Header: "Friends" + single circular Add Friend button (no manual sync button!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Friends",
                    color = scheme.onSurface,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )

                if (session != null) {
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .expressivePressScale(addInteraction, 0.92f)
                            .clip(CircleShape)
                            .background(BrainColors.SurfaceElevated.copy(alpha = 0.95f))
                            .border(1.dp, BrainColors.SurfaceStroke, CircleShape)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = null,
                                onClick = {
                                    performCrispHaptic(context)
                                    showInviteSheet = true
                                }
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "Add or invite friend",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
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
                DarkCard(containerColor = com.brainguard.app.ui.theme.NothingColors.Surface2) {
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
                            text = "Backend not linked yet. Local tracking works normally — add your Supabase URL & anon key to activate Friends.",
                            color = BrainColors.CreamTop,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            bannerMessage?.let { msg ->
                Spacer(Modifier.height(10.dp))
                val bg = if (bannerIsError) BrainColors.AlertRed.copy(alpha = 0.16f) else BrainColors.HealthyGreen.copy(alpha = 0.15f)
                val fg = if (bannerIsError) BrainColors.AlertRed else BrainColors.HealthyGreen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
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
                            app.friendsSyncManager.clearError()
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = fg, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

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
                            app.friendsSyncManager.startIfSignedIn()
                            app.friendsSyncManager.scheduleAutoPush(delayMs = 300L)
                            showStatus("Welcome to Monk Friends! Save your recovery key.")
                        },
                        onSignedIn = {
                            app.friendsSyncManager.startIfSignedIn()
                            app.friendsSyncManager.scheduleAutoPush(delayMs = 300L)
                            bannerMessage = null
                        },
                        onError = { showStatus(it, isError = true) },
                        onOpenForgotPassword = { showResetSheet = true }
                    )
                } else {
                    LeaderboardFriendsContent(
                        session = activeSession,
                        dashboard = cachedDashboard,
                        selectedDaysAgo = selectedDaysAgo,
                        todayReels = todayReels,
                        dailyLimit = dailyLimit,
                        currentStreak = currentStreak,
                        allDays = allDays,
                        onPrevDay = {
                            if (selectedDaysAgo < 6) {
                                performCrispHaptic(context)
                                selectedDaysAgo++
                            }
                        },
                        onNextDay = {
                            if (selectedDaysAgo > 0) {
                                performCrispHaptic(context)
                                selectedDaysAgo--
                            }
                        },
                        onOpenInvite = { showInviteSheet = true },
                        onOpenAccount = { showAccountSheet = true },
                        onOpenFriendDetail = { selectedFriend = it },
                        onAcceptRequest = { req ->
                            scope.launch {
                                when (val res = app.friendsClient.friendAction(req.profile.id, "accept")) {
                                    is ApiResult.Success -> {
                                        showStatus("You and @${req.profile.username} are now friends!")
                                        app.friendsSyncManager.triggerImmediateRefresh(pushFirst = true)
                                    }
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                            }
                        },
                        onDeclineRequest = { req ->
                            scope.launch {
                                when (val res = app.friendsClient.friendAction(req.profile.id, "decline")) {
                                    is ApiResult.Success -> {
                                        app.friendsSyncManager.triggerImmediateRefresh(pushFirst = false)
                                    }
                                    is ApiResult.Error -> showStatus(res.message, isError = true)
                                }
                            }
                        }
                    )
                }
            }

            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(124.dp)
            )
        }
    }

    // Add / Invite Friend Bottom Sheet (holds Friend Code + Add Input + Outgoing Requests)
    if (showInviteSheet && session != null) {
        InviteFriendSheet(
            session = session!!,
            outgoingRequests = cachedDashboard?.outgoingRequests.orEmpty(),
            onDismiss = { showInviteSheet = false },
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
                    when (val res = app.friendsClient.rotateFriendCode()) {
                        is ApiResult.Success -> showStatus("New friend code: ${FriendsRules.formatFriendCode(res.data)}")
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            },
            onAddByCode = { code, onDone ->
                scope.launch {
                    when (val res = app.friendsClient.inviteByCode(code)) {
                        is ApiResult.Success -> {
                            onDone()
                            showInviteSheet = false
                            showStatus(res.data.message)
                            app.friendsSyncManager.triggerImmediateRefresh(pushFirst = true)
                        }
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            },
            onCancelOutgoing = { req ->
                scope.launch {
                    when (val res = app.friendsClient.friendAction(req.profile.id, "remove")) {
                        is ApiResult.Success -> app.friendsSyncManager.triggerImmediateRefresh(pushFirst = false)
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            }
        )
    }

    // Account & Privacy Bottom Sheet (opened by tapping "You")
    if (showAccountSheet && session != null) {
        AccountPrivacySheet(
            session = session!!,
            currentStreak = currentStreak,
            deleteConfirmArmed = deleteConfirmArmed,
            onDismiss = {
                showAccountSheet = false
                deleteConfirmArmed = false
            },
            onEditDisplayName = {
                showAccountSheet = false
                showDisplayNameDialog = true
            },
            onCopyCode = { code ->
                copyToClipboard(context, "Monk Friend Code", FriendsRules.formatFriendCode(code))
                showStatus("Copied friend code ${FriendsRules.formatFriendCode(code)}")
            },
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
                            app.friendsSyncManager.scheduleAutoPush(delayMs = 200L)
                            showStatus(
                                if (enabled) "Friends can now view IG/YT breakdowns." else "Platform breakdown hidden from friends."
                            )
                        }
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            },
            onSignOut = {
                showAccountSheet = false
                deleteConfirmArmed = false
                app.friendsSyncManager.stop()
                app.authStore.clearSession()
                showStatus("Signed out. All local stats remain on your device.")
            },
            onDeleteAccount = {
                if (!deleteConfirmArmed) {
                    deleteConfirmArmed = true
                } else {
                    scope.launch {
                        when (val res = app.friendsClient.deleteAccount()) {
                            is ApiResult.Success -> {
                                showAccountSheet = false
                                deleteConfirmArmed = false
                                app.friendsSyncManager.stop()
                                showStatus("Cloud account deleted. Local stats are kept.")
                            }
                            is ApiResult.Error -> showStatus(res.message, isError = true)
                        }
                    }
                }
            }
        )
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
                                    is ApiResult.Success -> {
                                        showStatus("Display name updated.")
                                        app.friendsSyncManager.triggerImmediateRefresh(pushFirst = false)
                                    }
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

    // Friend 7-day comparison sheet
    selectedFriend?.let { friend ->
        val myId = (cachedDashboard?.myProfile ?: session?.profile)?.id.orEmpty()
        val friendIds = cachedDashboard?.acceptedFriends.orEmpty().map { it.profile.id }
        val avatarIdx = FriendsRules.assignDistinctAvatarIndices(myId, friendIds)[friend.profile.id]
            ?: FriendsRules.avatarIndexFor(friend.profile.id)
        FriendDetailSheet(
            friend = friend,
            avatarIndex = avatarIdx,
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
                            app.friendsSyncManager.triggerImmediateRefresh(pushFirst = false)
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
                            app.friendsSyncManager.triggerImmediateRefresh(pushFirst = false)
                        }
                        is ApiResult.Error -> showStatus(res.message, isError = true)
                    }
                }
            }
        )
    }
}

@Composable
private fun LeaderboardFriendsContent(
    session: AuthSession,
    dashboard: FriendsDashboard?,
    selectedDaysAgo: Int,
    todayReels: Int,
    dailyLimit: Int,
    currentStreak: Int,
    allDays: List<DailyStatEntity>,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenFriendDetail: (FriendCardData) -> Unit,
    onAcceptRequest: (PendingRequestData) -> Unit,
    onDeclineRequest: (PendingRequestData) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val targetLocalDate = today.minusDays(selectedDaysAgo.toLong())
    val targetDateStr = targetLocalDate.toString()
    val todayDateStr = today.toString()
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val dayLabel = FriendsRules.formatDayLabel(selectedDaysAgo, targetLocalDate.format(shortDateFormatter))

    val myStatForDay = allDays.firstOrNull { it.epochDay == targetLocalDate.toEpochDay() }
    val myReelsForDay = if (selectedDaysAgo == 0) todayReels else (myStatForDay?.totalReels ?: 0)
    val myLimitForDay = if (selectedDaysAgo == 0) dailyLimit else (myStatForDay?.dailyLimitSnapshot ?: dailyLimit)

    val acceptedFriends = dashboard?.acceptedFriends.orEmpty()
    val incoming = dashboard?.incomingRequests.orEmpty()
    val myProfile = (dashboard?.myProfile ?: session.profile).copy(currentStreak = currentStreak)

    val entries = remember(targetDateStr, todayDateStr, myProfile, myReelsForDay, myLimitForDay, acceptedFriends) {
        FriendsRules.buildLeaderboardForDate(
            targetDate = targetDateStr,
            todayDate = todayDateStr,
            myProfile = myProfile,
            myReelsForDate = myReelsForDay,
            myDailyLimit = myLimitForDay,
            acceptedFriends = acceptedFriends
        )
    }

    val avatarMap = remember(myProfile.id, acceptedFriends, incoming) {
        FriendsRules.assignDistinctAvatarIndices(
            myId = myProfile.id,
            friendIds = acceptedFriends.map { it.profile.id } + incoming.map { it.profile.id }
        )
    }

    // Show 3 invite slots when empty, down to 1 persistent invite row so user can always add more friends
    val inviteSlotCount = (3 - acceptedFriends.size).coerceAtLeast(1)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Incoming requests pop straight in live — 1 tap to accept!
        if (incoming.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                incoming.forEach { req ->
                    IncomingRequestStrip(
                        req = req,
                        avatarIndex = avatarMap[req.profile.id] ?: FriendsRules.avatarIndexFor(req.profile.id),
                        onAccept = { onAcceptRequest(req) },
                        onDecline = { onDeclineRequest(req) }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // Date Switcher:  <   Today   >
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            val prevInteraction = remember { MutableInteractionSource() }
            val canGoBack = selectedDaysAgo < 6
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .alpha(if (canGoBack) 1f else 0.35f)
                    .expressivePressScale(prevInteraction, 0.90f)
                    .clip(CircleShape)
                    .background(BrainColors.SurfaceElevated.copy(alpha = 0.85f))
                    .border(1.dp, BrainColors.SurfaceStroke, CircleShape)
                    .clickable(
                        interactionSource = prevInteraction,
                        indication = null,
                        enabled = canGoBack,
                        onClick = onPrevDay
                    )
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous day",
                    tint = scheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedContent(
                targetState = dayLabel,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "friendsDayLabel"
            ) { label ->
                Text(
                    text = label,
                    color = scheme.onSurface,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            val nextInteraction = remember { MutableInteractionSource() }
            val canGoForward = selectedDaysAgo > 0
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .alpha(if (canGoForward) 1f else 0.35f)
                    .expressivePressScale(nextInteraction, 0.90f)
                    .clip(CircleShape)
                    .background(BrainColors.SurfaceElevated.copy(alpha = 0.85f))
                    .border(1.dp, BrainColors.SurfaceStroke, CircleShape)
                    .clickable(
                        interactionSource = nextInteraction,
                        indication = null,
                        enabled = canGoForward,
                        onClick = onNextDay
                    )
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next day",
                    tint = scheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Unified Ranked Leaderboard Card (closely matching reference layout in Monk App theme)
        DarkCard(cornerRadius = 26.dp, containerColor = BrainColors.SurfaceDark.copy(alpha = 0.95f)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                entries.forEachIndexed { idx, entry ->
                    LeaderboardRow(
                        rank = idx + 1,
                        entry = entry,
                        avatarIndex = avatarMap[entry.id] ?: FriendsRules.avatarIndexFor(entry.id),
                        onClick = {
                            performCrispHaptic(context)
                            if (entry.isYou) {
                                onOpenAccount()
                            } else {
                                entry.friendCard?.let(onOpenFriendDetail)
                            }
                        }
                    )
                    if (idx < entries.lastIndex || inviteSlotCount > 0) {
                        HorizontalDivider(
                            color = BrainColors.SurfaceStroke.copy(alpha = 0.5f),
                            thickness = 0.75.dp
                        )
                    }
                }

                repeat(inviteSlotCount) { slotIdx ->
                    InvitePlaceholderRow(
                        onClick = {
                            performCrispHaptic(context)
                            onOpenInvite()
                        }
                    )
                    if (slotIdx < inviteSlotCount - 1) {
                        HorizontalDivider(
                            color = BrainColors.SurfaceStroke.copy(alpha = 0.45f),
                            thickness = 0.75.dp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Fewest reels wins the day",
            color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    avatarIndex: Int,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rowBg = if (entry.isYou) {
        Brush.horizontalGradient(
            listOf(
                BrainColors.CreamTop.copy(alpha = 0.11f),
                BrainColors.AmbientGlowSoft.copy(alpha = 0.25f)
            )
        )
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .background(rowBg)
            .expressivePressScale(interactionSource, 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp)
    ) {
        Text(
            text = if (entry.isInactive) "–" else "$rank",
            color = when {
                entry.isInactive -> BrainColors.TextMuted.copy(alpha = 0.45f)
                entry.isYou -> BrainColors.CreamTop
                else -> BrainColors.TextMuted
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(24.dp)
        )

        Box(modifier = Modifier.alpha(if (entry.isInactive) 0.45f else 1f)) {
            FriendMonkAvatar(
                avatarIndex = avatarIndex,
                size = 42.dp,
                highlightRing = entry.isYou
            )
        }

        Spacer(Modifier.width(14.dp))

        Text(
            text = entry.displayName,
            color = if (entry.isInactive) BrainColors.TextMuted.copy(alpha = 0.7f) else BrainColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = if (entry.isYou) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (entry.isInactive) {
            Text(
                text = "Uninstalled",
                color = BrainColors.TextMuted.copy(alpha = 0.6f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Text(
                text = "${entry.count}",
                color = if (rank == 1 && entry.count == 0) BrainColors.HealthyGreen else BrainColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun InvitePlaceholderRow(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .expressivePressScale(interactionSource, 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.width(24.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(BrainColors.SurfaceElevated)
                .border(1.dp, BrainColors.SurfaceStroke, CircleShape)
        ) {
            Icon(
                Icons.Rounded.PersonAdd,
                contentDescription = null,
                tint = BrainColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(14.dp))

        Text(
            text = "Invite a friend",
            color = BrainColors.TextMuted,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )

        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = BrainColors.TextMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun IncomingRequestStrip(
    req: PendingRequestData,
    avatarIndex: Int,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    DarkCard(cornerRadius = 20.dp, containerColor = Color(0xFF231C11)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BrainColors.CreamTop.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            FriendMonkAvatar(avatarIndex = avatarIndex, size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = req.profile.displayName.ifBlank { req.profile.username },
                    color = BrainColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${req.profile.username} invited you",
                    color = BrainColors.CreamTop.copy(alpha = 0.85f),
                    fontSize = 11.5.sp
                )
            }
            IconButton(
                onClick = {
                    performCrispHaptic(context, strong = true)
                    onAccept()
                }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(BrainColors.HealthyGreen.copy(alpha = 0.2f))
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Accept", tint = BrainColors.HealthyGreen, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = {
                    performCrispHaptic(context)
                    onDecline()
                }
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = BrainColors.AlertRed, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InviteFriendSheet(
    session: AuthSession,
    outgoingRequests: List<PendingRequestData>,
    onDismiss: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onRotateCode: () -> Unit,
    onAddByCode: (String, () -> Unit) -> Unit,
    onCancelOutgoing: (PendingRequestData) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var codeInput by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrainColors.SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                "Add or Invite a Friend",
                color = BrainColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Share your code or enter a friend's 8-character code — requests sync automatically in real time.",
                color = BrainColors.TextSecondary,
                fontSize = 12.5.sp
            )

            Spacer(Modifier.height(14.dp))

            // Your Friend Code Card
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
                        text = FriendsRules.formatFriendCode(session.profile.friendCode).ifBlank { "--------" },
                        color = BrainColors.CreamTop,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                }
                IconButton(onClick = {
                    performCrispHaptic(context)
                    onCopyCode(session.profile.friendCode)
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = scheme.primary)
                }
                IconButton(onClick = {
                    performCrispHaptic(context)
                    onShareCode(session.profile.friendCode)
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

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = FriendsRules.normalizeFriendCode(it) },
                label = { Text("Enter friend's code") },
                placeholder = { Text("MNK48Q2X", fontFamily = FontFamily.Monospace) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii
                ),
                colors = monkFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            Cream3DButton(
                text = if (submitting) "Sending…" else "Add friend",
                leadingIcon = Icons.Rounded.PersonAdd,
                enabled = !submitting && codeInput.length == 8,
                strongHaptic = true,
                onClick = {
                    submitting = true
                    onAddByCode(codeInput) {
                        codeInput = ""
                        submitting = false
                    }
                    submitting = false
                }
            )

            if (outgoingRequests.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    "Sent Requests",
                    color = BrainColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                outgoingRequests.forEach { req ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "${req.profile.displayName.ifBlank { req.profile.username }} (@${req.profile.username})",
                            color = BrainColors.TextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                performCrispHaptic(context)
                                onCancelOutgoing(req)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel request", tint = BrainColors.AlertRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPrivacySheet(
    session: AuthSession,
    currentStreak: Int,
    deleteConfirmArmed: Boolean,
    onDismiss: () -> Unit,
    onEditDisplayName: () -> Unit,
    onCopyCode: (String) -> Unit,
    onToggleAutoAccept: (Boolean) -> Unit,
    onToggleShareBreakdown: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val profile = session.profile

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrainColors.SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FriendMonkAvatar(
                    avatarIndex = FriendsRules.avatarIndexFor(profile.id),
                    size = 48.dp,
                    highlightRing = true
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        profile.displayName.ifBlank { profile.username },
                        color = BrainColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "@${profile.username} · $currentStreak day streak",
                        color = scheme.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = {
                    performCrispHaptic(context)
                    onCopyCode(profile.friendCode)
                }) {
                    Text(
                        FriendsRules.formatFriendCode(profile.friendCode),
                        fontFamily = FontFamily.Monospace,
                        color = BrainColors.CreamTop,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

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

            Spacer(Modifier.height(20.dp))
        }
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
            size = 124.dp,
            showSparkles = true
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Scroll less, together",
            color = scheme.onSurface,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "No email, phone, or Google login. Just a unique username and a strong password.",
            color = scheme.onSurfaceVariant,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        )

        Spacer(Modifier.height(14.dp))

        ConnectedToggleGroup(
            options = AuthMode.entries,
            selected = mode,
            labelOf = { it.label },
            onSelect = {
                mode = it
                localHint = null
            }
        )

        Spacer(Modifier.height(14.dp))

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

                Spacer(Modifier.height(14.dp))

                Cream3DButton(
                    text = when {
                        submitting -> "Please wait…"
                        mode == AuthMode.REGISTER -> "Create account"
                        else -> "Sign in"
                    },
                    enabled = !submitting && isConfigured,
                    strongHaptic = true,
                    height = 54.dp,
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
                    Spacer(Modifier.height(6.dp))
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
    avatarIndex: Int,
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
    val friendInactive = FriendsRules.isLikelyUninstalled(friend.profile.updatedAt)
    val lastSeenLabel = FriendsRules.formatLastSeen(friend.profile.updatedAt)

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
                Box(modifier = Modifier.alpha(if (friendInactive) 0.5f else 1f)) {
                    FriendMonkAvatar(avatarIndex = avatarIndex, size = 56.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        friend.profile.displayName.ifBlank { friend.profile.username },
                        color = if (friendInactive) BrainColors.TextMuted else BrainColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        if (friendInactive) {
                            buildString {
                                append("Uninstalled")
                                if (lastSeenLabel != null) append(" · Last active $lastSeenLabel")
                            }
                        } else {
                            "@${friend.profile.username} · Streak ${friend.profile.currentStreak}d · Limit ${friend.profile.dailyLimit}"
                        },
                        color = if (friendInactive) BrainColors.TextMuted.copy(alpha = 0.75f) else BrainColors.TextSecondary,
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
                Text(
                    if (friendInactive) "■ @${friend.profile.username} (Uninstalled)" else "■ @${friend.profile.username} (${friend.todayCount})",
                    color = if (friendInactive) BrainColors.TextMuted else BrainColors.StreakOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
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

private data class AvatarPalette(
    val drawableRes: Int,
    val background: Color,
    val ring: Color
)

private val MONK_AVATAR_PALETTES = listOf(
    AvatarPalette(R.drawable.avatar_monk_0, Color(0xFF5C3A1C), Color(0xFFFFD696)), // Saffron
    AvatarPalette(R.drawable.avatar_monk_1, Color(0xFF22482E), Color(0xFF84D892)), // Sage
    AvatarPalette(R.drawable.avatar_monk_2, Color(0xFF1C3856), Color(0xFF80C2FF)), // Ocean
    AvatarPalette(R.drawable.avatar_monk_3, Color(0xFF54202C), Color(0xFFFC869A)), // Crimson
    AvatarPalette(R.drawable.avatar_monk_4, Color(0xFF3A2656), Color(0xFFC6A2FF)), // Plum
    AvatarPalette(R.drawable.avatar_monk_5, Color(0xFF184846), Color(0xFF70E0D6)), // Teal
    AvatarPalette(R.drawable.avatar_monk_6, Color(0xFF524218), Color(0xFFFFE078)), // Gold
    AvatarPalette(R.drawable.avatar_monk_7, Color(0xFF522442), Color(0xFFF294D4))  // Rose
)

/**
 * Static head-and-shoulders Monk avatar (no floating animation) with distinct robe & ring colors
 * so each friend in the list is instantly recognizable.
 */
@Composable
private fun FriendMonkAvatar(
    avatarIndex: Int,
    size: Dp,
    highlightRing: Boolean = false
) {
    val palette = MONK_AVATAR_PALETTES[
        ((avatarIndex % MONK_AVATAR_PALETTES.size) + MONK_AVATAR_PALETTES.size) % MONK_AVATAR_PALETTES.size
    ]
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.background)
            .border(
                width = if (highlightRing) 2.dp else 1.5.dp,
                color = palette.ring.copy(alpha = if (highlightRing) 0.92f else 0.72f),
                shape = CircleShape
            )
    ) {
        Image(
            painter = painterResource(id = palette.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.BottomCenter,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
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
