package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ThermalInk
import com.example.ui.theme.ThermalInkMuted
import com.example.ui.theme.ThermalPaperBg
import com.example.ui.theme.ThermalPaperEdge

@Composable
fun ThermalReceiptPreviewCard(
    receiptText: String,
    paperWidthMm: Int,
    modifier: Modifier = Modifier,
    headerLabel: String = "Pratonton Kertas Termal",
    onCopyClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null
) {
    val charsPerLine = if (paperWidthMm >= 80) 48 else 32
    val fontSize = if (paperWidthMm >= 80) 11.sp else 13.sp

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${paperWidthMm}mm · $charsPerLine aksara",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onCopyClick != null) {
                    IconButton(
                        onClick = onCopyClick,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("copy_receipt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Salin teks resit",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onShareClick != null) {
                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("share_receipt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Kongsi teks resit",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 4.dp, shape = RoundedCornerShape(4.dp))
        ) {
            SerratedThermalEdge(isTop = true)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ThermalPaperBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(
                    text = receiptText.ifBlank { "(Resit masih kosong)" },
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Normal,
                    fontSize = fontSize,
                    lineHeight = (fontSize.value + 5f).sp,
                    color = if (receiptText.isBlank()) ThermalInkMuted else ThermalInk,
                    softWrap = false,
                    modifier = Modifier.testTag("thermal_receipt_preview_text")
                )
            }

            SerratedThermalEdge(isTop = false)
        }
    }
}

@Composable
private fun SerratedThermalEdge(isTop: Boolean) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(Color.Transparent)
    ) {
        val toothWidth = 14.dp.toPx()
        val steps = (size.width / toothWidth).toInt().coerceAtLeast(1)
        val actualStep = size.width / steps

        val path = Path().apply {
            if (isTop) {
                moveTo(0f, size.height)
                for (i in 0 until steps) {
                    val startX = i * actualStep
                    lineTo(startX + actualStep / 2f, 0f)
                    lineTo(startX + actualStep, size.height)
                }
                close()
            } else {
                moveTo(0f, 0f)
                for (i in 0 until steps) {
                    val startX = i * actualStep
                    lineTo(startX + actualStep / 2f, size.height)
                    lineTo(startX + actualStep, 0f)
                }
                close()
            }
        }
        drawPath(path = path, color = ThermalPaperBg)

        val linePath = Path().apply {
            if (isTop) {
                moveTo(0f, size.height)
                for (i in 0 until steps) {
                    val startX = i * actualStep
                    lineTo(startX + actualStep / 2f, 0f)
                    lineTo(startX + actualStep, size.height)
                }
            } else {
                moveTo(0f, 0f)
                for (i in 0 until steps) {
                    val startX = i * actualStep
                    lineTo(startX + actualStep / 2f, size.height)
                    lineTo(startX + actualStep, 0f)
                }
            }
        }
        drawPath(
            path = linePath,
            color = ThermalPaperEdge,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )
    }
}
