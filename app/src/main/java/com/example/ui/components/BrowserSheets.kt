package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppThemeMode
import com.example.data.model.BookmarkItem
import com.example.data.model.BrowserTab
import com.example.data.model.DownloadItem
import com.example.data.model.HistoryItem
import com.example.data.model.SearchEngine
import com.example.data.url.UrlUtils
import com.example.ui.state.BrowserSheet
import com.example.ui.state.PendingDownload

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
  isHttpPage: Boolean,
  isBookmarked: Boolean,
  desktopMode: Boolean,
  themeMode: AppThemeMode,
  searchEngine: SearchEngine,
  onDismiss: () -> Unit,
  onOpenCookieManager: () -> Unit,
  onToggleBookmark: () -> Unit,
  onOpenBookmarks: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenDownloads: () -> Unit,
  onNewTab: () -> Unit,
  onGoHome: () -> Unit,
  onToggleDesktopMode: () -> Unit,
  onCycleTheme: () -> Unit,
  onCycleSearchEngine: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.menu_title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
      )

      // Priority Primary Action: Cookie Manager
      Card(
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onOpenCookieManager)
            .testTag("menu_cookie_manager_button"),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_cookie),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.menu_cookie_manager),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = stringResource(R.string.menu_cookie_manager_desc),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }

      // Quick Action Grid Row 1
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MenuQuickTile(
          iconRes = R.drawable.ic_bookmark_filled,
          label =
            stringResource(
              if (isBookmarked) R.string.menu_remove_bookmark else R.string.menu_add_bookmark,
            ),
          enabled = isHttpPage,
          onClick = onToggleBookmark,
          modifier = Modifier.weight(1f).testTag("menu_toggle_bookmark"),
        )
        MenuQuickTile(
          iconRes = R.drawable.ic_bookmark_border,
          label = stringResource(R.string.menu_bookmarks),
          onClick = onOpenBookmarks,
          modifier = Modifier.weight(1f).testTag("menu_bookmarks"),
        )
        MenuQuickTile(
          iconRes = R.drawable.ic_history,
          label = stringResource(R.string.menu_history),
          onClick = onOpenHistory,
          modifier = Modifier.weight(1f).testTag("menu_history"),
        )
      }

      // Quick Action Grid Row 2
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MenuQuickTile(
          iconRes = R.drawable.ic_download,
          label = stringResource(R.string.menu_downloads),
          onClick = onOpenDownloads,
          modifier = Modifier.weight(1f).testTag("menu_downloads"),
        )
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .clickable(onClick = onNewTab)
              .testTag("menu_new_tab"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
              text = stringResource(R.string.menu_new_tab),
              style = MaterialTheme.typography.labelMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .clickable(onClick = onGoHome)
              .testTag("menu_home"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
              text = stringResource(R.string.cd_home),
              style = MaterialTheme.typography.labelMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

      // Desktop mode switch
      ListItem(
        headlineContent = { Text(stringResource(R.string.menu_desktop_site)) },
        leadingContent = {
          Icon(painterResource(R.drawable.ic_desktop), contentDescription = null)
        },
        trailingContent = {
          Switch(checked = desktopMode, onCheckedChange = { onToggleDesktopMode() })
        },
        modifier = Modifier.clickable(onClick = onToggleDesktopMode),
      )

      // Theme mode selector
      val themeLabel =
        when (themeMode) {
          AppThemeMode.SYSTEM -> stringResource(R.string.theme_system)
          AppThemeMode.LIGHT -> stringResource(R.string.theme_light)
          AppThemeMode.DARK -> stringResource(R.string.theme_dark)
        }
      ListItem(
        headlineContent = { Text(stringResource(R.string.menu_theme)) },
        supportingContent = { Text(themeLabel) },
        leadingContent = {
          Icon(painterResource(R.drawable.ic_dark_mode), contentDescription = null)
        },
        modifier = Modifier.clickable(onClick = onCycleTheme).testTag("menu_theme_toggle"),
      )

      // Search Engine selector
      ListItem(
        headlineContent = { Text(stringResource(R.string.menu_search_engine)) },
        supportingContent = { Text(searchEngine.label) },
        leadingContent = {
          Icon(painterResource(R.drawable.ic_globe), contentDescription = null)
        },
        modifier = Modifier.clickable(onClick = onCycleSearchEngine).testTag("menu_search_engine"),
      )
    }
  }
}

