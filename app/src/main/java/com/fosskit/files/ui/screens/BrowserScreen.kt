package com.fosskit.files.ui.screens

import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fosskit.files.data.FileCategory
import com.fosskit.files.data.FileClipboard
import com.fosskit.files.data.FileItem
import com.fosskit.files.data.FileOpener
import com.fosskit.files.data.FileOperations
import com.fosskit.files.data.PreferencesManager
import com.fosskit.files.data.SortBy
import com.fosskit.files.data.SortOrder
import com.fosskit.files.data.StorageRepository
import com.fosskit.files.data.UserPreferences
import com.fosskit.files.data.formatFileSize
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.fosskit.files.ui.components.ClipboardBanner
import com.fosskit.files.ui.components.DeleteConfirmDialog
import com.fosskit.files.ui.components.FileIconOrThumbnail
import com.fosskit.files.ui.components.FilePropertiesSheet
import com.fosskit.files.ui.components.TextInputDialog
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(
    initialPath: String?,
    category: String?,
    preferences: UserPreferences,
    preferencesManager: PreferencesManager,
    onOpenTextFile: (path: String) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val activeCategory = remember(category) {
        category?.let { runCatching { FileCategory.valueOf(it) }.getOrNull() }
    }
    val rootPath = remember(initialPath) {
        initialPath ?: Environment.getExternalStorageDirectory().absolutePath
    }

    var currentPath by rememberSaveable(rootPath) { mutableStateOf(rootPath) }
    var files by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    // Selection & clipboard state
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedPaths.isNotEmpty()
    val clipboard by FileClipboard.state.collectAsStateWithLifecycle()

    // Dialog & sheet state
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var propertiesTarget by remember { mutableStateOf<FileItem?>(null) }
    var showSelectionMoreMenu by remember { mutableStateOf(false) }

    // Automatically clear search bar focus when the soft keyboard closes
    val isImeVisible = WindowInsets.isImeVisible
    LaunchedEffect(isImeVisible) {
        if (!isImeVisible) {
            focusManager.clearFocus()
        }
    }

    // Handle system back button: clear selection -> close search -> go up folder -> exit
    BackHandler {
        when {
            isSelectionMode -> selectedPaths = emptySet()
            isSearchActive -> {
                isSearchActive = false
                searchQuery = ""
                focusManager.clearFocus()
            }
            activeCategory == null && currentPath != rootPath -> {
                val parent = File(currentPath).parent
                if (parent != null && parent.startsWith(rootPath)) {
                    currentPath = parent
                } else {
                    onBack()
                }
            }
            else -> onBack()
        }
    }

    // Load files whenever path, category, preferences, or refreshTrigger change
    LaunchedEffect(
        currentPath,
        activeCategory,
        preferences.showHiddenFiles,
        preferences.sortBy,
        preferences.sortOrder,
        refreshTrigger
    ) {
        isLoading = true
        files = if (activeCategory != null) {
            StorageRepository.getFilesByCategory(
                context = context,
                category = activeCategory,
                showHidden = preferences.showHiddenFiles,
                sortBy = preferences.sortBy,
                sortOrder = preferences.sortOrder
            )
        } else {
            StorageRepository.listDirectory(
                path = currentPath,
                showHidden = preferences.showHiddenFiles,
                sortBy = preferences.sortBy,
                sortOrder = preferences.sortOrder
            )
        }
        isLoading = false
    }

    val filteredFiles = remember(files, searchQuery) {
        if (searchQuery.isBlank()) files
        else files.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val selectedItems = remember(files, selectedPaths) {
        files.filter { it.path in selectedPaths }
    }

    val topBarTitle = when {
        activeCategory != null -> activeCategory.label
        currentPath == Environment.getExternalStorageDirectory().absolutePath -> "Internal Storage"
        else -> File(currentPath).name.ifBlank { "Storage" }
    }

    fun toggleSelection(path: String) {
        selectedPaths = if (path in selectedPaths) {
            selectedPaths - path
        } else {
            selectedPaths + path
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(onClick = { selectedPaths = emptySet() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear selection")
                        }
                    },
                    title = { Text("${selectedPaths.size} selected") },
                    actions = {
                        IconButton(
                            onClick = {
                                selectedPaths = if (selectedPaths.size == filteredFiles.size) {
                                    emptySet()
                                } else {
                                    filteredFiles.map { it.path }.toSet()
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
                        }
                        Box {
                            IconButton(onClick = { showSelectionMoreMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(
                                expanded = showSelectionMoreMenu,
                                onDismissRequest = { showSelectionMoreMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                if (selectedItems.size == 1) {
                                    val single = selectedItems.first()
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.DriveFileRenameOutline, null, Modifier.size(18.dp))
                                        },
                                        onClick = {
                                            showSelectionMoreMenu = false
                                            renameTarget = single
                                        }
                                    )
                                    if (!single.isDirectory && single.extension == "zip") {
                                        DropdownMenuItem(
                                            text = { Text("Extract ZIP here") },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Unarchive, null, Modifier.size(18.dp))
                                            },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                val destDir = single.file.parentFile ?: File(currentPath)
                                                scope.launch {
                                                    isWorking = true
                                                    val res = FileOperations.extractZip(context, single.file, destDir)
                                                    isWorking = false
                                                    selectedPaths = emptySet()
                                                    res.onSuccess { extracted ->
                                                        Toast.makeText(context, "Extracted to ${extracted.name}", Toast.LENGTH_SHORT).show()
                                                        refreshTrigger++
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Extract failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    if (single.isDirectory) {
                                        val isPinned = single.path in preferences.pinnedFolders
                                        DropdownMenuItem(
                                            text = { Text(if (isPinned) "Unpin from Home" else "Pin to Home") },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.PushPin, null, Modifier.size(18.dp))
                                            },
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                scope.launch {
                                                    preferencesManager.togglePinnedFolder(single.path)
                                                }
                                                selectedPaths = emptySet()
                                                Toast.makeText(
                                                    context,
                                                    if (isPinned) "Unpinned from Home" else "Pinned to Home",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Properties") },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Info, null, Modifier.size(18.dp))
                                        },
                                        onClick = {
                                            showSelectionMoreMenu = false
                                            propertiesTarget = single
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Compress to ZIP") },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.FolderZip, null, Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showSelectionMoreMenu = false
                                        showCompressDialog = true
                                    }
                                )
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (isSearchActive) {
                                    isSearchActive = false
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                } else {
                                    onBack()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        if (isSearchActive) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search in $topBarTitle...",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        } else {
                            Text(
                                text = topBarTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (isSearchActive) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        } else {
                            IconButton(onClick = { isSearchActive = true }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search")
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        preferencesManager.setGridView(!preferences.isGridView)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (preferences.isGridView) {
                                        Icons.AutoMirrored.Outlined.ViewList
                                    } else {
                                        Icons.Outlined.GridView
                                    },
                                    contentDescription = "Toggle View"
                                )
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                                }
                                BrowserOverflowMenu(
                                    expanded = showOverflowMenu,
                                    preferences = preferences,
                                    onDismiss = { showOverflowMenu = false },
                                    onSelectSortBy = { newSort ->
                                        scope.launch {
                                            preferencesManager.setSort(newSort, preferences.sortOrder)
                                        }
                                        showOverflowMenu = false
                                    },
                                    onToggleSortOrder = {
                                        val nextOrder = if (preferences.sortOrder == SortOrder.ASC) {
                                            SortOrder.DESC
                                        } else {
                                            SortOrder.ASC
                                        }
                                        scope.launch {
                                            preferencesManager.setSort(preferences.sortBy, nextOrder)
                                        }
                                        showOverflowMenu = false
                                    },
                                    onToggleHidden = {
                                        scope.launch {
                                            preferencesManager.setShowHiddenFiles(!preferences.showHiddenFiles)
                                        }
                                        showOverflowMenu = false
                                    },
                                    onOpenSettings = {
                                        showOverflowMenu = false
                                        onOpenSettings()
                                    }
                                )
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (activeCategory == null && !isSelectionMode) {
                FloatingActionButton(
                    onClick = { showNewFolderDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder")
                }
            }
        },
        bottomBar = {
            if (isSelectionMode) {
                BottomAppBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(
                            onClick = {
                                FileClipboard.set(selectedPaths.toList(), isMove = false)
                                selectedPaths = emptySet()
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy")
                        }
                        IconButton(
                            onClick = {
                                FileClipboard.set(selectedPaths.toList(), isMove = true)
                                selectedPaths = emptySet()
                                Toast.makeText(context, "Ready to move", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Outlined.ContentCut, contentDescription = "Move")
                        }
                        IconButton(
                            onClick = {
                                FileOperations.shareFiles(context, selectedItems.map { it.file })
                            }
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeCategory == null) {
                BreadcrumbBar(
                    rootPath = rootPath,
                    currentPath = currentPath,
                    onNavigate = { targetPath ->
                        selectedPaths = emptySet()
                        currentPath = targetPath
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            }

            if (!clipboard.isEmpty) {
                ClipboardBanner(
                    clipboard = clipboard,
                    canPasteHere = activeCategory == null,
                    onPaste = {
                        scope.launch {
                            isWorking = true
                            val sources = clipboard.paths.map { File(it) }
                            val result = FileOperations.copyOrMoveFiles(
                                context = context,
                                sources = sources,
                                destDir = File(currentPath),
                                isMove = clipboard.isMove
                            )
                            isWorking = false
                            result.onSuccess { count ->
                                val verb = if (clipboard.isMove) "Moved" else "Copied"
                                Toast.makeText(context, "$verb $count item(s)", Toast.LENGTH_SHORT).show()
                                FileClipboard.clear()
                                refreshTrigger++
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Operation failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onClear = { FileClipboard.clear() }
                )
            }

            when {
                isLoading || isWorking -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                }
                filteredFiles.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching files" else "Folder is empty",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                preferences.isGridView -> {
                    PullToRefreshBox(
                        isRefreshing = isLoading,
                        onRefresh = { refreshTrigger++ },
                        modifier = Modifier.fillMaxSize()
                    ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredFiles, key = { it.path }) { item ->
                            val isSelected = item.path in selectedPaths
                            FileGridCard(
                                item = item,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelection(item.path)
                                    } else if (item.isDirectory) {
                                        currentPath = item.path
                                        searchQuery = ""
                                    } else if (FileOpener.isTextFile(item.file)) {
                                        onOpenTextFile(item.path)
                                    } else {
                                        FileOpener.openFile(context, item.file)
                                    }
                                },
                                onLongClick = { toggleSelection(item.path) }
                            )
                        }
                    }
                    }
                }
                else -> {
                    PullToRefreshBox(
                        isRefreshing = isLoading,
                        onRefresh = { refreshTrigger++ },
                        modifier = Modifier.fillMaxSize()
                    ) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredFiles, key = { it.path }) { item ->
                            val isSelected = item.path in selectedPaths
                            FileListRow(
                                item = item,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelection(item.path)
                                    } else if (item.isDirectory) {
                                        currentPath = item.path
                                        searchQuery = ""
                                    } else {
                                        FileOpener.openFile(context, item.file)
                                    }
                                },
                                onLongClick = { toggleSelection(item.path) }
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    // --- Dialogs & Sheets ---

    if (showNewFolderDialog) {
        TextInputDialog(
            title = "New Folder",
            placeholder = "Folder name",
            confirmLabel = "Create",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                showNewFolderDialog = false
                scope.launch {
                    val res = FileOperations.createFolder(context, currentPath, name)
                    res.onSuccess {
                        refreshTrigger++
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Could not create folder", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename",
            initialValue = target.name,
            placeholder = "New name",
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                scope.launch {
                    val res = FileOperations.renameFile(context, target.file, newName)
                    selectedPaths = emptySet()
                    res.onSuccess {
                        refreshTrigger++
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Rename failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(
            itemCount = selectedItems.size,
            singleItemName = selectedItems.singleOrNull()?.name,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                val targets = selectedItems.map { it.file }
                scope.launch {
                    isWorking = true
                    val res = FileOperations.deleteFiles(context, targets)
                    isWorking = false
                    selectedPaths = emptySet()
                    res.onSuccess { count ->
                        Toast.makeText(context, "Deleted $count item(s)", Toast.LENGTH_SHORT).show()
                        refreshTrigger++
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Delete failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    if (showCompressDialog) {
        val defaultArchiveName = selectedItems.singleOrNull()?.file?.nameWithoutExtension ?: "Archive"
        TextInputDialog(
            title = "Compress to ZIP",
            initialValue = defaultArchiveName,
            placeholder = "Archive name",
            confirmLabel = "Compress",
            onDismiss = { showCompressDialog = false },
            onConfirm = { archiveName ->
                showCompressDialog = false
                val sources = selectedItems.map { it.file }
                val destDir = if (activeCategory == null) {
                    File(currentPath)
                } else {
                    sources.firstOrNull()?.parentFile ?: Environment.getExternalStorageDirectory()
                }
                scope.launch {
                    isWorking = true
                    val res = FileOperations.compressToZip(context, sources, destDir, archiveName)
                    isWorking = false
                    selectedPaths = emptySet()
                    res.onSuccess { zip ->
                        Toast.makeText(context, "Created ${zip.name}", Toast.LENGTH_SHORT).show()
                        refreshTrigger++
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Compression failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    propertiesTarget?.let { target ->
        FilePropertiesSheet(
            item = target,
            onDismiss = { propertiesTarget = null }
        )
    }
}

@Composable
private fun BreadcrumbBar(
    rootPath: String,
    currentPath: String,
    onNavigate: (String) -> Unit
) {
    val segments = remember(rootPath, currentPath) {
        val list = mutableListOf<Pair<String, String>>()
        val rootLabel = if (rootPath == Environment.getExternalStorageDirectory().absolutePath) {
            "Internal"
        } else {
            File(rootPath).name.ifBlank { "Storage" }
        }
        list.add(rootLabel to rootPath)

        if (currentPath.startsWith(rootPath) && currentPath.length > rootPath.length) {
            val relative = currentPath.removePrefix(rootPath).trimStart('/')
            var running = rootPath
            relative.split('/').filter { it.isNotBlank() }.forEach { part ->
                running = "$running/$part"
                list.add(part to running)
            }
        }
        list
    }

    val listState = rememberLazyListState()
    LaunchedEffect(segments.size) {
        if (segments.isNotEmpty()) {
            listState.animateScrollToItem(segments.lastIndex)
        }
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        itemsIndexed(segments) { index, (label, path) ->
            val isLast = index == segments.lastIndex
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !isLast) { onNavigate(path) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun BrowserOverflowMenu(
    expanded: Boolean,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSelectSortBy: (SortBy) -> Unit,
    onToggleSortOrder: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenSettings: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        SortBy.entries.forEach { sortOption ->
            val label = "Sort by ${sortOption.name.lowercase().replaceFirstChar { it.uppercase() }}"
            DropdownMenuItem(
                text = { Text(label) },
                trailingIcon = {
                    if (preferences.sortBy == sortOption) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                onClick = { onSelectSortBy(sortOption) }
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        DropdownMenuItem(
            text = {
                Text(
                    if (preferences.sortOrder == SortOrder.ASC) "Order: Ascending" else "Order: Descending"
                )
            },
            onClick = onToggleSortOrder
        )
        DropdownMenuItem(
            text = {
                Text(if (preferences.showHiddenFiles) "Hide hidden files" else "Show hidden files")
            },
            onClick = onToggleHidden
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        DropdownMenuItem(
            text = { Text("Settings") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = onOpenSettings
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    item: FileItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val dateText = remember(item.lastModified) {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(item.lastModified))
    }
    val subtitle = if (item.isDirectory) {
        "${item.size} items  •  $dateText"
    } else {
        "${formatFileSize(item.size)}  •  $dateText"
    }

    val rowBackground = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.background
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileIconOrThumbnail(
            item = item,
            fallbackIcon = fileIconFor(item),
            iconTint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            size = 36.dp,
            cornerRadius = 8.dp
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isSelectionMode) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    item: FileItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }
    val cardColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        color = cardColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.TopEnd)
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FileIconOrThumbnail(
                    item = item,
                    fallbackIcon = fileIconFor(item),
                    iconTint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 48.dp,
                    cornerRadius = 10.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (item.isDirectory) "${item.size} items" else formatFileSize(item.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun fileIconFor(item: FileItem): ImageVector {
    if (item.isDirectory) return Icons.Outlined.Folder
    return when {
        item.extension == "apk" -> Icons.Outlined.Android
        item.extension in setOf("zip", "rar", "7z", "tar", "gz") -> Icons.Outlined.FolderZip
        item.mimeType.startsWith("image/") -> Icons.Outlined.Image
        item.mimeType.startsWith("video/") -> Icons.Outlined.VideoFile
        item.mimeType.startsWith("audio/") -> Icons.Outlined.AudioFile
        item.extension in setOf("pdf", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "md") ->
            Icons.Outlined.Description
        else -> Icons.Outlined.InsertDriveFile
    }
}