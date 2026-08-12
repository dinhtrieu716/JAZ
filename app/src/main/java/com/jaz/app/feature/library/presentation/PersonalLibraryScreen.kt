package com.jaz.app.feature.library.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.jaz.app.R
import com.jaz.app.core.ui.components.MathText
import com.jaz.app.feature.chat.domain.model.AiConversationHistory
import com.jaz.app.feature.chat.domain.model.Subject
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType
import com.jaz.app.feature.quiz.domain.model.QuizRecapEntry
import com.jaz.app.feature.quiz.domain.repository.QuizResultHistory
import com.jaz.app.feature.quiz.presentation.QuizSetupDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Màn "Thư viện cá nhân": tập hợp toàn bộ lịch sử câu hỏi Ask AI của học sinh.
 * Cho phép tìm kiếm câu hỏi cũ, lọc theo môn học, đánh dấu câu trả lời quan trọng,
 * và gợi ý ôn tập dựa trên chủ đề hay được hỏi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalLibraryScreen(
    onNavigateToAnswer: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    viewModel: PersonalLibraryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.navigateToAnswer) {
        if (state.navigateToAnswer) {
            viewModel.onNavigated()
            onNavigateToAnswer()
        }
    }

    LaunchedEffect(state.navigateToQuiz) {
        if (state.navigateToQuiz) {
            viewModel.onQuizNavigated()
            onNavigateToQuiz()
        }
    }

    // Tải lại lịch sử câu hỏi + lịch sử quiz mỗi khi màn hình được quay lại
    // (VD: sau khi làm xong 1 bài quiz ở màn QuizScreen rồi back về đây).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (state.showQuizDialog) {
        QuizSetupDialog(
            isGenerating = state.isGeneratingQuiz,
            error = state.quizError,
            onDismiss = viewModel::onDismissQuizDialog,
            onConfirm = { types -> viewModel.onGenerateQuiz(types) }
        )
    }

    state.selectedQuizResult?.let { result ->
        QuizResultDetailDialog(
            result = result,
            onDismiss = viewModel::onDismissQuizResultDetail
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.library_title)) }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isOffline) {
                item {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                stringResource(R.string.library_offline_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
            state.suggestedTopic?.let { topic ->
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text(
                                    text = stringResource(R.string.library_suggest_prefix, topic),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Button(
                                onClick = viewModel::onOpenQuizDialog,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.library_create_quiz_btn))
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.subjectFilter == null,
                        onClick = { viewModel.onSubjectFilterChange(null) },
                        label = { Text(stringResource(R.string.library_filter_all)) }
                    )
                    Subject.entries.forEach { s ->
                        FilterChip(
                            selected = state.subjectFilter == s,
                            onClick = { viewModel.onSubjectFilterChange(if (state.subjectFilter == s) null else s) },
                            label = { Text(stringResource(s.labelRes)) }
                        )
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = state.selectedTab.ordinal) {
                    Tab(
                        selected = state.selectedTab == LibraryTab.QUESTIONS,
                        onClick = { viewModel.onTabSelected(LibraryTab.QUESTIONS) },
                        text = { Text(stringResource(R.string.library_tab_questions)) }
                    )
                    Tab(
                        selected = state.selectedTab == LibraryTab.QUIZZES,
                        onClick = { viewModel.onTabSelected(LibraryTab.QUIZZES) },
                        text = { Text(stringResource(R.string.library_tab_quizzes)) }
                    )
                }
            }

            when (state.selectedTab) {
                LibraryTab.QUESTIONS -> {
                    when {
                        state.isLoading -> {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                        state.filteredItems.isEmpty() -> {
                            item {
                                Text(
                                    text = stringResource(R.string.library_empty_questions),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        }
                        else -> {
                            items(state.filteredItems) { item ->
                                HistoryItemCard(
                                    item = item,
                                    onClick = { viewModel.onSelectHistoryItem(item) },
                                    onToggleBookmark = { viewModel.onToggleBookmark(item) }
                                )
                            }
                        }
                    }
                }
                LibraryTab.QUIZZES -> {
                    if (state.filteredQuizResults.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.library_empty_quizzes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(state.filteredQuizResults) { result ->
                            QuizResultItemCard(
                                result = result,
                                onClick = { viewModel.onSelectQuizResult(result) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    item: AiConversationHistory,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(item.subject.labelRes), style = MaterialTheme.typography.labelSmall) })
                    Text(formatHistoryDate(item.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = item.answer.summary.ifBlank { item.questionText },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleBookmark, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (item.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Đánh dấu",
                    tint = if (item.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatHistoryDate(timestamp: Long): String =
    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(timestamp))

@Composable
private fun QuizResultItemCard(result: QuizResultHistory, onClick: () -> Unit) {
    val percent = if (result.totalQuestions > 0) {
        (result.correctCount * 100 / result.totalQuestions)
    } else 0
    val scoreColor = when {
        percent >= 80 -> MaterialTheme.colorScheme.primary
        percent >= 50 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.Quiz, contentDescription = null, tint = scoreColor)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(result.subject.labelRes), style = MaterialTheme.typography.labelSmall) })
                    Text(formatHistoryDate(result.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = result.topic.ifBlank { stringResource(R.string.library_quiz_default_topic) },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (result.questionTypes.isNotEmpty()) {
                    Text(
                        text = result.questionTypes.map { stringResource(it.labelRes) }.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = stringResource(R.string.quiz_score_format, result.correctCount, result.totalQuestions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scoreColor
            )
        }
    }
}

@Composable
private fun QuizResultDetailDialog(
    result: QuizResultHistory,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = result.topic.ifBlank { stringResource(R.string.library_quiz_default_topic) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(result.subject.labelRes), style = MaterialTheme.typography.labelSmall) })
                            Text(
                                text = formatHistoryDate(result.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.quiz_score_format, result.correctCount, result.totalQuestions),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.dialog_close))
                    }
                }
                HorizontalDivider()

                if (result.entries.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.library_quiz_no_detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(result.entries) { index, entry ->
                            QuizRecapEntryCard(index = index + 1, entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizRecapEntryCard(index: Int, entry: QuizRecapEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isCorrect) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (entry.isCorrect) Icons.Default.Check else Icons.Default.Close,
                    contentDescription = null,
                    tint = if (entry.isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(entry.type.labelRes), style = MaterialTheme.typography.labelSmall) })
            }
            MathText(
                text = "$index. ${entry.questionText}",
                textColor = MaterialTheme.colorScheme.onSurface,
                fontSize = 15,
                modifier = Modifier.fillMaxWidth()
            )

            if (entry.type == QuizQuestionType.MULTIPLE_CHOICE && entry.options.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    entry.options.forEach { option ->
                        val letter = option.trim().firstOrNull()?.uppercase() ?: ""
                        val isUserChoice = letter.equals(entry.userAnswer.trim(), ignoreCase = true)
                        val isCorrectChoice = letter.equals(entry.correctAnswer.trim(), ignoreCase = true)
                        val optionColor = when {
                            isCorrectChoice -> MaterialTheme.colorScheme.primary
                            isUserChoice && !isCorrectChoice -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        MathText(
                            text = if (isUserChoice) "▶ $option" else option,
                            textColor = optionColor,
                            fontSize = 13,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.library_your_answer_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (entry.isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    MathText(
                        text = entry.userAnswer.ifBlank { stringResource(R.string.library_no_answer) },
                        textColor = if (entry.isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontSize = 13,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!entry.isCorrect) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.quiz_correct_answer_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MathText(
                            text = entry.correctAnswer,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (entry.explanation.isNotBlank()) {
                MathText(
                    text = entry.explanation,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