@Composable
private fun MenuQuickTile(
  iconRes: Int,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Surface(
    color =
      if (enabled) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
      } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
      },
    contentColor =
      if (enabled) {
        MaterialTheme.colorScheme.onSurface
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
      },
    shape = RoundedCornerShape(12.dp),
    modifier =
      modifier.minimumInteractiveComponentSize().clickable(enabled = enabled, onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsBottomSheet(
  tabs: List<BrowserTab>,
  activeTabIndex: Int,
  onDismiss: () -> Unit,
  onSelectTab: (Int) -> Unit,
  onCloseTab: (Int) -> Unit,
  onNewTab: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.tabs_title, tabs.size),
          style = MaterialTheme.typography.titleMedium,
        )
        Button(
          onClick = onNewTab,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("tabs_new_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.tabs_new))
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        itemsIndexed(tabs, key = { _, t -> t.id }) { idx, tab ->
          val isActive = idx == activeTabIndex
          Surface(
            color =
              if (isActive) {
                MaterialTheme.colorScheme.primaryContainer
              } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
              },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().clickable { onSelectTab(idx) },
          ) {
            Row(
              modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = tab.title.ifBlank { stringResource(R.string.tabs_untitled) },
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                  Text(
                    text =
                      if (UrlUtils.isHomeUrl(tab.url)) {
                        stringResource(R.string.home_title)
                      } else {
                        tab.url
                      },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              IconButton(
                onClick = { onCloseTab(idx) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = stringResource(R.string.tabs_close),
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryBottomSheet(
  sheet: BrowserSheet,
  bookmarks: List<BookmarkItem>,
  history: List<HistoryItem>,
  downloads: List<DownloadItem>,
  onDismiss: () -> Unit,
  onOpenUrl: (String) -> Unit,
  onDeleteBookmark: (String) -> Unit,
  onDeleteHistory: (Long) -> Unit,
  onClearHistory: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      when (sheet) {
        BrowserSheet.BOOKMARKS -> {
          Text(
            text = stringResource(R.string.bookmarks_title),
            style = MaterialTheme.typography.titleMedium,
          )
          if (bookmarks.isEmpty()) {
            Text(
              text = stringResource(R.string.bookmarks_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
              items(bookmarks, key = { it.id }) { item ->
                ListItem(
                  headlineContent = {
                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  },
                  supportingContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                      Text(item.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  },
                  trailingContent = {
                    IconButton(onClick = { onDeleteBookmark(item.url) }) {
                      Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.delete),
                      )
                    }
                  },
                  modifier = Modifier.clickable { onOpenUrl(item.url) },
                )
              }
            }
          }
        }
        BrowserSheet.HISTORY -> {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.history_title),
              style = MaterialTheme.typography.titleMedium,
            )
            if (history.isNotEmpty()) {
              OutlinedButton(onClick = onClearHistory) {
                Text(stringResource(R.string.history_clear_all))
              }
            }
          }
          if (history.isEmpty()) {
            Text(
              text = stringResource(R.string.history_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
              items(history, key = { it.id }) { item ->
                ListItem(
                  headlineContent = {
                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  },
                  supportingContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                      Text(item.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  },
                  trailingContent = {
                    IconButton(onClick = { onDeleteHistory(item.id) }) {
                      Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.delete),
                      )
                    }
                  },
                  modifier = Modifier.clickable { onOpenUrl(item.url) },
                )
              }
            }
          }
        }
        BrowserSheet.DOWNLOADS -> {
          Text(
            text = stringResource(R.string.downloads_title),
            style = MaterialTheme.typography.titleMedium,
          )
          if (downloads.isEmpty()) {
            Text(
              text = stringResource(R.string.downloads_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
              items(downloads, key = { it.id }) { item ->
                ListItem(
                  leadingContent = {
                    Icon(painterResource(R.drawable.ic_download), contentDescription = null)
                  },
                  headlineContent = {
                    Text(item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  },
                  supportingContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                      Text(item.host, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  },
                )
              }
            }
          }
        }
        else -> Unit
      }
    }
  }
}

@Composable
fun DownloadConfirmationDialog(
  pending: PendingDownload,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(painterResource(R.drawable.ic_download), contentDescription = null) },
    title = { Text(stringResource(R.string.download_confirm_title)) },
    text = {
      Text(
        stringResource(
          R.string.download_confirm_message,
          pending.fileName,
          pending.host,
        )
      )
    },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(stringResource(R.string.download_button))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}
