package com.app.market.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.wallpaper.Wallpaper
import com.app.market.platform.ImageSaveResult
import com.app.market.platform.UiPlatform
import com.app.market.resources.Res
import com.app.market.resources.wallpaper_end
import com.app.market.resources.wallpaper_load_failed
import com.app.market.domain.model.wallpaper.WallpaperGenre
import com.app.market.resources.wallpaper_filter_all
import com.app.market.resources.wallpaper_genre_anime
import com.app.market.resources.wallpaper_genre_photo
import com.app.market.resources.wallpaper_filter_empty
import com.app.market.resources.wallpaper_filter_highres
import com.app.market.resources.wallpaper_filter_landscape
import com.app.market.resources.wallpaper_filter_portrait
import com.app.market.resources.wallpaper_loading
import com.app.market.resources.wallpaper_save
import com.app.market.resources.wallpaper_save_failed
import com.app.market.resources.wallpaper_saved
import com.app.market.resources.wallpaper_set
import com.app.market.resources.wallpaper_set_done
import com.app.market.resources.wallpaper_set_failed
import com.app.market.resources.wallpaper_title
import com.app.market.ui.component.AppAsyncImage
import com.app.market.ui.component.PillChip
import com.app.market.ui.component.EdgeFadeScaffold
import com.app.market.viewmodel.WallpaperViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 壁纸墙。只收短边 ≥ 2160 的图，横竖屏都算 4K；点开可以保存到相册或直接设为壁纸。
 */
@Composable
fun WallpaperScreen(
    onBack: () -> Unit,
) {
    val viewModel = koinViewModel<WallpaperViewModel>()
    val uiPlatform = koinInject<UiPlatform>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<Wallpaper?>(null) }
    val savedText = stringResource(Res.string.wallpaper_saved)
    val saveFailedText = stringResource(Res.string.wallpaper_save_failed)
    val setDoneText = stringResource(Res.string.wallpaper_set_done)
    val setFailedText = stringResource(Res.string.wallpaper_set_failed)

    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= 0 && last >= info.totalItemsCount - 4
        }
            .collect { near -> if (near) viewModel.loadMore() }
    }

    EdgeFadeScaffold(title = stringResource(Res.string.wallpaper_title), onBack = onBack) { padding, backdrop ->
        Box(modifier = Modifier.fillMaxSize().then(backdrop)) {
            when {
                state.items.isEmpty() && state.loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.wallpaper_loading),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.main,
                    )
                }

                state.items.isEmpty() && state.failed -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { viewModel.retry() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.wallpaper_load_failed),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.main,
                    )
                }

                else -> Column(modifier = Modifier.fillMaxSize()) {
                WallpaperGenreRow(
                    selected = state.genre,
                    onSelect = viewModel::setGenre,
                    modifier = Modifier.padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = padding.calculateTopPadding() + 4.dp,
                        bottom = 6.dp,
                    ),
                )
                WallpaperFilterRow(
                    selected = state.filter,
                    onSelect = viewModel::setFilter,
                    modifier = Modifier.padding(
                        start = 12.dp,
                        end = 12.dp,
                        bottom = 8.dp,
                    ),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 4.dp,
                        bottom = padding.calculateBottomPadding() + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.visibleItems, key = { it.id }) { wallpaper ->
                        WallpaperCard(wallpaper) { preview = wallpaper }
                    }
                    if (state.visibleItems.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(Res.string.wallpaper_filter_empty),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    style = MiuixTheme.textStyles.footnote1,
                                )
                            }
                        }
                    }
                    if (state.end || state.failed) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.failed) {
                                        stringResource(Res.string.wallpaper_load_failed)
                                    } else {
                                        stringResource(Res.string.wallpaper_end)
                                    },
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    style = MiuixTheme.textStyles.footnote1,
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }

    preview?.let { wallpaper ->
        WallpaperPreviewDialog(
            wallpaper = wallpaper,
            onDismiss = { preview = null },
            onSave = {
                scope.launch {
                    val result = uiPlatform.saveImageToPictures(
                        wallpaper.fullUrl,
                        "wanxiang-wallpaper-${wallpaper.id}",
                    )
                    uiPlatform.showToast(
                        if (result == ImageSaveResult.Saved) savedText else saveFailedText
                    )
                }
            },
            onSet = {
                scope.launch {
                    val ok = uiPlatform.setWallpaper(wallpaper.fullUrl)
                    uiPlatform.showToast(if (ok) setDoneText else setFailedText)
                }
            },
        )
    }
}

/** 题材：摄影实拍 / 动漫插画。两个源都有真实数据，不是占位分类。 */
@Composable
private fun WallpaperGenreRow(
    selected: WallpaperGenre,
    onSelect: (WallpaperGenre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val genres = listOf(
        WallpaperGenre.PHOTO to Res.string.wallpaper_genre_photo,
        WallpaperGenre.ANIME to Res.string.wallpaper_genre_anime,
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        genres.forEach { (genre, label) ->
            PillChip(
                text = stringResource(label),
                selected = selected == genre,
                onClick = { onSelect(genre) },
            )
        }
    }
}

@Composable
private fun WallpaperFilterRow(
    selected: WallpaperViewModel.WallpaperFilter,
    onSelect: (WallpaperViewModel.WallpaperFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filters = listOf(
        WallpaperViewModel.WallpaperFilter.ALL to Res.string.wallpaper_filter_all,
        WallpaperViewModel.WallpaperFilter.LANDSCAPE to Res.string.wallpaper_filter_landscape,
        WallpaperViewModel.WallpaperFilter.PORTRAIT to Res.string.wallpaper_filter_portrait,
        WallpaperViewModel.WallpaperFilter.HIGH_RES to Res.string.wallpaper_filter_highres,
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filters.forEach { (filter, label) ->
            PillChip(
                text = stringResource(label),
                selected = selected == filter,
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun WallpaperCard(wallpaper: Wallpaper, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        AppAsyncImage(
            url = wallpaper.thumbUrl,
            contentDescription = wallpaper.author,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(64.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f),
                    )
                ),
        )
        Text(
            text = wallpaper.author,
            color = Color.White,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun WallpaperPreviewDialog(
    wallpaper: Wallpaper,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onSet: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black),
        ) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(0.75f)) {
                AppAsyncImage(
                    url = wallpaper.fullUrl,
                    contentDescription = wallpaper.author,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DialogAction(
                    text = stringResource(Res.string.wallpaper_save),
                    modifier = Modifier.weight(1f),
                    onClick = onSave,
                )
                DialogAction(
                    text = stringResource(Res.string.wallpaper_set),
                    modifier = Modifier.weight(1f),
                    onClick = onSet,
                )
            }
        }
    }
}

@Composable
private fun DialogAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = Color.White, fontSize = 14.sp)
    }
}
