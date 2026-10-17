package com.anonymouschat.app.ui.features.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anonymouschat.app.ui.components.BaseContactRow
import com.anonymouschat.app.ui.components.FilterTabBar
import com.anonymouschat.app.ui.components.FilterTabItem
import com.anonymouschat.app.ui.components.FloatingNotification
import com.anonymouschat.app.ui.components.Loading
import com.anonymouschat.app.ui.components.SelectionHeader
import com.anonymouschat.app.ui.components.SelectionMenuItem
import com.anonymouschat.app.ui.components.ViewHeader
import com.anonymouschat.app.ui.theme.AppColors

enum class MessageTab {
    ALL, UNREAD, BLOCKED
}

@Composable
fun MessagesScreen(
    username: String,
    accountId: String,
    isSocketConnected: Boolean,
    onOpenChat: (String) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onShowQr: (String) -> Unit = {},
    onScanQr: (String) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current

    val messagesViewModel: MessagesViewModel = viewModel(factory = MessagesViewModelFactory(context))
    val activeChatsState by messagesViewModel.activeChatsState.collectAsStateWithLifecycle()
    val errorMessage by messagesViewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MessageTab.ALL) }

    var selectedSessionId by remember { mutableStateOf<String?>(null) }

    var confirmationMessage by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmButtonText by remember { mutableStateOf("CONFIRM") }

    val tabs = remember {
        listOf(
            FilterTabItem(MessageTab.ALL, Icons.Rounded.ChatBubbleOutline, "All chats"),
            FilterTabItem(MessageTab.UNREAD, Icons.Rounded.MarkChatUnread, "Unread"),
            FilterTabItem(MessageTab.BLOCKED, Icons.Rounded.Block, "Blocked")
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {

        if (errorMessage != null) {
            FloatingNotification(
                message = errorMessage ?: "",
                onDismiss = { messagesViewModel.clearError() },
                modifier = Modifier.zIndex(2f).align(Alignment.Center)
            )
        }

        if (confirmationMessage != null) {
            FloatingNotification(
                message = confirmationMessage,
                confirmText = confirmButtonText,
                onDismiss = {
                    confirmationMessage = null
                    pendingAction = null
                },
                onConfirm = {
                    pendingAction?.invoke()
                    pendingAction = null
                    confirmationMessage = null
                },
                modifier = Modifier.zIndex(2f).align(Alignment.Center)
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {

            val selectedSession = (activeChatsState as? MessagesUiState.Success)?.allChats
                ?.find { it.peerSessionId == selectedSessionId }

            if (selectedSessionId != null && selectedSession != null) {
                SelectionHeader(
                    selectedCount = 1,
                    onCloseSelection = { selectedSessionId = null },
                    isBlocked = selectedSession.isBlocked,
                    onToggleBlock = {
                        val willBlock = !selectedSession.isBlocked
                        confirmButtonText = if (willBlock) "BLOCK" else "UNBLOCK"
                        confirmationMessage = if (willBlock) {
                            "Are you sure you want to block this contact?"
                        } else {
                            "Are you sure you want to unblock this contact?"
                        }

                        pendingAction = {
                            messagesViewModel.toggleBlock(selectedSession.peerSessionId, selectedSession.isBlocked)
                            selectedSessionId = null
                        }
                    },
                    menuItems = listOf(
                        SelectionMenuItem(
                            text = "Clear chat history",
                            icon = Icons.Rounded.DeleteSweep,
                            isDestructive = true,
                            onClick = {
                                confirmButtonText = "CLEAR"
                                confirmationMessage = "Are you sure you want to clear all chat history with this contact? This action cannot be undone."
                                pendingAction = {
                                    messagesViewModel.clearChatHistory(selectedSession.peerSessionId)
                                    selectedSessionId = null
                                }
                            }
                        )
                    )
                )
            } else {
                ViewHeader(
                    username = username,
                    currentSectionTitle = "Messages",
                    accountId = accountId,
                    isSocketConnected = isSocketConnected,
                    showSearch = true,
                    onSearchClick = onOpenSearch,
                    onShowQr = { onShowQr(accountId) },
                    onScanQr = { onScanQr(accountId) },
                    onLogout = { onLogout() },
                )
            }

            Spacer(Modifier.height(12.dp))

            FilterTabBar(
                tabs = tabs,
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (val state = activeChatsState) {
                    is MessagesUiState.Loading -> {
                        Loading(
                            visible = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    is MessagesUiState.Success -> {

                        val rawList = when (selectedTab) {
                            MessageTab.ALL, MessageTab.UNREAD -> state.allChats
                            MessageTab.BLOCKED -> state.blockedChats
                        }

                        val chatDataList = rawList.map { session ->
                            val unreadFlow = remember(session.peerSessionId) {
                                messagesViewModel.observeUnreadCount(session.peerSessionId)
                            }
                            val lastMsgFlow = remember(session.peerSessionId) {
                                messagesViewModel.observeLastMessage(session.peerSessionId)
                            }

                            val unreadCount by unreadFlow.collectAsStateWithLifecycle(initialValue = 0)
                            val lastMessage by lastMsgFlow.collectAsStateWithLifecycle(initialValue = null)

                            Triple(session, unreadCount, lastMessage)
                        }

                        val filteredList = if (selectedTab == MessageTab.UNREAD) {
                            chatDataList.filter { it.second > 0 }
                        } else {
                            chatDataList
                        }

                        if (filteredList.isEmpty()) {
                            EmptyStateMessage(selectedTab)
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                itemsIndexed(
                                    items = filteredList,
                                    key = { _, (session, _, _) -> session.peerSessionId }
                                ) { index, (session, unreadCount, lastMessage) ->

                                    val isSelected = selectedSessionId == session.peerSessionId

                                    Column {
                                        val displayTitle = session.alias.ifBlank {
                                            val shortId = if (session.peerSessionId.length > 8) session.peerSessionId.take(6) else session.peerSessionId
                                            "Anonymous #$shortId"
                                        }

                                        val rawSubtitle = when {
                                            session.isBlocked -> "Blocked contact"
                                            lastMessage == null -> ""
                                            lastMessage.isOutgoing -> "You: ${lastMessage.content}"
                                            else -> lastMessage.content
                                        }

                                        val displaySubtitle = if (rawSubtitle.length > 35) {
                                            "${rawSubtitle.take(35)}..."
                                        } else {
                                            rawSubtitle
                                        }

                                        BaseContactRow(
                                            title = displayTitle,
                                            subtitle = displaySubtitle,
                                            contactId = session.peerSessionId,
                                            unreadCount = unreadCount,
                                            isFavorite = session.isFavorite,
                                            isBlocked = session.isBlocked,
                                            isSelected = isSelected,
                                            onRowClick = {
                                                if (selectedSessionId != null) {
                                                    selectedSessionId = if (isSelected) null else session.peerSessionId
                                                } else {
                                                    onOpenChat(session.peerSessionId)
                                                }
                                            },
                                            onRowLongClick = {
                                                selectedSessionId = session.peerSessionId
                                            }
                                        )

                                        if (index < filteredList.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 76.dp, end = 24.dp),
                                                thickness = 0.5.dp,
                                                color = Color.White.copy(alpha = 0.08f)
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
    }
}

@Composable
private fun EmptyStateMessage(tab: MessageTab) {
    val message = when (tab) {
        MessageTab.ALL -> "No active conversations"
        MessageTab.UNREAD -> "No unread messages"
        MessageTab.BLOCKED -> "No blocked contacts"
    }
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            color = Color.White.copy(0.5f),
            fontSize = 15.sp
        )
    }
}