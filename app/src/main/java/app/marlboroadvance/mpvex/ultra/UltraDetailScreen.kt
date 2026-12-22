// Top-level parameter list of UltraDetailScreen me ye 3 parameters add karein:
// onRenameMedia: (MediaItem, String) -> Unit = { _, _ -> },
// onShareMedia: (MediaItem) -> Unit = {},
// onDeleteMedia: (MediaItem) -> Unit = {}

// And inside UltraDetailScreen state vars:
var showRenameDialog by remember { mutableStateOf(false) }
var showDeleteDialog by remember { mutableStateOf(false) }

// And inside DropdownMenu(expanded = menuExpanded, ...):
DropdownMenuItem(
    text = { Text("Rename", color = TextPrimary) },
    onClick = {
        menuExpanded = false
        if (activePlayItem != null) showRenameDialog = true
    }
)
DropdownMenuItem(
    text = { Text("Share", color = TextPrimary) },
    onClick = {
        menuExpanded = false
        activePlayItem?.let(onShareMedia)
    }
)
DropdownMenuItem(
    text = { Text("Delete", color = Color(0xFFFF5A5F)) },
    onClick = {
        menuExpanded = false
        if (activePlayItem != null) showDeleteDialog = true
    }
)

// And dialogs right below showMoreInfoDialog:
if (showRenameDialog && activePlayItem != null) {
    val stem = remember(activePlayItem.fileName) {
        activePlayItem.fileName.substringBeforeLast('.', activePlayItem.fileName)
    }
    var newName by remember(activePlayItem.id) { mutableStateOf(stem) }
    AlertDialog(
        onDismissRequest = { showRenameDialog = false },
        containerColor = if (adaptiveColorEnabled) activePalette.cardSurface else GlassElevated,
        title = { Text("Rename file", color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = animatedAccent,
                    unfocusedBorderColor = activeBorder
                )
            )
        },
        confirmButton = {
            TextButton(onClick = {
                showRenameDialog = false
                onRenameMedia(activePlayItem, newName)
            }) {
                Text("Rename", color = accentTextColor, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { showRenameDialog = false }) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}

if (showDeleteDialog && activePlayItem != null) {
    AlertDialog(
        onDismissRequest = { showDeleteDialog = false },
        containerColor = if (adaptiveColorEnabled) activePalette.cardSurface else GlassElevated,
        title = { Text("Delete video?", color = TextPrimary) },
        text = {
            Text(
                text = "This will permanently delete \"${activePlayItem.fileName}\" from your device.",
                color = TextMuted
            )
        },
        confirmButton = {
            TextButton(onClick = {
                showDeleteDialog = false
                onDeleteMedia(activePlayItem)
            }) {
                Text("Delete", color = Color(0xFFFF5A5F), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { showDeleteDialog = false }) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}
