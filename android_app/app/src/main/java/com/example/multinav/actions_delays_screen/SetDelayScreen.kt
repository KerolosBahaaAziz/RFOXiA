package com.example.multinav.actions_delays_screen

import ActionsAndDelaysViewModel
import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import formatDelay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@SuppressLint("UnrememberedMutableState")
@Composable
fun SetDelayScreen(
    modifier: Modifier = Modifier,
    viewModel: ActionsAndDelaysViewModel = viewModel(),
    navController: NavController = rememberNavController()
) {
    // Observe ViewModel state properties
    val hours by viewModel.selectedHours
    val minutes by viewModel.selectedMinutes
    val seconds by viewModel.selectedSeconds
    val milliseconds by viewModel.selectedMilliseconds

    // Calculate total milliseconds
    val totalMilliseconds by derivedStateOf {
        (hours * 3600000L) +
                (minutes * 60000L) +
                (seconds * 1000L) +
                milliseconds
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header with Cancel and Add buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 18.sp,
                    color = Color(0xFF9C27B0),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        viewModel.resetDelayPickerValues()
                        navController.popBackStack()
                    }
                )
                Text(
                    text = "Set Delay",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212121)
                )
                Text(
                    text = "Add",
                    fontSize = 18.sp,
                    color = Color(0xFF9C27B0),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        viewModel.addDelayToHistory(totalMilliseconds)
                        viewModel.resetDelayPickerValues()
                        navController.popBackStack()
                    }
                )
            }

            // Display selected delay
            Text(
                text = formatDelay(totalMilliseconds),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF9C27B0),
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Wheel Picker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Selection indicator lines
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.Center)
                        .background(
                            color = Color(0xFF9C27B0).copy(alpha = 0.1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    WheelPicker(
                        label = "h",
                        values = (0..23).toList(),
                        selectedValue = hours,
                        onValueChange = { viewModel.selectedHours.value = it }
                    )
                    WheelPicker(
                        label = "m",
                        values = (0..59).toList(),
                        selectedValue = minutes,
                        onValueChange = { viewModel.selectedMinutes.value = it }
                    )
                    WheelPicker(
                        label = "s",
                        values = (0..59).toList(),
                        selectedValue = seconds,
                        onValueChange = { viewModel.selectedSeconds.value = it }
                    )
                    WheelPicker(
                        label = "ms",
                        values = (0..999 step 50).toList(), // 50ms increments for easier selection
                        selectedValue = (milliseconds / 50) * 50, // Round to nearest 50
                        onValueChange = { viewModel.selectedMilliseconds.value = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Helper text
            Text(
                text = "Scroll to select time values",
                fontSize = 14.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WheelPicker(
    label: String,
    values: List<Int>,
    selectedValue: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Calculate selected index
    val selectedIndex = values.indexOf(selectedValue).coerceAtLeast(0)

    // Scroll to selected value on first composition
    LaunchedEffect(selectedValue) {
        if (!listState.isScrollInProgress) {
            listState.scrollToItem(selectedIndex.coerceAtLeast(0))
        }
    }

    // Update selected value based on scroll position
    LaunchedEffect(listState.isScrollInProgress) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index ->
                if (!listState.isScrollInProgress && index in values.indices) {
                    onValueChange(values[index])
                }
            }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(70.dp)
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .height(200.dp)
                .fadingEdge(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.3f to Color.White,
                        0.7f to Color.White,
                        1f to Color.Transparent
                    )
                )
        ) {
            // Add padding items at top
            items(2) {
                Spacer(modifier = Modifier.height(40.dp))
            }

            items(values.size) { index ->
                val value = values[index]
                val isSelected = listState.firstVisibleItemIndex == index

                // Calculate distance from center for scaling/alpha effects
                val layoutInfo = listState.layoutInfo
                val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == index }
                val itemCenter = itemInfo?.let { (it.offset + it.size / 2).toFloat() } ?: 0f
                val viewportCenter = layoutInfo.viewportSize.height / 2f
                val distanceFromCenter = (itemCenter - viewportCenter).absoluteValue
                val maxDistance = layoutInfo.viewportSize.height / 2f

                val scale = if (maxDistance > 0) {
                    1f - (distanceFromCenter / maxDistance) * 0.5f
                } else 1f

                val alpha = if (maxDistance > 0) {
                    1f - (distanceFromCenter / maxDistance) * 0.7f
                } else 1f

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(40.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale.coerceIn(0.5f, 1f)
                            scaleY = scale.coerceIn(0.5f, 1f)
                        }
                        .alpha(alpha.coerceIn(0.3f, 1f))
                        .clickable {
                            coroutineScope.launch {
                                listState.animateScrollToItem(index)
                                onValueChange(value)
                            }
                        }
                ) {
                    Text(
                        text = "${value.toString().padStart(if (label == "ms") 3 else 2, '0')} $label",
                        fontSize = if (isSelected) 22.sp else 18.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) Color(0xFF9C27B0) else Color(0xFF757575),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Add padding items at bottom
            items(2) {
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

// Extension function for fading edges
fun Modifier.fadingEdge(brush: Brush) = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(brush = brush, blendMode = BlendMode.DstIn)
    }