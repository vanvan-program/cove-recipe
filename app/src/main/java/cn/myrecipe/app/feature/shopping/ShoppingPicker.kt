package cn.myrecipe.app.feature

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Job
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.myrecipe.app.core.database.RecipeFull

private val selectionSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

@Composable internal fun ShoppingPicker(vm: AppViewModel, recipes: List<RecipeFull>, dismiss: () -> Unit) {
    var recipeIds by rememberSaveable(stateSaver = selectionSaver) { mutableStateOf(emptySet<String>()) }
    var pickingFood by rememberSaveable { mutableStateOf(false) }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { visible.targetState = false }
    var submission by remember { mutableStateOf<Job?>(null) }
    var direction by remember { mutableIntStateOf(0) }
    val back = {
        if (visible.targetState && submission?.isActive != true) {
            if (pickingFood) { direction = -1; pickingFood = false } else close()
        }
    }
    LaunchedEffect(visible.isIdle, visible.targetState) {
        if (visible.isIdle && !visible.targetState) dismiss()
    }
    val step = remember(pickingFood) { Animatable(if (direction == 0) 1f else 0f) }
    LaunchedEffect(step) { if (step.value < 1f) step.animateTo(1f, tween(165, easing = LinearOutSlowInEasing)) }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val availableHeight = maxHeight
            val travel = constraints.maxHeight
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { if (submission?.isActive != true) close() } })
            AnimatedVisibility(visibleState = visible, enter = slideInVertically(tween(240, easing = LinearOutSlowInEasing)) {
                (travel + it) / 2
            } + fadeIn(tween(160)), exit = fadeOut(tween(110)) + slideOutVertically(tween(130)) { it / 8 }) {
                Surface(
                    modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 440.dp).fillMaxWidth()
                        .heightIn(max = availableHeight * .84f).testTag("shoppingPicker"),
                    shape = RoundedCornerShape(5.dp, 12.dp, 8.dp, 5.dp),
                    border = BorderStroke(1.dp, Color(0xffbfa77d)), shadowElevation = 6.dp
                ) {
                    val pageMotion = Modifier.graphicsLayer {
                        val value = step.value
                        translationX = (1f - value) * direction * 16.dp.toPx()
                        alpha = .65f + .35f * value
                    }
                    val options = remember(recipes) {
                        buildList {
                            recipes.forEach { if (it.recipe.favorite) add(it.recipe.id to it.recipe.name) }
                            recipes.forEach { if (!it.recipe.favorite) add(it.recipe.id to it.recipe.name) }
                        }
                    }
                    Box(Modifier.journalPaper().animateContentSize(
                        animationSpec = tween(180, easing = LinearOutSlowInEasing),
                        alignment = Alignment.Center
                    )) {
                        if (pickingFood) {
                            val ingredients = remember(recipes, recipeIds) {
                                ShoppingIngredients(recipes.filter { it.recipe.id in recipeIds }.flatMap { it.ingredients })
                            }
                            PickerPage("选择要买的食材", ingredients.options, ingredients.defaults, "上一步", back, pageMotion) { names ->
                                if (visible.targetState && submission?.isActive != true) {
                                    submission = vm.addIngredients(ingredients.selected(names), close)
                                }
                            }
                        } else {
                            PickerPage("选择菜谱", options, recipeIds, "取消", close, pageMotion) { ids ->
                                if (visible.targetState) {
                                    recipeIds = ids
                                    direction = 1
                                    pickingFood = true
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun PickerPage(title: String, options: List<Pair<String, String>>, initial: Set<String>,
                                   backLabel: String, back: () -> Unit, modifier: Modifier, confirm: (Set<String>) -> Unit) {
    var chosen by rememberSaveable(stateSaver = selectionSaver) { mutableStateOf(initial) }
    Column(modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif, color = journalInk)
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = Color(0xffc7b99c))
        if (options.isEmpty()) Text("暂无可选项目", Modifier.padding(vertical = 18.dp))
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(options, key = { it.first }) { (id, name) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(id in chosen, role = Role.Checkbox) { checked ->
                    chosen = if (checked) chosen + id else chosen - id
                }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(id in chosen, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = journalLeaf))
                    Text(name, Modifier.padding(horizontal = 12.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = back) { Text(backLabel) }
            Button(enabled = chosen.isNotEmpty(), onClick = { confirm(chosen) }, shape = RoundedCornerShape(5.dp)) { Text("确定") }
        }
    }
}
