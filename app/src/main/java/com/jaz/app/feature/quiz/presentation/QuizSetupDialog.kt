package com.jaz.app.feature.quiz.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaz.app.R
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType

@Composable
fun QuizSetupDialog(
    isGenerating: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (Set<QuizQuestionType>) -> Unit
) {
    var selectedTypes by remember { mutableStateOf(setOf(QuizQuestionType.MULTIPLE_CHOICE)) }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        title = { Text(stringResource(R.string.quiz_setup_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.quiz_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium
                )
                QuizQuestionType.entries.forEach { type ->
                    val checked = type in selectedTypes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = !isGenerating,
                            onCheckedChange = { isChecked ->
                                selectedTypes = if (isChecked) {
                                    selectedTypes + type
                                } else {
                                    selectedTypes - type
                                }
                            }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(type.labelRes))
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedTypes) },
                enabled = selectedTypes.isNotEmpty() && !isGenerating
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.quiz_setup_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isGenerating) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
