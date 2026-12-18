package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ItalianDateFormatting
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import com.example.domain.ScadenzaGroup
import com.example.ui.MainUiState
import com.example.ui.components.ScadenzaItemCard
import com.example.ui.components.SummaryCardsRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (ScadenzaCategory?) -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (Scadenza) -> Unit,
    onDeleteRequest: (Scadenza) -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var topMenuExpanded by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                actions = {
                    Box {
                        IconButton(
                            onClick = { topMenuExpanded = true },
                            modifier = Modifier.testTag("top_bar_more_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.menu_more_options),
                            )
                        }
                        DropdownMenu(
                            expanded = topMenuExpanded,
                            onDismissRequest = { topMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_export)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Upload,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    onExportClick()
                                },
                                modifier = Modifier.testTag("menu_export"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_import)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    onImportClick()
                                },
                                modifier = Modifier.testTag("menu_import"),
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_scadenza_fab"),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.fab_add_description),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "today_header") {
                    val todayString = stringResource(
                        R.string.today_header,
                        ItalianDateFormatting.formatTodayPart(uiState.today),
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("today_header_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = todayString,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }

                item(key = "summary_cards") {
                    SummaryCardsRow(counts = uiState.breakdown.summaryCounts)
                }

                item(key = "search_and_filter") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input"),
                            label = { Text(stringResource(R.string.search_label)) },
                            placeholder = { Text(stringResource(R.string.search_placeholder)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.testTag("search_clear_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.search_clear_description),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )

                        val selectedCategoryText = uiState.selectedCategory?.let {
                            stringResource(it.labelRes)
                        } ?: stringResource(R.string.filter_category_all)

                        ExposedDropdownMenuBox(
                            expanded = categoryDropdownExpanded,
                            onExpandedChange = { categoryDropdownExpanded = it },
                        ) {
                            OutlinedTextField(
                                value = selectedCategoryText,
                                onValueChange = {},
                                readOnly = true,
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("category_filter_dropdown"),
                                label = { Text(stringResource(R.string.filter_category_label)) },
                                leadingIcon = uiState.selectedCategory?.let { cat ->
                                    {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                        )
                                    }
                                },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
                                },
                                shape = RoundedCornerShape(14.dp),
                            )

                            ExposedDropdownMenu(
                                expanded = categoryDropdownExpanded,
                                onDismissRequest = { categoryDropdownExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_category_all)) },
                                    onClick = {
                                        onCategoryFilterChange(null)
                                        categoryDropdownExpanded = false
                                    },
                                    modifier = Modifier.testTag("category_option_all"),
                                )
                                ScadenzaCategory.entries.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(category.labelRes)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = category.icon,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            onCategoryFilterChange(category)
                                            categoryDropdownExpanded = false
                                        },
                                        modifier = Modifier.testTag("category_option_${category.serializedName}"),
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.breakdown.sections.isEmpty()) {
                    item(key = "empty_state") {
                        val isNoDataAtAll = uiState.breakdown.totalCount == 0
                        EmptyStateCard(
                            isNoDataAtAll = isNoDataAtAll,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                } else {
                    uiState.breakdown.sections.forEach { section ->
                        item(key = "header_${section.group.name}") {
                            val groupTitle = when (section.group) {
                                ScadenzaGroup.SCADUTE -> stringResource(R.string.group_expired)
                                ScadenzaGroup.ENTRO_30_GIORNI -> stringResource(R.string.group_within_30_days)
                                ScadenzaGroup.PIU_AVANTI -> stringResource(R.string.group_later)
                            }
                            Text(
                                text = stringResource(
                                    R.string.group_header_with_count,
                                    groupTitle,
                                    section.items.size,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 8.dp, bottom = 2.dp)
                                    .testTag("section_header_${section.group.name}"),
                            )
                        }

                        items(
                            items = section.items,
                            key = { it.scadenza.id },
                        ) { entry ->
                            ScadenzaItemCard(
                                item = entry,
                                onEdit = onEditClick,
                                onDeleteRequest = onDeleteRequest,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    isNoDataAtAll: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isNoDataAtAll) "empty_list_state" else "empty_filter_state"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (isNoDataAtAll) {
                    Icons.Outlined.EventBusy
                } else {
                    Icons.Outlined.SearchOff
                },
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(
                    if (isNoDataAtAll) {
                        R.string.empty_list_message
                    } else {
                        R.string.empty_filtered_message
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
