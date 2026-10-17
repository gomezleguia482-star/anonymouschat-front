package com.anonymouschat.app.ui.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymouschat.app.ui.components.BaseContactRow
import com.anonymouschat.app.ui.components.SearchHeader
import com.anonymouschat.app.ui.components.SearchResultMessageRow
import com.anonymouschat.app.ui.theme.AppColors

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBackClick: () -> Unit,
    onOpenChat: (peerSessionId: String, targetMessageId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val query by viewModel.searchQuery.collectAsState()
    val uiState by viewModel.searchUiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        SearchHeader(
            query = query,
            onQueryChange = viewModel::onQueryChange,
            onBackClick = onBackClick
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            when (val state = uiState) {
                is SearchUiState.Idle -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Type to search contacts or messages",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 14.sp
                        )
                    }
                }

                is SearchUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 1.dp
                        )
                    }
                }

                is SearchUiState.Empty -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No results found for \"$query\"",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 14.sp
                        )
                    }
                }

                is SearchUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        // 👥 SECCIÓN CONTACTOS
                        if (state.contacts.isNotEmpty()) {
                            item {
                                SearchSectionTitle(title = "Chats and contacts")
                            }

                            itemsIndexed(
                                items = state.contacts,
                                key = { _, session -> "contact_${session.peerSessionId}" }
                            ) { index, session ->
                                Column {
                                    val displayTitle = session.alias.ifBlank {
                                        val shortId = if (session.peerSessionId.length > 8) session.peerSessionId.take(6) else session.peerSessionId
                                        "Anonymous #$shortId"
                                    }

                                    BaseContactRow(
                                        title = displayTitle,
                                        subtitle = "Tap to open chat",
                                        contactId = session.peerSessionId,
                                        isFavorite = session.isFavorite,
                                        isBlocked = session.isBlocked,
                                        onRowClick = { onOpenChat(session.peerSessionId, null) }
                                    )

                                    if (index < state.contacts.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 80.dp, end = 25.dp),
                                            thickness = 0.5.dp,
                                            color = Color.White.copy(alpha = 0.1f)
                                        )
                                    }
                                }
                            }
                        }

                        if (state.messages.isNotEmpty()) {
                            item {
                                SearchSectionTitle(title = "Messages")
                            }

                            itemsIndexed(
                                items = state.messages,
                                key = { _, msg -> "msg_${msg.messageId}" }
                            ) { index, msgResult ->
                                Column {
                                    SearchResultMessageRow(
                                        contactTitle = if (!msgResult.contactAlias.isNullOrBlank()) {
                                            msgResult.contactAlias
                                        } else {
                                            "Anonymous (${msgResult.peerSessionId.take(8)})"
                                        },
                                        messageContent = msgResult.content,
                                        isOutgoing = msgResult.isOutgoing,
                                        timestamp = msgResult.timestamp,
                                        onClick = { onOpenChat(msgResult.peerSessionId, msgResult.messageId.toString()) }
                                    )

                                    if (index < state.messages.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 20.dp, end = 25.dp),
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
private fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    )
}