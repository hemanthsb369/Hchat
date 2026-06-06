package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import com.example.crypto.CryptoUtils
import com.example.data.ChatMessageEntity
import com.example.data.FriendEntity
import com.example.data.SystemKeyEntity
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CipherAmber
import com.example.ui.theme.CryptGreen
import com.example.ui.theme.PolishText
import com.example.ui.theme.PolishTextMuted
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SecurityBlue
import com.example.ui.theme.ShieldDark
import com.example.ui.theme.SurfaceDark
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val friends by viewModel.friends.collectAsState()
    val activeFriend by viewModel.selectedFriend.collectAsState()
    val messages by viewModel.activeMessages.collectAsState()
    val selfKeyEntity by viewModel.selfKeyPair.collectAsState()
    val isDecryptedGlobal by viewModel.isDecryptionActive.collectAsState()
    val isPerformingHandshake by viewModel.isPerformingHandshake.collectAsState()
    val selectedMediaType by viewModel.selectedMediaType.collectAsState()
    val selectedMediaPayload by viewModel.selectedMediaPayload.collectAsState()

    var textInput by remember { mutableStateOf("") }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showKeysInfoDialog by remember { mutableStateOf(false) }
    var isMobileSettingsOpen by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Auto-scroll to bottom of messages
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ShieldDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val width = maxWidth
        val isTablet = width >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // SIDEBAR: Friends list (Only on Tablet/Desktop, otherwise toggled or embedded)
            if (isTablet) {
                SidebarContent(
                    friends = friends,
                    activeFriend = activeFriend,
                    onFriendSelected = { viewModel.selectFriend(it) },
                    onAddFriendClicked = { showAddFriendDialog = true },
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                        .border(1.dp, BorderSlate, RoundedCornerShape(0.dp))
                )
            }

            // MAIN AREA: Active secure chat screen
            if (activeFriend == null) {
                // Empty state
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Encrypted State",
                            tint = CryptGreen.copy(alpha = 0.5f),
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "SilentChat Encrypted Sandbox",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = PolishText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Add a contact to begin a zero-knowledge encrypted messaging session.",
                            fontSize = 14.sp,
                            color = PolishTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 320.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { showAddFriendDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CryptGreen),
                            modifier = Modifier.testTag("add_friend_empty_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add contact")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Secure Add Contact")
                        }
                    }
                }
            } else {
                val friend = activeFriend!!
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Chat header with encryption status banner
                    ChatHeader(
                        friend = friend,
                        isDecrypted = isDecryptedGlobal,
                        onToggleDecryption = { viewModel.toggleDecryption() },
                        onHandshakeClicked = { viewModel.triggerSecureHandshake(friend) },
                        onKeysInfoClicked = { showKeysInfoDialog = true },
                        onBackClicked = {
                            if (!isTablet) {
                                isMobileSettingsOpen = true
                            }
                        },
                        isTablet = isTablet,
                        onDeleteFriendClicked = { viewModel.deleteCurrentFriend(friend.id) }
                    )

                    // Encryption handshaking progress simulator
                    AnimatedVisibility(
                        visible = isPerformingHandshake,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        HandshakeProgressBanner()
                    }

                    // Security telemetry bar (Self RSA Keys & Fingerprint Summary)
                    selfKeyEntity?.let { selfKeys ->
                        TelemetryBar(selfKeys = selfKeys, activeFriendKey = friend.publicKeyPem)
                    }

                    // Messages sandbox list area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages) { message ->
                                ChatMessageBubble(
                                    message = message,
                                    isDecryptionActive = isDecryptedGlobal,
                                    friend = friend
                                )
                            }
                        }

                        // Floating Badge indicating decryption view toggle
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                        ) {
                            Surface(
                                color = if (isDecryptedGlobal) SafeEmerald.copy(alpha = 0.15f) else CipherAmber.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, if (isDecryptedGlobal) SafeEmerald else CipherAmber),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .clickable { viewModel.toggleDecryption() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isDecryptedGlobal) Icons.Default.Check else Icons.Default.Lock,
                                        contentDescription = "Decryption status",
                                        tint = if (isDecryptedGlobal) CryptGreen else CipherAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isDecryptedGlobal) "CLEAR CHAT ON" else "WIRE CIPHER ON",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDecryptedGlobal) CryptGreen else CipherAmber,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    // Media upload selected attachment box
                    if (selectedMediaType != null && selectedMediaPayload != null) {
                        MediaAttachmentPreviewCard(
                            type = selectedMediaType!!,
                            payload = selectedMediaPayload!!,
                            onClear = { viewModel.clearMedia() }
                        )
                    }

                    // Bottom message composer area
                    ComposerArea(
                        textInput = textInput,
                        onTextChange = { textInput = it },
                        onSend = {
                            viewModel.sendMessage(textInput)
                            textInput = ""
                        },
                        onSelectMediaOption = { type, payload ->
                            viewModel.selectMedia(type, payload)
                        },
                        isAttachmentSelected = selectedMediaType != null
                    )
                }

                // If mobile screen, optionally show mobile list / settings panel as drawer
                if (!isTablet && isMobileSettingsOpen) {
                    Dialog(onDismissRequest = { isMobileSettingsOpen = false }) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.85f),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Encrypted Directories",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = PolishText
                                    )
                                    IconButton(onClick = { isMobileSettingsOpen = false }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close switcher", tint = PolishTextMuted)
                                    }
                                }
                                Divider(color = BorderSlate)
                                SidebarContent(
                                    friends = friends,
                                    activeFriend = activeFriend,
                                    onFriendSelected = {
                                        viewModel.selectFriend(it)
                                        isMobileSettingsOpen = false
                                    },
                                    onAddFriendClicked = {
                                        showAddFriendDialog = true
                                        isMobileSettingsOpen = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal DIALOG: Add Friend
    if (showAddFriendDialog) {
        var friendNameInput by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAddFriendDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, BorderSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "🔒 Establish SECURE-E2EE Link",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = PolishText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Enter your friend's directory identifier. This initiates standard RSA authenticated handshakes and derives dynamic symmetric keys automatically.",
                        fontSize = 13.sp,
                        color = PolishTextMuted
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = friendNameInput,
                        onValueChange = { friendNameInput = it },
                        label = { Text("Display Name", color = PolishTextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CryptGreen,
                            unfocusedBorderColor = BorderSlate,
                            focusedTextColor = PolishText,
                            unfocusedTextColor = PolishTextMuted
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friend_name_input")
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showAddFriendDialog = false }) {
                            Text("Reject Link", color = PolishTextMuted)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.addNewFriend(friendNameInput)
                                showAddFriendDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CryptGreen),
                            modifier = Modifier.testTag("confirm_add_friend_btn")
                        ) {
                            Text("Deploy Handshake", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Modal DIALOG: Hardware Cryptography details
    if (showKeysInfoDialog) {
        Dialog(onDismissRequest = { showKeysInfoDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, BorderSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔐 Active Security Ledger",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = PolishText
                        )
                        IconButton(onClick = { showKeysInfoDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close details", tint = PolishTextMuted)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Cryptography Details",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = CryptGreen,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• RSA-2048: Asymmetric identity validation key ensures only the verified target friend can decrypt session secret packages.\n\n" +
                               "• AES-GCM-256: Symmetric payload cipher blocks secure individual chat logs with robust 128-bit authentication tagging (Integrity validation).\n\n" +
                               "• PERFECT FORWARD SECRECY: Dynamic session keys can be rolled seamlessly at any time. Past message blocks remain insulated against prospective intrusions.",
                        fontSize = 12.sp,
                        color = PolishTextMuted
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Dynamic Key Roll Status",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = CryptGreen,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    activeFriend?.let { friend ->
                        Text(
                            text = "Connected Friend: ${friend.displayName}\n" +
                                   "Session AES Spec: Secure AES-GCM (Hex Encoded Local Seed)\n" +
                                   "AES Hash: ${CryptoUtils.sha256Fingerprint(friend.symmetricKeyBase64)}\n" +
                                   "RSA Remote SHA: ${CryptoUtils.sha256Fingerprint(friend.publicKeyPem)}",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = PolishText
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { showKeysInfoDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = CryptGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Audit Complete", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// Side contact list content reusable layout
@Composable
fun SidebarContent(
    friends: List<FriendEntity>,
    activeFriend: FriendEntity?,
    onFriendSelected: (FriendEntity) -> Unit,
    onAddFriendClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(ShieldDark)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Secure Links",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = CryptGreen,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 4.dp)
            )
            IconButton(
                onClick = onAddFriendClicked,
                modifier = Modifier
                    .size(28.dp)
                    .background(CryptGreen.copy(alpha = 0.15f), CircleShape)
                    .testTag("add_friend_sidebar")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Quick link",
                    tint = CryptGreen,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Divider(color = BorderSlate, modifier = Modifier.padding(bottom = 8.dp))

        if (friends.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    "No links generated",
                    fontSize = 12.sp,
                    color = PolishTextMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(friends) { friend ->
                    val isSelected = activeFriend?.id == friend.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) SurfaceDark else Color.Transparent
                        ),
                        border = if (isSelected) BorderStroke(1.dp, CryptGreen.copy(alpha = 0.5f)) else null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onFriendSelected(friend) }
                            .testTag("friend_item_${friend.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                  .size(36.dp)
                                  .background(Color(friend.avatarColor), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = friend.displayName.take(1).uppercase(),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = friend.displayName,
                                    color = PolishText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Canvas(modifier = Modifier.size(6.dp)) {
                                        drawCircle(color = CryptGreen)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = CryptoUtils.sha256Fingerprint(friend.publicKeyPem),
                                        color = PolishTextMuted,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Active Top Header Composable with key rolling controls
@Composable
fun ChatHeader(
    friend: FriendEntity,
    isDecrypted: Boolean,
    onToggleDecryption: () -> Unit,
    onHandshakeClicked: () -> Unit,
    onKeysInfoClicked: () -> Unit,
    onBackClicked: () -> Unit,
    isTablet: Boolean,
    onDeleteFriendClicked: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isTablet) {
                    IconButton(onClick = onBackClicked, modifier = Modifier.testTag("back_to_settings_btn")) {
                        Icon(Icons.Default.Menu, contentDescription = "Options menu", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(friend.avatarColor), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        friend.displayName.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = friend.displayName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = PolishText
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock",
                            tint = CryptGreen,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "SECURE E2EE SHA",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = CryptGreen,
                            fontSize = 10.sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "• ${CryptoUtils.sha256Fingerprint(friend.publicKeyPem)}",
                            fontFamily = FontFamily.Monospace,
                            color = PolishTextMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                // Interactive control icons
                IconButton(onClick = onKeysInfoClicked, modifier = Modifier.testTag("key_ledger_btn")) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Crypto Keys spec details",
                        tint = CryptGreen
                    )
                }

                IconButton(onClick = onHandshakeClicked, modifier = Modifier.testTag("handshake_trigger_btn")) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Perfect forward secrecy key roll handshake",
                        tint = CryptGreen
                    )
                }

                IconButton(onClick = onDeleteFriendClicked, modifier = Modifier.testTag("delete_friend_btn")) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Revoke secure connection directory",
                        tint = Color.Red.copy(alpha = 0.8f)
                    )
                }
            }
            Divider(color = BorderSlate)
        }
    }
}

// Security telemetry bar depicting status
@Composable
fun TelemetryBar(selfKeys: SystemKeyEntity, activeFriendKey: String) {
    Surface(
        color = ShieldDark.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val strokeWidth = 1.dp.toPx()
                drawLine(
                    color = BorderSlate,
                    start = Offset(0f, size.height - strokeWidth),
                    end = Offset(size.width, size.height - strokeWidth),
                    strokeWidth = strokeWidth
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "MY_RSA_ID:",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = PolishTextMuted,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = CryptoUtils.sha256Fingerprint(selfKeys.publicKeyPem),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = CryptGreen
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "TARGET_RSA_SPEC:",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = PolishTextMuted,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = CryptoUtils.sha256Fingerprint(activeFriendKey),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = SecurityBlue
                )
            }
        }
    }
}

// Security Handshaking overlay layout
@Composable
fun HandshakeProgressBanner() {
    Surface(
        color = CipherAmber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, CipherAmber.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clip(RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                color = CipherAmber,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "ROLLING CRYPTOGRAPHIC KEYS (Diffie-Hellman Handshake Spec)...",
                    color = CipherAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Generating dynamic ephemeral secret material & signing with active RSA signature.",
                    color = PolishTextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

// Beautiful individual secure message bubble
@Composable
fun ChatMessageBubble(
    message: ChatMessageEntity,
    isDecryptionActive: Boolean,
    friend: FriendEntity
) {
    val clipboardManager = LocalClipboardManager.current
    val isSelf = message.senderId == "self"
    val isSystem = message.senderId == "system"

    if (isSystem) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CipherAmber.copy(alpha = 0.1f)),
                border = BorderStroke(1.dp, CipherAmber.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "System message",
                        tint = CipherAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = message.plainTextCached,
                        fontSize = 11.sp,
                        color = PolishText,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isSelf) Arrangement.End else Arrangement.Start
        ) {
            if (!isSelf) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color(friend.avatarColor), CircleShape)
                        .align(Alignment.Top),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        friend.displayName.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(
                horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Surface(
                    color = if (isSelf) SurfaceDark else BorderSlate,
                    border = BorderStroke(
                        1.dp,
                        if (isSelf) CryptGreen.copy(alpha = 0.4f) else Color.Transparent
                    ),
                    shape = if (isSelf) {
                        RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
                    } else {
                        RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .clickable {
                                clipboardManager.setText(
                                    AnnotatedString(
                                        if (isDecryptionActive) message.plainTextCached else message.cipherText
                                    )
                                )
                            }
                            .padding(12.dp)
                    ) {
                        // If it has secure media payload, render it nicely
                        if (message.mediaType != null && message.mediaPayload != null) {
                            SecureMediaContentBubble(
                                type = message.mediaType,
                                payload = message.mediaPayload,
                                isDecrypted = isDecryptionActive
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        // Text body
                        if (isDecryptionActive) {
                            Text(
                                text = message.plainTextCached,
                                fontSize = 14.sp,
                                color = PolishText
                            )
                        } else {
                            // Render encrypted HEX binary stream
                            Text(
                                text = "CIPHERTEXT: [AES-GCM]\n${message.cipherText.take(48)}...",
                                fontSize = 12.sp,
                                color = CipherAmber,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("encrypted_text_view")
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Encryption Spec Footnote inside individual bubble
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(if (isDecryptionActive) 0f else 1f).widthIn(min = 120.dp)
                        ) {
                            Text(
                                text = if (isDecryptionActive) "AES-256 Verified ✓" else "IV: ${message.ivText.take(8)}...",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (isDecryptionActive) CryptGreen else PolishTextMuted
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "12:12", // Timestamp simplification matches current mock scope
                                fontSize = 8.sp,
                                color = PolishTextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

// Media Attachment previews representation
@Composable
fun MediaAttachmentPreviewCard(
    type: String,
    payload: String,
    onClear: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderSlate),
        shape = RoundedCornerShape(12.dp, 12.dp, 0.dp, 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Attachment preview symbol",
                    tint = CryptGreen,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Encrypted Media Staged",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = PolishText
                    )
                    Text(
                        text = "$type: $payload",
                        fontSize = 10.sp,
                        color = PolishTextMuted,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Clear, contentDescription = "Remove attachment", tint = PolishTextMuted)
            }
        }
    }
}

// Media rendering widget inside chat bubble
@Composable
fun SecureMediaContentBubble(
    type: String,
    payload: String,
    isDecrypted: Boolean
) {
    Surface(
        color = if (isDecrypted) ShieldDark else Color.Black,
        border = BorderStroke(1.dp, if (isDecrypted) CryptGreen.copy(alpha = 0.5f) else BorderSlate),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .widthIn(max = 240.dp)
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isDecrypted) {
                    // Decrypted visual representation
                    Icon(
                        imageVector = if (type == "DOCUMENT") Icons.Default.Build else Icons.Default.Share,
                        contentDescription = "Decrypted asset",
                        tint = CryptGreen,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = type,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = PolishText,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = payload,
                        fontSize = 10.sp,
                        color = PolishTextMuted,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "INTEGRITY VALID (SHA-256 SUCCESS)",
                        fontSize = 8.sp,
                        color = CryptGreen,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    // Encrypted stream representation
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Encrypted binary block logo",
                        tint = CipherAmber,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SECURE MEDIA BLOB",
                        fontSize = 11.sp,
                        color = CipherAmber,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    // Cipher matrix representation
                    Text(
                        text = "01101001 01101110 01110100\n01100101 01100111 01110010",
                        fontSize = 9.sp,
                        color = CipherAmber.copy(alpha = 0.7f),
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// Chat text composer layout
@Composable
fun ComposerArea(
    textInput: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onSelectMediaOption: (String, String) -> Unit,
    isAttachmentSelected: Boolean
) {
    var isMediaMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = SurfaceDark,
        tonalElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Divider(color = BorderSlate)

            // Dynamic Attachments selector drawer
            AnimatedVisibility(
                visible = isMediaMenuExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = ShieldDark,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Stage Secure Multi-Media Encryption",
                            color = CryptGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Secure Schema
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onSelectMediaOption(
                                            "IMAGE",
                                            "SCHEMATIC_CIPHER_BLUEPRINT_v3.bin"
                                        )
                                        isMediaMenuExpanded = false
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = "Blueprint", tint = CryptGreen)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Crypt Schematic", fontSize = 10.sp, color = PolishText, textAlign = TextAlign.Center)
                                }
                            }

                            // Dynamic Coordinate Grid
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onSelectMediaOption(
                                            "DOCUMENT",
                                            "GEO_COORDINATES_ENVELOPE_SEC.json"
                                        )
                                        isMediaMenuExpanded = false
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Coordinates", tint = SecurityBlue)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Secure Map Grid", fontSize = 10.sp, color = PolishText, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            // Standard composition bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { isMediaMenuExpanded = !isMediaMenuExpanded },
                    modifier = Modifier.testTag("attachment_menu_btn")
                ) {
                    Icon(
                        imageVector = if (isMediaMenuExpanded) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Attach security files",
                        tint = CryptGreen
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                TextField(
                    value = textInput,
                    onValueChange = onTextChange,
                    placeholder = {
                        Text(
                            text = if (isAttachmentSelected) "Staged. Enter cipher key description..." else "Draft zero-knowledge secure log...",
                            color = PolishTextMuted,
                            fontSize = 14.sp
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_input_box"),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = SurfaceDark,
                        unfocusedContainerColor = SurfaceDark,
                        focusedTextColor = PolishText,
                        unfocusedTextColor = PolishTextMuted,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Send
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onSend,
                    modifier = Modifier
                        .background(CryptGreen, CircleShape)
                        .testTag("send_msg_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Transmit secure payload message",
                        tint = ShieldDark
                    )
                }
            }
        }
    }
}
