package com.brainguard.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.brainguard.app.data.ApiResult
import com.brainguard.app.data.AuthSession
import com.brainguard.app.data.DailyStatEntity
import com.brainguard.app.data.FriendCardData
import com.brainguard.app.data.FriendsDashboard
import com.brainguard.app.data.FriendsRules
import com.brainguard.app.data.LeaderboardEntry
import com.brainguard.app.data.PendingRequestData
import com.brainguard.app.ui.components.DarkCard
import com.brainguard.app.ui.components.InteractiveNekoCat
import com.brainguard.app.ui.components.NothingButtonStyle
import com.brainguard.app.ui.components.NothingPillButton
import com.brainguard.app.ui.components.NothingSegmentedPill
import com.brainguard.app.ui.components.NothingSwitch
import com.brainguard.app.ui.components.expressivePressScale
import com.brainguard.app.ui.components.performCrispHaptic
import com.brainguard.app.ui.theme.NothingColors
import com.brainguard.app.ui.theme.NothingFonts
import com.brainguard.app.ui.theme.NothingMotion
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FriendsSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

private enum class AuthMode(val label: String) {
    REGISTER("Create account"),
    LOGIN("Sign in")
}

private enum class FriendsAuthUiState {
    LOADING,
    SIGNED_OUT,
    SIGNED_IN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    app: BrainGuardApp,
    todayReels: Int,
    dailyLimit: Int,
    currentStreak: Int,
    allDays: List<DailyStatEntity>,
    today: LocalDate = LocalDate.now(),
    hasActiveMiniPlayer: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    val session by app.authStore.sessionFlow.collectAsState()
    val isLoaded by app.authStore.isLoadedFlow.collectAsState()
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
            .background(NothingColors.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Minimal Header: "Friends" + single circular Add Friend button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Friends",
                    fontFamily = NothingFonts.Heading,
                    color = NothingColors.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.sp,
                    modifier = Modifier.weight(1f)
                )

