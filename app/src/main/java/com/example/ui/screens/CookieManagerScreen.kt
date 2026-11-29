package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CookieFilter
import com.example.data.model.CookieInspectionResult
import com.example.data.model.CookieItem
import com.example.ui.state.CookieManagerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookieManagerScreen(
  cookieState: CookieManagerUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onFilterChange: (CookieFilter) -> Unit,
  onToggleRevealValue: (String) -> Unit,
  onDeleteCookie: (CookieItem) -> Unit,
  onRequestClearSite: () -> Unit,
  onDismissClearSite: () -> Unit,
  onConfirmClearSite: () -> Unit,
  onRequestClearAll: () -> Unit,
  onDismissClearAll: () -> Unit,
  onConfirmClearAll: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val result = cookieState.inspectionResult
  val filteredCookies = cookieState.filteredCookies

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
          ),
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("cookie_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
            )
          }
        },
        title = {
          Column {
            Text(
              text = stringResource(R.string.cookie_manager_title),
              style = MaterialTheme.typography.titleMedium,
            )
            if (result != null && result.host.isNotEmpty()) {
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                  text = result.host,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        },
        actions = {
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("cookie_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = stringResource(R.string.cookie_refresh),
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
        if (cookieState.isLoading) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Security & Capability Header Card
          item(key = "capability_card") {
            CookieCapabilityCard(
              result = result,
              filteredCount = filteredCookies.size,
            )
          }

          // Search + Filter Controls (only when HTTP/HTTPS URL)
          if (result?.isInspectableHttpUrl == true) {
            item(key = "search_and_filters") {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = cookieState.searchQuery,
                  onValueChange = onSearchQueryChange,
                  modifier = Modifier.fillMaxWidth().testTag("cookie_search_input"),
                  singleLine = true,
                  placeholder = { Text(stringResource(R.string.cookie_search_hint)) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Default.Search,
                      contentDescription = null,
                    )
                  },
                  trailingIcon = {
                    if (cookieState.searchQuery.isNotEmpty()) {
                      IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                          imageVector = Icons.Default.Close,
                          contentDescription = stringResource(R.string.close),
                        )
                      }
                    }
                  },
                  shape = RoundedCornerShape(12.dp),
                )

                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  CookieFilterChip(
                    selected = cookieState.activeFilter == CookieFilter.ALL,
                    label = stringResource(R.string.cookie_filter_all),
                    onClick = { onFilterChange(CookieFilter.ALL) },
                    testTag = "filter_all",
                  )
                  CookieFilterChip(
                    selected = cookieState.activeFilter == CookieFilter.SECURE,
                    label = stringResource(R.string.cookie_filter_secure),
                    onClick = { onFilterChange(CookieFilter.SECURE) },
                    testTag = "filter_secure",
                  )
                  CookieFilterChip(
                    selected = cookieState.activeFilter == CookieFilter.HTTP_ONLY,
                    label = stringResource(R.string.cookie_filter_httponly),
                    onClick = { onFilterChange(CookieFilter.HTTP_ONLY) },
                    testTag = "filter_httponly",
                  )
                  CookieFilterChip(
                    selected = cookieState.activeFilter == CookieFilter.SESSION,
                    label = stringResource(R.string.cookie_filter_session),
                    onClick = { onFilterChange(CookieFilter.SESSION) },
                    testTag = "filter_session",
                  )
                  CookieFilterChip(
                    selected = cookieState.activeFilter == CookieFilter.PERSISTENT,
                    label = stringResource(R.string.cookie_filter_persistent),
                    onClick = { onFilterChange(CookieFilter.PERSISTENT) },
                    testTag = "filter_persistent",
                  )
                }

                // Clear Site & Clear All action buttons
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = onRequestClearSite,
                    enabled = (result.cookies.isNotEmpty()),
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("clear_site_cookies_button"),
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.ic_delete_sweep),
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.cookie_clear_site), maxLines = 1)
                  }

                  Button(
                    onClick = onRequestClearAll,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                      ),
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("clear_all_cookies_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Default.Delete,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.cookie_clear_all), maxLines = 1)
                  }
                }
              }
            }
          } else {
            // Even on non-HTTP screen, allow clearing all browser cookies
            item(key = "non_http_actions") {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyCookieNotice(
                  message = stringResource(R.string.cookie_non_http),
                )
                Button(
                  onClick = onRequestClearAll,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.error,
                      contentColor = MaterialTheme.colorScheme.onError,
                    ),
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("clear_all_cookies_button"),
                ) {
                  Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(stringResource(R.string.cookie_clear_all))
                }
              }
            }
          }

          // Cookie Items List or Empty States
          if (result?.isInspectableHttpUrl == true) {
            if (result.cookies.isEmpty() && !cookieState.isLoading) {
              item(key = "empty_site") {
                EmptyCookieNotice(message = stringResource(R.string.cookie_empty_site))
              }
            } else if (filteredCookies.isEmpty() && !cookieState.isLoading) {
              item(key = "empty_filter") {
                EmptyCookieNotice(message = stringResource(R.string.cookie_empty_filter))
              }
            } else {
              items(items = filteredCookies, key = { it.id }) { cookie ->
                CookieItemCard(
                  cookie = cookie,
                  isValueRevealed = cookie.id in cookieState.revealedCookieIds,
                  onToggleReveal = { onToggleRevealValue(cookie.id) },
                  onDelete = { onDeleteCookie(cookie) },
                )
              }
            }
          }
        }
      }
    }
  }

  // Confirm Clear Site Cookies Dialog
  if (cookieState.showClearSiteConfirm && result != null) {
    AlertDialog(
      onDismissRequest = onDismissClearSite,
      icon = { Icon(imageVector = Icons.Default.Warning, contentDescription = null) },
      title = { Text(stringResource(R.string.cookie_clear_site_title)) },
      text = {
        Text(stringResource(R.string.cookie_clear_site_msg, result.host.ifEmpty { result.targetUrl }))
      },
      confirmButton = {
        TextButton(
          onClick = onConfirmClearSite,
          modifier = Modifier.testTag("confirm_clear_site_button"),
        ) {
          Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = onDismissClearSite) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  // Confirm Clear All Browser Cookies Dialog
  if (cookieState.showClearAllConfirm) {
    AlertDialog(
      onDismissRequest = onDismissClearAll,
      icon = {
        Icon(
          imageVector = Icons.Default.Warning,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text(stringResource(R.string.cookie_clear_all_title)) },
      text = { Text(stringResource(R.string.cookie_clear_all_msg)) },
      confirmButton = {
        TextButton(
          onClick = onConfirmClearAll,
          modifier = Modifier.testTag("confirm_clear_all_button"),
        ) {
          Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = onDismissClearAll) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun CookieCapabilityCard(
  result: CookieInspectionResult?,
  filteredCount: Int,
) {
  val totalCount = result?.cookies?.size ?: 0
  val isDetailed = result?.detailedInfoSupported == true && result.fallbackUsed == false

  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isDetailed) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
          } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
          },
      ),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_shield),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text =
              if (isDetailed) {
                stringResource(R.string.cookie_mode_detailed)
              } else {
                stringResource(R.string.cookie_mode_fallback)
              },
            style = MaterialTheme.typography.titleMedium,
          )
        }
      }

      Text(
        text =
          if (isDetailed) {
            stringResource(R.string.cookie_mode_detailed_desc)
          } else {
            stringResource(R.string.cookie_mode_fallback_desc)
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusPill(
          text = stringResource(R.string.cookie_count_total, totalCount),
          highlight = true,
        )
        if (filteredCount != totalCount) {
          StatusPill(
            text = stringResource(R.string.cookie_count_filtered, filteredCount),
            highlight = false,
          )
        }
        result?.webViewVersion?.let { ver ->
          StatusPill(
            text = stringResource(R.string.cookie_webview_version, ver),
            highlight = false,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Info,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = stringResource(R.string.cookie_local_only_notice),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun CookieFilterChip(
  selected: Boolean,
  label: String,
  onClick: () -> Unit,
  testTag: String,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    modifier = Modifier.testTag(testTag),
  )
}

@Composable
private fun CookieItemCard(
  cookie: CookieItem,
  isValueRevealed: Boolean,
  onToggleReveal: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().testTag("cookie_card_${cookie.name}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Name + Delete Button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Text(
            text = cookie.name,
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
              ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onDelete,
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("delete_cookie_${cookie.name}"),
        ) {
          Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = stringResource(R.string.delete),
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }

      // Masked Value Row (Hidden by Default)
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.cookie_value_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isValueRevealed) {
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                  text = cookie.value.ifEmpty { "(empty)" },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 4,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            } else {
              Text(
                text = "••••••••••••  (${stringResource(R.string.cookie_value_hidden)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          IconButton(
            onClick = onToggleReveal,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("toggle_value_${cookie.name}"),
          ) {
            Icon(
              painter =
                painterResource(
                  if (isValueRevealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                ),
              contentDescription =
                stringResource(
                  if (isValueRevealed) R.string.cookie_hide_value else R.string.cookie_reveal_value,
                ),
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

      // Domain, Path, Expiration Grid
      val unavailable = stringResource(R.string.cookie_unavailable)
      MetadataRow(
        label = stringResource(R.string.cookie_domain_label),
        value = cookie.domain ?: unavailable,
        isTechnical = true,
      )
      MetadataRow(
        label = stringResource(R.string.cookie_path_label),
        value = cookie.path ?: unavailable,
        isTechnical = true,
      )
      MetadataRow(
        label = stringResource(R.string.cookie_expires_label),
        value =
          when {
            !cookie.fromDetailedApi -> unavailable
            cookie.isSessionCookie -> stringResource(R.string.cookie_session_value)
            else -> cookie.expiresDisplay ?: unavailable
          },
        isTechnical = false,
      )

      // Security Attribute Chips
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (!cookie.fromDetailedApi) {
          AttributeBadge(
            text = stringResource(R.string.cookie_attr_basic_only),
            isHighlighted = false,
          )
        } else {
          if (cookie.isSecure == true) {
            AttributeBadge(
              text = stringResource(R.string.cookie_attr_secure),
              isHighlighted = true,
            )
          }
          if (cookie.isHttpOnly == true) {
            AttributeBadge(
              text = stringResource(R.string.cookie_attr_httponly),
              isHighlighted = true,
            )
          }
          cookie.sameSite?.let { s ->
            AttributeBadge(
              text = stringResource(R.string.cookie_attr_samesite, s),
              isHighlighted = false,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MetadataRow(label: String, value: String, isTechnical: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 12.dp),
    )
    if (isTechnical) {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
          text = value,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    } else {
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun StatusPill(text: String, highlight: Boolean) {
  Surface(
    color =
      if (highlight) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.surface
      },
    contentColor =
      if (highlight) {
        MaterialTheme.colorScheme.onPrimary
      } else {
        MaterialTheme.colorScheme.onSurface
      },
    shape = RoundedCornerShape(999.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      maxLines = 1,
    )
  }
}

@Composable
private fun AttributeBadge(text: String, isHighlighted: Boolean) {
  Surface(
    color =
      if (isHighlighted) {
        MaterialTheme.colorScheme.tertiaryContainer
      } else {
        MaterialTheme.colorScheme.secondaryContainer
      },
    contentColor =
      if (isHighlighted) {
        MaterialTheme.colorScheme.onTertiaryContainer
      } else {
        MaterialTheme.colorScheme.onSecondaryContainer
      },
    shape = RoundedCornerShape(8.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      maxLines = 1,
    )
  }
}

@Composable
private fun EmptyCookieNotice(message: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_cookie),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(36.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
