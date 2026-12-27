package com.fosskit.files.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.launch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fosskit.files.data.ClipboardState
import com.fosskit.files.data.FileItem
import com.fosskit.files.data.FileOperations
import com.fosskit.files.data.formatFileSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String = "",
    placeholder: String = "",
    confirmLabel: String = "Confirm",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = { onConfirm(text.trim()) }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    itemCount: Int,
    singleItemName: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val message = if (itemCount == 1 && singleItemName != null) {
        "Permanently delete \"$singleItemName\"? This cannot be undone."
    } else {
        "Permanently delete $itemCount selected items? This cannot be undone."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Delete", style = MaterialTheme.typography.titleMedium) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePropertiesSheet(
    item: FileItem,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var computedSize by remember(item.path) { mutableStateOf<Long?>(if (item.isDirectory) null else item.size) }
    var computedCount by remember(item.path) { mutableStateOf<Int?>(null) }

    LaunchedEffect(item.path) {
        if (item.isDirectory) {
            val (size, count) = FileOperations.calculateFolderStats(item.file)
            computedSize = size
            computedCount = count
        }
    }

    val dateFormatted = remember(item.lastModified) {
        SimpleDateFormat("MMM dd, yyyy  HH:mm", Locale.getDefault()).format(Date(item.lastModified))
    }

    val permissionsText = remember(item.path) {
        val f = item.file
        buildString {
            append(if (f.canRead()) "Read" else "")
            if (f.canWrite()) {
                if (isNotEmpty()) append(", ")
                append("Write")
            }
            if (isEmpty()) append("Restricted")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Properties",
                style = MaterialTheme.typography.titleLarge
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            PropertyRow(label = "Name", value = item.name)
            PropertyRow(label = "Location", value = item.file.parent ?: item.path)
            PropertyRow(
                label = "Type",
                value = if (item.isDirectory) "Folder" else item.mimeType
            )
            PropertyRow(
                label = "Size",
                value = computedSize?.let { formatFileSize(it) } ?: "Calculating..."
            )
            if (item.isDirectory) {
                PropertyRow(
                    label = "Contains",
                    value = computedCount?.let { "$it items" } ?: "Calculating..."
                )
            }
            PropertyRow(label = "Modified", value = dateFormatted)
            PropertyRow(label = "Permissions", value = permissionsText)

            if (!item.isDirectory) {
                val context = LocalContext.current
                val clipboardManager = LocalClipboardManager.current
                val scope = rememberCoroutineScope()
                var md5 by remember(item.path) { mutableStateOf<String?>(null) }
                var sha256 by remember(item.path) { mutableStateOf<String?>(null) }
                var isHashing by remember(item.path) { mutableStateOf(false) }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                if (md5 == null && sha256 == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Checksums (MD5 / SHA-256)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isHashing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        isHashing = true
                                        runCatching {
                                            md5 = FileOperations.computeChecksum(item.file, "MD5")
                                            sha256 = FileOperations.computeChecksum(item.file, "SHA-256")
                                        }.onFailure {
                                            Toast.makeText(context, "Could not calculate checksum", Toast.LENGTH_SHORT).show()
                                        }
                                        isHashing = false
                                    }
                                }
                            ) {
                                Text("Calculate")
                            }
                        }
                    }
                } else {
                    ChecksumRow(
                        label = "MD5",
                        hash = md5.orEmpty(),
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(md5.orEmpty()))
                            Toast.makeText(context, "MD5 copied", Toast.LENGTH_SHORT).show()
                        }
                    )
                    ChecksumRow(
                        label = "SHA-256",
                        hash = sha256.orEmpty(),
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(sha256.orEmpty()))
                            Toast.makeText(context, "SHA-256 copied", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecksumRow(
    label: String,
    hash: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = hash,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )
        }
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy $label",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
fun ClipboardBanner(
    clipboard: ClipboardState,
    canPasteHere: Boolean,
    onPaste: () -> Unit,
    onClear: () -> Unit
) {
    val actionWord = if (clipboard.isMove) "Moving" else "Copying"
    val itemLabel = if (clipboard.paths.size == 1) "1 item" else "${clipboard.paths.size} items"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$actionWord $itemLabel",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (canPasteHere) "Tap Paste to place here" else "Navigate to a folder to paste",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canPasteHere) {
                TextButton(onClick = onPaste) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Paste")
                }
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Outlined.Close, contentDescription = "Cancel clipboard")
            }
        }
    }
}