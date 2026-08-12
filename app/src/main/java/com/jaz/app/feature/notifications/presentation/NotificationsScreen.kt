package com.jaz.app.feature.notifications.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.jaz.app.R
import com.jaz.app.core.ui.components.ErrorDialog
import com.jaz.app.feature.notifications.domain.model.NotificationItem
import com.jaz.app.feature.notifications.domain.model.NotificationType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Màn "Thông báo": nhắc xem lại câu đã đánh dấu, cảnh báo lỗi lặp lại theo môn học/chủ đề,
 * và tin nhắn tạo động lực dựa trên hoạt động học tập. Danh sách được tính lại mỗi lần mở
 * màn hình, không lưu trạng thái đã đọc.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onNavigateToAnswer: () -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.navigateToAnswer) {
        if (state.navigateToAnswer) {
            viewModel.onNavigated()
            onNavigateToAnswer()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.notifications_title)) }) }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            state.isEmpty -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Default.NotificationsNone,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.notifications_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.mistakeWarnings.isNotEmpty()) {
                        item { SectionHeader(stringResource(R.string.notifications_section_mistakes)) }
                        items(state.mistakeWarnings) { NotificationCard(item = it, onClick = {}) }
                    }
                    if (state.bookmarkReminders.isNotEmpty()) {
                        item { SectionHeader(stringResource(R.string.notifications_section_bookmarks)) }
                        items(state.bookmarkReminders) { notif ->
                            NotificationCard(
                                item = notif,
                                onClick = {
                                    notif.bookmarkedItem?.let(viewModel::onOpenBookmarkedItem)
                                }
                            )
                        }
                    }
                    if (state.motivationalMessages.isNotEmpty()) {
                        item { SectionHeader(stringResource(R.string.notifications_section_motivation)) }
                        items(state.motivationalMessages) { NotificationCard(item = it, onClick = {}) }
                    }
                }
            }
        }
    }

    state.error?.let { error ->
        ErrorDialog(message = error, onDismiss = viewModel::clearError)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun NotificationCard(item: NotificationItem, onClick: () -> Unit) {
    val (icon, tint) = when (item.type) {
        NotificationType.BOOKMARK_REMINDER -> Icons.Default.Bookmark to MaterialTheme.colorScheme.primary
        NotificationType.MISTAKE_WARNING -> Icons.Default.WarningAmber to MaterialTheme.colorScheme.error
        NotificationType.MOTIVATION -> Icons.Default.Celebration to MaterialTheme.colorScheme.tertiary
    }
    val containerColor = when (item.type) {
        NotificationType.MISTAKE_WARNING -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon as ImageVector, contentDescription = null, tint = tint)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(item.message, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = formatNotificationDate(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatNotificationDate(timestamp: Long): String =
    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(timestamp))
