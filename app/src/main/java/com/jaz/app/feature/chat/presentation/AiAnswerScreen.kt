package com.jaz.app.feature.chat.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.jaz.app.R
import com.jaz.app.core.ui.components.AnswerWebView
import com.jaz.app.core.ui.components.MathText
import com.jaz.app.feature.chat.data.AiAnswerSession
import com.jaz.app.feature.quiz.presentation.QuizSetupDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAnswerScreen(
    onNavigateBack: () -> Unit,
    onAskAgain: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    viewModel: AiAnswerViewModel = hiltViewModel()
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val followUp by viewModel.followUp.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(quizState.navigateToQuiz) {
        if (quizState.navigateToQuiz) {
            viewModel.onQuizNavigated()
            onNavigateToQuiz()
        }
    }

    if (quizState.showQuizDialog) {
        QuizSetupDialog(
            isGenerating = quizState.isGeneratingQuiz,
            error = quizState.quizError,
            onDismiss = viewModel::onDismissQuizDialog,
            onConfirm = { types -> viewModel.onGenerateQuiz(types) }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_answer_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    if (session.conversationId != null) {
                        IconButton(onClick = viewModel::onToggleBookmark) {
                            Icon(
                                imageVector = if (session.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (session.isBookmarked) stringResource(R.string.ai_answer_unbookmark) else stringResource(R.string.ai_answer_bookmark)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { QuestionCard(session) }

                if (session.isLoading) {
                    item { LoadingCard() }
                } else if (session.error != null) {
                    item { ErrorCard(session.error!!) }
                } else if (session.answer != null) {
                    item { AnswerWebView(answer = session.answer!!, modifier = Modifier.fillMaxWidth()) }
                    item { PracticeQuizCard(onStartQuiz = viewModel::onOpenQuizDialog) }
                    if (session.followUpHistory.isNotEmpty()) {
                        item { HorizontalDivider(); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.ai_answer_follow_up_section), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(session.followUpHistory) { (q, a) -> FollowUpItem(question = q, answer = a) }
                    }
                    if (followUp.isLoading) {
                        item { LoadingCard(message = stringResource(R.string.ai_answer_follow_up_loading)) }
                    }
                }
            }
            if (session.answer != null) {
                FollowUpInputBar(
                    text = followUp.inputText,
                    onTextChange = viewModel::onFollowUpChange,
                    onSend = viewModel::sendFollowUp,
                    isLoading = followUp.isLoading
                )
            }
        }
    }
}

@Composable
private fun QuestionCard(session: AiAnswerSession) {
    val q = session.question
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = q.text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            when {
                // Ảnh vừa chọn trong session hiện tại (chưa reload từ lịch sử)
                q.imageUri != null -> {
                    AsyncImage(
                        model = q.imageUri,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
                // Ảnh mở lại từ lịch sử: đã tải + giải mã từ Supabase Storage.
                // Coil không hỗ trợ ByteArray làm model trực tiếp nên decode Bitmap thủ công.
                session.decryptedImageBytes != null -> {
                    val bitmap = remember(session.decryptedImageBytes) {
                        session.decryptedImageBytes?.let {
                            android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)
                        }
                    }
                    bitmap?.let {
                        androidx.compose.foundation.Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
                session.isLoadingImage -> {
                    Box(modifier = Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeQuizCard(onStartQuiz: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.ai_answer_quiz_ready_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = stringResource(R.string.ai_answer_quiz_ready_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Button(
                onClick = onStartQuiz,
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.ai_answer_start_quiz))
            }
        }
    }
}

@Composable
private fun FollowUpItem(question: String, answer: String) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // User question bubble
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Card(
                shape = RoundedCornerShape(12.dp, 2.dp, 12.dp, 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Text(text = question, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        // AI answer bubble
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Card(
                shape = RoundedCornerShape(2.dp, 12.dp, 12.dp, 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                MathText(text = answer, modifier = Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun FollowUpInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean
) {
    Surface(shadowElevation = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.ai_answer_follow_up_placeholder)) },
                maxLines = 3,
                shape = RoundedCornerShape(24.dp)
            )
            FilledIconButton(
                onClick = onSend,
                enabled = text.isNotBlank() && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.chat_send))
                }
            }
        }
    }
}

@Composable
private fun LoadingCard(message: String = stringResource(R.string.ai_answer_loading)) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ErrorCard(error: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Text(
            text = error,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