                if (session != null) {
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .expressivePressScale(addInteraction, NothingMotion.PRESS_SCALE)
                            .clip(CircleShape)
                            .background(NothingColors.Surface1)
                            .border(1.dp, NothingColors.Hairline, CircleShape)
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
                            tint = NothingColors.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else if (isLoaded) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NothingColors.Surface1)
                            .border(1.dp, NothingColors.Hairline, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "NO EMAIL NEEDED",
                            fontFamily = NothingFonts.Mono,
                            color = NothingColors.GreyDim,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        )
                    }
                }
            }

            if (!isConfigured) {
                Spacer(Modifier.height(12.dp))
                DarkCard(containerColor = NothingColors.Surface1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = NothingColors.Yellow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Backend not linked yet. Local tracking works normally — add your Supabase URL & anon key to activate Friends.",
                            fontFamily = NothingFonts.Sans,
                            color = NothingColors.White,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            bannerMessage?.let { msg ->
                Spacer(Modifier.height(10.dp))
                val bg = if (bannerIsError) NothingColors.RedSubtle else NothingColors.Surface1
                val borderCol = if (bannerIsError) NothingColors.Red.copy(alpha = 0.55f) else NothingColors.HairlineStrong
                val fg = if (bannerIsError) NothingColors.Red else NothingColors.White
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = msg,
                        fontFamily = NothingFonts.Sans,
                        color = fg,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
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

            val authUiState = when {
                session != null -> FriendsAuthUiState.SIGNED_IN
                !isLoaded -> FriendsAuthUiState.LOADING
                else -> FriendsAuthUiState.SIGNED_OUT
            }

            AnimatedContent(
                targetState = authUiState,
                transitionSpec = {
                    fadeIn(tween(NothingMotion.CROSSFADE_MS, easing = NothingMotion.StandardEase)) togetherWith
                        fadeOut(tween(NothingMotion.CROSSFADE_MS, easing = NothingMotion.StandardEase))
                },
                label = "friendsAuthState"
            ) { uiState ->
                when (uiState) {
                    FriendsAuthUiState.LOADING -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        ) {
                            Text(
                                text = "LOADING…",
                                fontFamily = NothingFonts.Mono,
                                color = NothingColors.TextDim,
                                fontSize = 10.5.sp,
                                letterSpacing = 1.4.sp
                            )
                        }
                    }
                    FriendsAuthUiState.SIGNED_OUT -> {
                        SignedOutAuthContent(
                            app = app,
                            isConfigured = isConfigured,
                            onRegistered = { recoveryKey ->
                                recoveryKeyToShow = recoveryKey
                                app.friendsSyncManager.startIfSignedIn()
                                app.friendsSyncManager.scheduleAutoPush(delayMs = 300L)
                                showStatus("Welcome to NekoNap Friends! Save your recovery key.")
                            },
                            onSignedIn = {
                                app.friendsSyncManager.startIfSignedIn()
                                app.friendsSyncManager.scheduleAutoPush(delayMs = 300L)
                                bannerMessage = null
                            },
                            onError = { showStatus(it, isError = true) },
                            onOpenForgotPassword = { showResetSheet = true }
                        )
                    }
                    FriendsAuthUiState.SIGNED_IN -> {
                        val activeSession = session ?: return@AnimatedContent
                        LeaderboardFriendsContent(
                            session = activeSession,
                            dashboard = cachedDashboard,
                            selectedDaysAgo = selectedDaysAgo,
                            todayReels = todayReels,
                            dailyLimit = dailyLimit,
                            currentStreak = currentStreak,
                            allDays = allDays,
                            today = today,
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
            }

            Spacer(
                Modifier
                    .navigationBarsPadding()
                    .height(if (hasActiveMiniPlayer) 164.dp else 124.dp)
            )
        }
    }

    // Add / Invite Friend Bottom Sheet
    if (showInviteSheet && session != null) {
        InviteFriendSheet(
            session = session!!,
            outgoingRequests = cachedDashboard?.outgoingRequests.orEmpty(),
            onDismiss = { showInviteSheet = false },
            onCopyCode = { code ->
                copyToClipboard(context, "NekoNap Friend Code", FriendsRules.formatFriendCode(code))
                showStatus("Copied friend code ${FriendsRules.formatFriendCode(code)}")
            },
            onShareCode = { code ->
                val formatted = FriendsRules.formatFriendCode(code)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Join me on NekoNap and let's see who scrolls fewer reels! Add my friend code: $formatted"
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
                            onDone(true)
                            showInviteSheet = false
                            showStatus(res.data.message)
                            app.friendsSyncManager.triggerImmediateRefresh(pushFirst = true)
                        }
                        is ApiResult.Error -> {
                            onDone(false)
                            showStatus(res.message, isError = true)
                        }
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
                copyToClipboard(context, "NekoNap Friend Code", FriendsRules.formatFriendCode(code))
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
                copyToClipboard(context, "NekoNap Recovery Key", key)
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
            containerColor = NothingColors.Surface1,
            title = {
                Text(
                    "Display name",
                    fontFamily = NothingFonts.Heading,
                    color = NothingColors.White,
                    fontWeight = FontWeight.Normal
                )
            },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(28) },
                    label = { Text("Shown to friends", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                    singleLine = true,
                    colors = nothingFieldColors(),
                    shape = RoundedCornerShape(16.dp)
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
                    Text(
                        "SAVE",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.White,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    performCrispHaptic(context)
                    showDisplayNameDialog = false
                }) {
                    Text(
                        "CANCEL",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.TextDim,
                        letterSpacing = 1.0.sp
                    )
                }
            }
        )
    }

    // Friend 7-day comparison sheet
    selectedFriend?.let { friend ->
        FriendDetailSheet(
            friend = friend,
            myTodayReels = todayReels,
            myDailyLimit = dailyLimit,
            allDays = allDays,
            today = today,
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
    today: LocalDate,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenFriendDetail: (FriendCardData) -> Unit,
    onAcceptRequest: (PendingRequestData) -> Unit,
    onDeclineRequest: (PendingRequestData) -> Unit
) {
    val context = LocalContext.current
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

    // Show 3 invite slots when empty, down to 1 persistent invite row so user can always add more friends
    val inviteSlotCount = (3 - acceptedFriends.size).coerceAtLeast(1)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Incoming requests pop straight in live — 1 tap to accept
        if (incoming.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                incoming.forEach { req ->
                    IncomingRequestStrip(
                        req = req,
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
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, CircleShape)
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
                    tint = NothingColors.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedContent(
                targetState = dayLabel,
                transitionSpec = {
                    fadeIn(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase)) togetherWith
                        fadeOut(tween(NothingMotion.FAST_MS, easing = NothingMotion.StandardEase))
                },
                label = "friendsDayLabel"
            ) { label ->
                Text(
                    text = label.uppercase(),
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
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
                    .background(NothingColors.Surface1)
                    .border(1.dp, NothingColors.Hairline, CircleShape)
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
                    tint = NothingColors.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Unified Ranked Leaderboard Card — flat Nothing OS AMOLED surface + 1dp hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(NothingColors.Surface1)
                .border(1.dp, NothingColors.Hairline, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                entries.forEachIndexed { idx, entry ->
                    LeaderboardRow(
                        rank = idx + 1,
                        entry = entry,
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
                            color = NothingColors.Hairline,
                            thickness = 1.dp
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
                            color = NothingColors.Hairline,
                            thickness = 1.dp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "FEWEST REELS WINS THE DAY",
            fontFamily = NothingFonts.Mono,
            color = NothingColors.TextDim,
            fontSize = 10.sp,
            letterSpacing = 1.3.sp
        )
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rowBg = if (entry.isYou) NothingColors.Surface2 else Color.Transparent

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
                entry.isInactive -> NothingColors.TextMuted
                entry.isYou -> NothingColors.White
                else -> NothingColors.TextDim
            },
            fontFamily = NothingFonts.Mono,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(30.dp)
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = entry.displayName,
            fontFamily = NothingFonts.Sans,
            color = if (entry.isInactive) NothingColors.TextMuted else NothingColors.White,
            fontSize = 16.sp,
            fontWeight = if (entry.isYou) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (entry.isInactive) {
            Text(
                text = "INACTIVE",
                fontFamily = NothingFonts.Mono,
                color = NothingColors.TextMuted,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp
            )
        } else {
            Text(
                text = "${entry.count}",
                fontFamily = NothingFonts.DotMatrix,
                color = NothingColors.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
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
                .size(40.dp)
                .clip(CircleShape)
                .background(NothingColors.Surface2)
                .border(1.dp, NothingColors.Hairline, CircleShape)
        ) {
            Icon(
                Icons.Rounded.PersonAdd,
                contentDescription = null,
                tint = NothingColors.GreyDim,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(14.dp))

        Text(
            text = "Invite a friend",
            fontFamily = NothingFonts.Sans,
            color = NothingColors.GreyDim,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )

        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = NothingColors.TextDim,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun IncomingRequestStrip(
    req: PendingRequestData,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    DarkCard(cornerRadius = 20.dp, containerColor = NothingColors.Surface1) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = req.profile.displayName.ifBlank { req.profile.username },
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${req.profile.username} invited you",
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.TextDim,
                    fontSize = 10.5.sp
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
                        .background(NothingColors.White)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Accept", tint = NothingColors.Black, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = {
                    performCrispHaptic(context)
                    onDecline()
                }
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = NothingColors.Red, modifier = Modifier.size(18.dp))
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
    onAddByCode: (String, (Boolean) -> Unit) -> Unit,
    onCancelOutgoing: (PendingRequestData) -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = FriendsSheetShape,
        containerColor = NothingColors.Surface1,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Text(
                "Add or Invite a Friend",
                fontFamily = NothingFonts.Heading,
                color = NothingColors.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Normal
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Share your code or enter a friend's 8-character code — requests sync automatically in real time.",
                fontFamily = NothingFonts.Sans,
                color = NothingColors.GreyDim,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(16.dp))

            // Your Friend Code Card
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(NothingColors.Black)
                    .border(1.dp, NothingColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YOUR FRIEND CODE",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.TextDim,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = FriendsRules.formatFriendCode(session.profile.friendCode).ifBlank { "--------" },
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                }
                IconButton(onClick = {
                    performCrispHaptic(context)
                    onCopyCode(session.profile.friendCode)
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = NothingColors.White)
                }
                IconButton(onClick = {
                    performCrispHaptic(context)
                    onShareCode(session.profile.friendCode)
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share code", tint = NothingColors.White)
                }
                IconButton(onClick = {
                    performCrispHaptic(context, strong = true)
                    onRotateCode()
                }) {
                    Icon(Icons.Rounded.Autorenew, contentDescription = "Regenerate code", tint = NothingColors.GreyDim)
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = FriendsRules.normalizeFriendCode(it) },
                label = { Text("Enter friend's code", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                placeholder = { Text("MNK48Q2X", fontFamily = NothingFonts.Mono) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii
                ),
                colors = nothingFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            NothingPillButton(
                text = if (submitting) "Sending…" else "Add friend",
                style = NothingButtonStyle.PRIMARY_INVERTED,
                height = 50.dp,
                enabled = !submitting && codeInput.length == 8,
                strongHaptic = true,
                onClick = {
                    submitting = true
                    onAddByCode(codeInput) { success ->
                        if (success) codeInput = ""
                        submitting = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (outgoingRequests.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    "SENT REQUESTS",
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.TextDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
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
                            fontFamily = NothingFonts.Sans,
                            color = NothingColors.White,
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
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel request", tint = NothingColors.Red, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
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
    val profile = session.profile
    val groupShape = RoundedCornerShape(20.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = FriendsSheetShape,
        containerColor = NothingColors.Surface1,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        profile.displayName.ifBlank { profile.username },
                        fontFamily = NothingFonts.Heading,
                        color = NothingColors.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Text(
                        "@${profile.username} · ${currentStreak}D STREAK",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.TextDim,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.0.sp
                    )
                }
                TextButton(onClick = {
                    performCrispHaptic(context)
                    onCopyCode(profile.friendCode)
                }) {
                    Text(
                        FriendsRules.formatFriendCode(profile.friendCode),
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(NothingColors.Black)
                    .border(1.dp, NothingColors.Hairline, groupShape)
            ) {
                val editInt = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(editInt, 0.985f)
                        .clickable(interactionSource = editInt, indication = null) {
                            performCrispHaptic(context)
                            onEditDisplayName()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.Edit, null, tint = NothingColors.White, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Display name",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        profile.displayName.ifBlank { profile.username },
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.TextDim,
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = NothingColors.Hairline)

                FriendsToggleRow(
                    title = "Auto-accept friend codes",
                    subtitle = "Anyone with your code joins instantly",
                    checked = profile.autoAcceptFriends,
                    onCheckedChange = onToggleAutoAccept
                )

                HorizontalDivider(thickness = 1.dp, color = NothingColors.Hairline)

                FriendsToggleRow(
                    title = "Share IG / YT breakdown",
                    subtitle = "Off by default — only totals share",
                    checked = profile.sharePlatformBreakdown,
                    onCheckedChange = onToggleShareBreakdown
                )

                HorizontalDivider(thickness = 1.dp, color = NothingColors.Hairline)

                val signOutInt = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(signOutInt, 0.985f)
                        .clickable(interactionSource = signOutInt, indication = null) {
                            performCrispHaptic(context)
                            onSignOut()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = NothingColors.White, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Sign out",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "KEEPS LOCAL",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.TextDim,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = NothingColors.Hairline)

                val deleteInt = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(deleteInt, 0.985f)
                        .clickable(interactionSource = deleteInt, indication = null) {
                            performCrispHaptic(context, strong = true)
                            onDeleteAccount()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = NothingColors.Red, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (deleteConfirmArmed) "Tap again to delete cloud account" else "Delete account & cloud data",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.Red,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (deleteConfirmArmed) {
                        Text(
                            "CONFIRM",
                            fontFamily = NothingFonts.Mono,
                            color = NothingColors.Red,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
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

    var mode by remember { mutableStateOf(AuthMode.REGISTER) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var localHint by remember { mutableStateOf<String?>(null) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        InteractiveNekoCat(
            forceShades = true,
            areaHeight = 128.dp,
            spriteScaleDp = 3.8.dp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Scroll less, together",
            fontFamily = NothingFonts.Heading,
            color = NothingColors.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.Normal
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "No email, phone, or Google login. Just a unique username and a strong password.",
            fontFamily = NothingFonts.Sans,
            color = NothingColors.GreyDim,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        )

        Spacer(Modifier.height(16.dp))

        NothingSegmentedPill(
            options = AuthMode.entries.map { it.label },
            selectedIndex = AuthMode.entries.indexOf(mode).coerceAtLeast(0),
            onSelect = { idx ->
                mode = AuthMode.entries[idx]
                localHint = null
            }
        )

        Spacer(Modifier.height(14.dp))

        DarkCard(containerColor = NothingColors.Surface1) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { raw ->
                        username = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(20)
                        localHint = null
                    },
                    label = { Text("Username (unique)", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                    prefix = { Text("@", color = NothingColors.White, fontFamily = NothingFonts.Mono, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        keyboardType = KeyboardType.Ascii
                    ),
                    colors = nothingFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == AuthMode.REGISTER) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(28) },
                        label = { Text("Display name (optional)", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                        singleLine = true,
                        colors = nothingFieldColors(),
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
                    label = {
                        Text(
                            if (mode == AuthMode.REGISTER) "Password (10+ chars)" else "Password",
                            fontFamily = NothingFonts.Mono,
                            fontSize = 11.sp
                        )
                    },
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
                                tint = NothingColors.GreyDim
                            )
                        }
                    },
                    colors = nothingFieldColors(),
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
                                !filled -> NothingColors.Surface3
                                strength == 1 -> NothingColors.Red
                                strength == 2 -> NothingColors.Yellow
                                else -> NothingColors.White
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
                                0, 1 -> "WEAK"
                                2 -> "GOOD"
                                else -> "STRONG"
                            },
                            fontFamily = NothingFonts.Mono,
                            color = NothingColors.GreyDim,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                localHint?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = err,
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.Red,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.height(14.dp))

                NothingPillButton(
                    text = when {
                        submitting -> "Please wait…"
                        mode == AuthMode.REGISTER -> "Create account"
                        else -> "Sign in"
                    },
                    style = NothingButtonStyle.PRIMARY_INVERTED,
                    enabled = !submitting && isConfigured,
                    strongHaptic = true,
                    height = 50.dp,
                    onClick = {
                        val userErr = FriendsRules.validateUsername(username)
                        if (userErr != null) {
                            localHint = userErr
                            return@NothingPillButton
                        }
                        if (mode == AuthMode.REGISTER) {
                            val passErr = FriendsRules.validatePassword(password, username)
                            if (passErr != null) {
                                localHint = passErr
                                return@NothingPillButton
                            }
                        } else if (password.isBlank()) {
                            localHint = "Enter your password"
                            return@NothingPillButton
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
                    },
                    modifier = Modifier.fillMaxWidth()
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
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = NothingColors.GreyDim, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Forgot password? Use recovery key",
                            fontFamily = NothingFonts.Sans,
                            color = NothingColors.GreyDim,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = NothingFonts.Sans,
                color = NothingColors.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                subtitle,
                fontFamily = NothingFonts.Mono,
                color = NothingColors.TextDim,
                fontSize = 10.sp
            )
        }
        NothingSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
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
        containerColor = NothingColors.Surface1,
        title = {
            Text(
                "Save Your Recovery Key",
                fontFamily = NothingFonts.Heading,
                color = NothingColors.White,
                fontWeight = FontWeight.Normal
            )
        },
        text = {
            Column {
                Text(
                    "Since NekoNap does not use email or phone login, this key is shown ONLY ONCE and is the sole way to reset a forgotten password.",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.GreyDim,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.HairlineStrong, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = recoveryKey,
                        color = NothingColors.White,
                        fontFamily = NothingFonts.Mono,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy recovery key", tint = NothingColors.White)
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
                        colors = CheckboxDefaults.colors(
                            checkedColor = NothingColors.White,
                            checkmarkColor = NothingColors.Black,
                            uncheckedColor = NothingColors.TextDim
                        )
                    )
                    Text(
                        "I saved this recovery key somewhere safe",
                        fontFamily = NothingFonts.Sans,
                        color = NothingColors.White,
                        fontSize = 12.5.sp
                    )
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
                    "DONE",
                    fontFamily = NothingFonts.Mono,
                    color = if (acknowledged) NothingColors.White else NothingColors.TextMuted,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.0.sp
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
        shape = FriendsSheetShape,
        containerColor = NothingColors.Surface1,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Text(
                "Reset Password",
                fontFamily = NothingFonts.Heading,
                color = NothingColors.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Normal
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Enter your username and one-time recovery key to set a new password.",
                fontFamily = NothingFonts.Sans,
                color = NothingColors.GreyDim,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                label = { Text("Username", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                singleLine = true,
                colors = nothingFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = recoveryKey,
                onValueChange = { recoveryKey = it.uppercase().take(19) },
                label = { Text("Recovery key (MONK-XXXX-XXXX-XXXX)", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                singleLine = true,
                colors = nothingFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("New password (10+ chars)", fontFamily = NothingFonts.Mono, fontSize = 11.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = nothingFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            localErr?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontFamily = NothingFonts.Sans, color = NothingColors.Red, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(18.dp))
            NothingPillButton(
                text = if (submitting) "Resetting…" else "Update password",
                style = NothingButtonStyle.PRIMARY_INVERTED,
                height = 50.dp,
                enabled = !submitting,
                strongHaptic = true,
                onClick = {
                    val uErr = FriendsRules.validateUsername(username)
                    if (uErr != null) {
                        localErr = uErr
                        return@NothingPillButton
                    }
                    val pErr = FriendsRules.validatePassword(newPassword, username)
                    if (pErr != null) {
                        localErr = pErr
                        return@NothingPillButton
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
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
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
    today: LocalDate,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit
) {
    val context = LocalContext.current
    val myByDate = remember(allDays) { allDays.associateBy { LocalDate.ofEpochDay(it.epochDay).toString() } }
    val friendByDate = remember(friend.weekHistory) { friend.weekHistory.associateBy { it.statDate } }
    val dates = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val maxVal = remember(dates, friendByDate, myByDate, myTodayReels, today) {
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
        shape = FriendsSheetShape,
        containerColor = NothingColors.Surface1,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Text(
                friend.profile.displayName.ifBlank { friend.profile.username },
                fontFamily = NothingFonts.Heading,
                color = if (friendInactive) NothingColors.TextMuted else NothingColors.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Normal
            )
            Text(
                if (friendInactive) {
                    buildString {
                        append("INACTIVE")
                        if (lastSeenLabel != null) append(" · ${lastSeenLabel.uppercase()}")
                    }
                } else {
                    "@${friend.profile.username} · ${friend.profile.currentStreak}D STREAK · CAP ${friend.profile.dailyLimit}"
                },
                fontFamily = NothingFonts.Mono,
                color = if (friendInactive) NothingColors.TextMuted else NothingColors.TextDim,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp
            )

            Spacer(Modifier.height(18.dp))
            Text(
                "LAST 7 DAYS",
                fontFamily = NothingFonts.Mono,
                color = NothingColors.TextDim,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(NothingColors.Black)
                    .border(1.dp, NothingColors.Hairline, RoundedCornerShape(18.dp))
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
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(NothingColors.White)
                            )
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .height((74 * theirFrac).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(NothingColors.Red)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            d.dayOfWeek.name.take(1),
                            fontFamily = NothingFonts.Mono,
                            color = if (d == today) NothingColors.White else NothingColors.TextDim,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(7.dp).background(NothingColors.White, RoundedCornerShape(1.5.dp)))
                    Text(
                        "YOU ($myTodayReels / $myDailyLimit)",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.White,
                        fontSize = 9.5.sp,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(7.dp).background(if (friendInactive) NothingColors.TextMuted else NothingColors.Red, RoundedCornerShape(1.5.dp)))
                    Text(
                        if (friendInactive) {
                            "@${friend.profile.username} (INACTIVE)"
                        } else {
                            "@${friend.profile.username} (${friend.todayCount})"
                        },
                        fontFamily = NothingFonts.Mono,
                        color = if (friendInactive) NothingColors.TextMuted else NothingColors.GreyDim,
                        fontSize = 9.5.sp,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }

            if (todayEntry?.igReels != null || todayEntry?.ytReels != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "TODAY'S BREAKDOWN",
                    fontFamily = NothingFonts.Mono,
                    color = NothingColors.TextDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Instagram: ${todayEntry.igReels ?: 0} · YouTube Shorts: ${todayEntry.ytReels ?: 0} · Facebook: ${todayEntry.fbReels ?: 0} · Snapchat: ${todayEntry.snapReels ?: 0} · TikTok: ${todayEntry.tiktokReels ?: 0}",
                    fontFamily = NothingFonts.Sans,
                    color = NothingColors.GreyDim,
                    fontSize = 12.sp,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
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
                        .clip(CircleShape)
                        .background(NothingColors.Black)
                        .border(1.dp, NothingColors.HairlineStrong, CircleShape)
                        .clickable(
                            interactionSource = removeInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context)
                                onRemove()
                            }
                        )
                ) {
                    Text(
                        "REMOVE",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                val blockInteraction = remember { MutableInteractionSource() }
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .expressivePressScale(blockInteraction, 0.96f)
                        .clip(CircleShape)
                        .background(NothingColors.RedSubtle)
                        .border(1.dp, NothingColors.Red.copy(alpha = 0.45f), CircleShape)
                        .clickable(
                            interactionSource = blockInteraction,
                            indication = null,
                            onClick = {
                                performCrispHaptic(context, strong = true)
                                onBlock()
                            }
                        )
                ) {
                    Icon(Icons.Rounded.Block, null, tint = NothingColors.Red, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "BLOCK",
                        fontFamily = NothingFonts.Mono,
                        color = NothingColors.Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun nothingFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NothingColors.White,
    unfocusedBorderColor = NothingColors.Hairline,
    focusedContainerColor = NothingColors.Black,
    unfocusedContainerColor = NothingColors.Black,
    focusedLabelColor = NothingColors.White,
    unfocusedLabelColor = NothingColors.TextDim,
    focusedTextColor = NothingColors.White,
    unfocusedTextColor = NothingColors.White,
    cursorColor = NothingColors.White
)

private fun copyToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}
