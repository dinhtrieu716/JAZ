package com.jaz.app.feature.chat.presentation

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.jaz.app.core.ui.components.ImagePickerBottomSheet
import androidx.compose.ui.res.stringResource
import com.jaz.app.R
import com.jaz.app.feature.chat.domain.model.EducationLevel
import com.jaz.app.feature.chat.domain.model.ExplanationStyle
import com.jaz.app.feature.chat.domain.model.Subject
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskAiScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAnswer: () -> Unit,
    viewModel: AskAiViewModel = hiltViewModel()
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showImagePicker by remember { mutableStateOf(false) }

    LaunchedEffect(form.navigateToAnswer) {
        if (form.navigateToAnswer) {
            viewModel.onNavigated()
            onNavigateToAnswer()
        }
    }

    val cameraUri = remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.onImageSelected(it) } }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success -> if (success) viewModel.onImageSelected(cameraUri.value) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera(context, cameraUri, cameraLauncher)
    }

    val galleryPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) galleryLauncher.launch("image/*") }

    if (showImagePicker) {
        ImagePickerBottomSheet(
            onDismiss = { showImagePicker = false },
            onGalleryClick = {
                val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    Manifest.permission.READ_MEDIA_IMAGES
                else Manifest.permission.READ_EXTERNAL_STORAGE
                galleryPermissionLauncher.launch(perm)
            },
            onCameraClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ask_ai_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            QuestionInputSection(
                text = form.questionText,
                onTextChange = viewModel::onQuestionChange,
                imageUri = form.imageUri,
                onClearImage = viewModel::clearImage,
                onUploadImageClick = { showImagePicker = true }
            )
            SubjectDropdown(selected = form.subject, onSelect = viewModel::onSubjectChange)
            EducationLevelDropdown(selected = form.educationLevel, onSelect = viewModel::onEducationLevelChange)
            ExplanationStyleSelector(selected = form.explanationStyle, onSelect = viewModel::onStyleChange)
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { viewModel.askQuestion(context) },
                enabled = form.questionText.isNotBlank() && !form.isSubmitting,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (form.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (form.isSubmitting) stringResource(R.string.ask_ai_processing) else stringResource(R.string.ask_ai_submit), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun launchCamera(
    context: Context,
    uriHolder: MutableState<Uri?>,
    launcher: androidx.activity.result.ActivityResultLauncher<Uri>
) {
    val dir = File(context.cacheDir, "camera_images").also { it.mkdirs() }
    val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    uriHolder.value = uri
    launcher.launch(uri)
}

@Composable
private fun QuestionInputSection(
    text: String,
    onTextChange: (String) -> Unit,
    imageUri: Uri?,
    onClearImage: () -> Unit,
    onUploadImageClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.ask_ai_question_label), style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = { Text(stringResource(R.string.ask_ai_question_placeholder)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
            maxLines = 8,
            shape = RoundedCornerShape(12.dp)
        )
        if (imageUri != null) {
            Box(modifier = Modifier.size(100.dp)) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                IconButton(
                    onClick = onClearImage,
                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.ask_ai_remove_image), tint = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            TextButton(
                onClick = onUploadImageClick,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.ask_ai_upload_image))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectDropdown(selected: Subject, onSelect: (Subject) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.ask_ai_subject_label), style = MaterialTheme.typography.labelLarge)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = stringResource(selected.labelRes), onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(), shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                Subject.entries.forEach { s ->
                    DropdownMenuItem(text = { Text(stringResource(s.labelRes)) }, onClick = { onSelect(s); expanded = false })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EducationLevelDropdown(selected: EducationLevel, onSelect: (EducationLevel) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.ask_ai_edu_level_label), style = MaterialTheme.typography.labelLarge)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = stringResource(selected.labelRes), onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(), shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                EducationLevel.entries.forEach { l ->
                    DropdownMenuItem(text = { Text(stringResource(l.labelRes)) }, onClick = { onSelect(l); expanded = false })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExplanationStyleSelector(selected: ExplanationStyle, onSelect: (ExplanationStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.ask_ai_style_label), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ExplanationStyle.entries.forEachIndexed { index, style ->
                SegmentedButton(
                    selected = style == selected,
                    onClick = { onSelect(style) },
                    shape = SegmentedButtonDefaults.itemShape(index, ExplanationStyle.entries.size),
                    label = { Text(stringResource(style.labelRes), maxLines = 1) }
                )
            }
        }
        Text(
            text = when (selected) {
                ExplanationStyle.SHORT -> stringResource(R.string.ask_ai_style_short_desc)
                ExplanationStyle.DETAILED -> stringResource(R.string.ask_ai_style_detailed_desc)
                ExplanationStyle.STEP_BY_STEP -> stringResource(R.string.ask_ai_style_step_desc)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
