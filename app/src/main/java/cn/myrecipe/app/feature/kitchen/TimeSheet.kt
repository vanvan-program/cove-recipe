package cn.myrecipe.app.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.roundToInt

private val wheelLabels = List(169) { it.toString().padStart(2, '0') }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TimeSheet(initial: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val duration = initial.coerceIn(1, 604800)
    var hours by rememberSaveable(initial) { mutableIntStateOf((duration / 3600).toInt()) }
    var minutes by rememberSaveable(initial) { mutableIntStateOf((duration / 60 % 60).toInt()) }
    var seconds by rememberSaveable(initial) { mutableIntStateOf((duration % 60).toInt()) }
    val total = hours * 3600L + minutes * 60 + seconds
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Section("设置计时")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeWheel("小时", hours, 168, Modifier.weight(1f)) { hours = it; if (it == 168) { minutes = 0; seconds = 0 } }
                TimeWheel("分钟", minutes, if (hours == 168) 0 else 59, Modifier.weight(1f)) { minutes = it }
                TimeWheel("秒", seconds, if (hours == 168) 0 else 59, Modifier.weight(1f)) { seconds = it }
            }
            Text(if (total == 0L) "请选择至少 1 秒" else "上下滑动选择时长", color = if (total == 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { onConfirm(total) }, enabled = total in 1..604800, modifier = Modifier.fillMaxWidth()) { Text("确定") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable private fun TimeWheel(label: String, selected: Int, maximum: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val currentChange by rememberUpdatedState(onChange)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        key(maximum) {
            val cyclic = maximum == 59
            val base = if (cyclic) (Int.MAX_VALUE / 2 / 60) * 60 else 0
            val rowHeight = 40.dp
            val rowPixels = with(LocalDensity.current) { rowHeight.roundToPx() }
            val list = rememberLazyListState(initialFirstVisibleItemIndex = base + selected)
            val scope = rememberCoroutineScope()
            val center by remember(list, rowPixels) {
                derivedStateOf { list.firstVisibleItemIndex + (list.firstVisibleItemScrollOffset.toFloat() / rowPixels).roundToInt() }
            }
            LaunchedEffect(list) {
                snapshotFlow { center % (maximum + 1) }.collect { currentChange(it) }
            }
            Box(Modifier.fillMaxWidth().height(rowHeight * 3).testTag("timer-$label").semantics {
                contentDescription = label
                stateDescription = selected.toString()
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..maximum.toFloat(), (maximum - 1).coerceAtLeast(0))
                setProgress {
                    val value = it.roundToInt().coerceIn(0, maximum)
                    list.requestScrollToItem(base + value)
                    currentChange(value)
                    true
                }
            }, contentAlignment = Alignment.Center) {
                Spacer(Modifier.fillMaxWidth().height(rowHeight)
                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(5.dp)))
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = rowHeight),
                    flingBehavior = rememberSnapFlingBehavior(list, snapPosition = SnapPosition.Center),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    items(if (cyclic) Int.MAX_VALUE else maximum + 1) { index ->
                        Box(Modifier.fillMaxWidth().height(rowHeight).clickable {
                            scope.launch { list.animateScrollToItem(index) }
                        }, contentAlignment = Alignment.Center) {
                            Text(wheelLabels[index % (maximum + 1)], Modifier.graphicsLayer {
                                val offset = (index - list.firstVisibleItemIndex) -
                                    list.firstVisibleItemScrollOffset.toFloat() / rowPixels
                                val emphasis = 1f - abs(offset).coerceAtMost(1f)
                                alpha = .72f + .28f * emphasis
                                scaleX = .9f + .1f * emphasis
                                scaleY = scaleX
                            }, style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
            }
        }
    }
}
