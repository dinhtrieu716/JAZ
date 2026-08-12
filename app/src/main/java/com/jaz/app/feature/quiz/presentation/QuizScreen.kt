package com.jaz.app.feature.quiz.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.jaz.app.R
import com.jaz.app.core.ui.components.MathText
import com.jaz.app.feature.quiz.domain.model.QuizAnswerState
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType

/** Màn làm quiz ôn tập: hiển thị từng câu hỏi, chấm điểm và tổng kết kết quả. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    onNavigateBack: () -> Unit,
    viewModel: QuizViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.quiz?.let { stringResource(R.string.quiz_screen_title, it.topic) } ?: stringResource(R.string.quiz_screen_title_default)) },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.onFinishAndClear()
                        onNavigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.quiz == null -> {
                    Text(
                        text = stringResource(R.string.quiz_no_quiz),
                        modifier = Modifier.padding(24.dp).align(Alignment.Center),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                state.isFinished -> {
                    QuizResultContent(
                        state = state,
                        onFinish = {
                            viewModel.onFinishAndClear()
                            onNavigateBack()
                        }
                    )
                }
                else -> {
                    QuizQuestionContent(state = state, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun QuizQuestionContent(state: QuizUiState, viewModel: QuizViewModel) {
    val answerState = state.currentAnswer ?: return
    val question = answerState.question

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.quiz_question_counter, state.currentIndex + 1, state.answers.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LinearProgressIndicator(
            progress = (state.currentIndex + 1f) / state.answers.size,
            modifier = Modifier.fillMaxWidth()
        )

        // Nội dung câu hỏi cuộn được riêng, để nút hành động luôn cố định và thấy được
        // ở cuối màn hình dù câu hỏi/giải thích dài (tránh bị đẩy khuất khỏi màn hình).
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(question.type.labelRes)) })
                MathText(
                    text = question.questionText,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    fontSize = 17,
                    modifier = Modifier.fillMaxWidth()
                )

                when (question.type) {
                    QuizQuestionType.MULTIPLE_CHOICE -> {
                        question.options.forEach { option ->
                            val letter = option.trim().firstOrNull()?.uppercase() ?: ""
                            val selected = answerState.userAnswer.trim().equals(letter, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        enabled = !answerState.isSubmitted,
                                        onClick = { viewModel.onAnswerChange(letter) }
                                    )
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selected, onClick = null, enabled = !answerState.isSubmitted)
                                Spacer(Modifier.width(8.dp))
                                MathText(
                                    text = option,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    QuizQuestionType.SHORT_ANSWER, QuizQuestionType.FILL_IN_BLANK -> {
                        OutlinedTextField(
                            value = answerState.userAnswer,
                            onValueChange = viewModel::onAnswerChange,
                            enabled = !answerState.isSubmitted,
                            placeholder = {
                                Text(
                                    if (question.type == QuizQuestionType.FILL_IN_BLANK) stringResource(R.string.quiz_fill_placeholder) else stringResource(R.string.quiz_short_answer_placeholder)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (answerState.isSubmitted) {
                    val correct = answerState.isCorrect
                    val feedbackColor = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (correct) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            tint = feedbackColor
                        )
                        if (correct) {
                            Text(
                                text = stringResource(R.string.quiz_correct),
                                color = feedbackColor,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.quiz_incorrect),
                                color = feedbackColor,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            MathText(
                                text = question.correctAnswer,
                                textColor = feedbackColor,
                                fontSize = 15,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (question.explanation.isNotBlank()) {
                        MathText(
                            text = question.explanation,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        }

        if (!answerState.isSubmitted) {
            Button(
                onClick = viewModel::onSubmitCurrent,
                enabled = answerState.userAnswer.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.quiz_check)) }
        } else {
            Button(onClick = viewModel::onNext, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.currentIndex + 1 >= state.answers.size) stringResource(R.string.quiz_see_result) else stringResource(R.string.quiz_next_question))
            }
        }
    }
}

@Composable
private fun QuizResultContent(state: QuizUiState, onFinish: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.quiz_correct_answers, state.correctCount, state.answers.size),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = stringResource(R.string.quiz_correct_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.answers) { answer -> QuizRecapItem(answer) }
        }

        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.quiz_done))
        }
    }
}

@Composable
private fun QuizRecapItem(answer: QuizAnswerState) {
    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (answer.isCorrect) Icons.Default.Check else Icons.Default.Close,
                contentDescription = null,
                tint = if (answer.isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Column(modifier = Modifier.weight(1f)) {
                MathText(
                    text = answer.question.questionText,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.quiz_correct_answer_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MathText(
                        text = answer.question.correctAnswer,
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
