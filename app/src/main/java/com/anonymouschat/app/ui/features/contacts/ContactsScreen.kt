package com.anonymouschat.app.ui.features.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.StarOutline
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ContactTab { ALL, FAVORITES, BLOCKED }

@Composable
fun ContactsScreen(
    username: String,
    accountId: String,
    isSocketConnected: Boolean,
    onOpenChat: (String) -> Unit = {},
    onShowQr: (String) -> Unit = {},
    onScanQr: (String) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: ContactsViewModel = viewModel(factory = ContactsViewModelFactory(context))

    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(ContactTab.ALL) }

    var selectedSessionId by remember { mutableStateOf<String?>(null) }

    var confirmationMessage by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmButtonText by remember { mutableStateOf("CONFIRM") }

    val tabs = remember {
        listOf(
            FilterTabItem(ContactTab.ALL, Icons.Rounded.PeopleOutline, "All contacts"),
            FilterTabItem(ContactTab.FAVORITES, Icons.Rounded.StarOutline, "Favorites"),
            FilterTabItem(ContactTab.BLOCKED, Icons.Rounded.Block, "Blocked")
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {

        if (errorMessage != null) {
            FloatingNotification(
                message = errorMessage!!,
                onDismiss = { viewModel.clearError() },
                modifier = Modifier.zIndex(10f)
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
                modifier = Modifier.zIndex(10f)
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {

            val selectedContact = (contactsState as? ContactsUiState.Success)?.allContacts
                ?.find { it.peerSessionId == selectedSessionId }

            if (selectedSessionId != null && selectedContact != null) {
                SelectionHeader(
                    selectedCount = 1,
                    onCloseSelection = { selectedSessionId = null },
                    isFavorite = selectedContact.isFavorite,
                    onToggleFavorite = {
                        viewModel.toggleFavorite(selectedContact.peerSessionId, selectedContact.isFavorite)
                        selectedSessionId = null
                    },
                    isBlocked = selectedContact.isBlocked,
                    onToggleBlock = {
                        val willBlock = !selectedContact.isBlocked
                        confirmButtonText = if (willBlock) "BLOCK" else "UNBLOCK"
                        confirmationMessage = if (willBlock) {
                            "Are you sure you want to block this contact?"
                        } else {
                            "Are you sure you want to unblock this contact?"
                        }

                        pendingAction = {
                            viewModel.toggleBlock(selectedContact.peerSessionId, selectedContact.isBlocked)
                            selectedSessionId = null
                        }
                    },
                    menuItems = listOf(
                        SelectionMenuItem(
                            text = "Delete contact",
                            icon = Icons.Rounded.Delete,
                            isDestructive = true,
                            onClick = {
                                confirmButtonText = "DELETE"
                                confirmationMessage = "Are you sure you want to delete this contact? This action cannot be undone."
                                pendingAction = {
                                    viewModel.deleteContact(selectedContact.peerSessionId)
                                    selectedSessionId = null
                                }
                            }
                        )
                    )
                )
            } else {
                ViewHeader(
                    username = username,
                    accountId = accountId,
                    currentSectionTitle = "Contacts",
                    isSocketConnected = isSocketConnected,
                    onLogout = { onLogout() },
                    onShowQr = { onShowQr(accountId) },
                    onScanQr = { onScanQr(accountId) },
                )
            }

            Spacer(Modifier.height(8.dp))

            FilterTabBar(
                tabs = tabs,
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )

            Spacer(Modifier.height(8.dp))

            when (val state = contactsState) {
                is ContactsUiState.Loading -> {
                    Loading(
                        visible = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is ContactsUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = state.message,
                            color = Color.Red.copy(alpha = 0.8f),
                            fontSize = 15.sp
                        )
                    }
                }
                is ContactsUiState.Success -> {
                    val filteredSessions = when (selectedTab) {
                        ContactTab.ALL -> state.allContacts
                        ContactTab.FAVORITES -> state.favoriteContacts
                        ContactTab.BLOCKED -> state.blockedContacts
                    }

                    if (filteredSessions.isEmpty()) {
                        EmptyContactsMessage(selectedTab)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            itemsIndexed(
                                items = filteredSessions,
                                key = { _, session -> session.peerSessionId }
                            ) { index, session ->
                                val isSelected = selectedSessionId == session.peerSessionId

                                Column {
                                    val displayTitle = session.alias.ifBlank {
                                        val shortId = if (session.peerSessionId.length > 8) session.peerSessionId.take(6) else session.peerSessionId
                                        "Anonymous #$shortId"
                                    }

                                    val displaySubtitle = formatRelativeTime(session.createdAt)

                                    BaseContactRow(
                                        title = displayTitle,
                                        subtitle = displaySubtitle,
                                        contactId = session.peerSessionId,
                                        isFavorite = session.isFavorite,
                                        isBlocked = session.isBlocked,
                                        isSelected = isSelected,
                                        onRowClick = {
                                            if (selectedSessionId != null) {
                                                selectedSessionId = if (isSelected) null else session.peerSessionId
                                            }
                                        },
                                        onRowLongClick = {
                                            selectedSessionId = session.peerSessionId
                                        },
                                        endContent = {
                                            if (!isSelected && !session.isBlocked) {
                                                IconButton(
                                                    onClick = { onOpenChat(session.peerSessionId) },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ChatBubbleOutline,
                                                        contentDescription = "Open Chat",
                                                        tint = Color.White.copy(alpha = 0.8f),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )

                                    if (index < filteredSessions.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 80.dp, end = 25.dp),
                                            thickness = 0.5.dp,
                                            color = Color.White.copy(alpha = 0.1f)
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

@Composable
private fun EmptyContactsMessage(tab: ContactTab) {
    val message = when (tab) {
        ContactTab.ALL -> "No contacts found"
        ContactTab.FAVORITES -> "No favorite contacts"
        ContactTab.BLOCKED -> "No blocked contacts"
    }
    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
        Text(text = message, color = Color.White.copy(0.5f), fontSize = 15.sp)
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0) return "Unknown"
    val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return sdf.format(Date(timestamp))
}