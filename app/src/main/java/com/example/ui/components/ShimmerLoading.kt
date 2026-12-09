package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerOffset",
    )

    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)

    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(progress - 350f, 0f),
        end = Offset(progress, 350f),
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 10,
) {
    val brush = rememberShimmerBrush()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(brush)
    )
}

@Composable
fun ThumbnailAndTitleSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            shape = MaterialTheme.shapes.large,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShimmerBox(modifier = Modifier.width(150.dp).height(18.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    cornerRadius = 14,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerBox(modifier = Modifier.width(72.dp).height(32.dp), cornerRadius = 50)
                    ShimmerBox(modifier = Modifier.width(64.dp).height(32.dp), cornerRadius = 50)
                    ShimmerBox(modifier = Modifier.width(76.dp).height(32.dp), cornerRadius = 50)
                }
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(48.dp), cornerRadius = 14)
            }
        }

        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            shape = MaterialTheme.shapes.large,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShimmerBox(modifier = Modifier.width(120.dp).height(18.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.92f).height(22.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f).height(22.dp))
                ShimmerBox(modifier = Modifier.width(140.dp).height(24.dp), cornerRadius = 50)
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(48.dp), cornerRadius = 14)
            }
        }
    }
}

@Composable
fun DescriptionSkeletonContent() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(16.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.95f).height(16.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.88f).height(16.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.76f).height(16.dp))
        Spacer(modifier = Modifier.height(4.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.90f).height(16.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.54f).height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsSkeletonContent() {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(84, 112, 68, 96, 124, 78, 92, 108, 74, 88).forEach { w ->
            ShimmerBox(
                modifier = Modifier.width(w.dp).height(34.dp),
                cornerRadius = 50,
            )
        }
    }
}
