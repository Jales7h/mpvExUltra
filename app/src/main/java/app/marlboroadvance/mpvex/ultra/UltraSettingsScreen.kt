// UltraSettingsScreen function signature me ye 3 parameters add karein:
// customFolders: List<String> = emptyList(),
// onAddCustomFolder: () -> Unit = {},
// onRemoveCustomFolder: (String) -> Unit = {},

// Aur Library section ("Rescan Library" item ke turant baad) ye items add karein:
item {
    SettingsActionCard(
        icon = Icons.Filled.FolderOpen,
        title = "Add folder manually",
        subtitle = "Pick a folder if any video is missing from auto-scan",
        accentColor = activeAccent,
        cardColor = cardBg,
        borderColor = cardBorder,
        onClick = onAddCustomFolder
    )
}

if (customFolders.isNotEmpty()) {
    items(customFolders, key = { "folder_$it" }) { folderPath ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = folderPath,
                    color = SettingsTextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = "Remove",
                    color = Color(0xFFFF5A5F),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRemoveCustomFolder(folderPath) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
