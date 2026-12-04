package com.safarparmar.app.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.safarparmar.app.R

private val PathTitleFont = FontFamily(Font(R.font.lora_medium, FontWeight.Medium))
private val PathBodyFont = FontFamily(
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
)

@Composable
internal fun PathChoiceScreen(
    isDarkTheme: Boolean,
    onPathChosen: (HomePath) -> Boolean,
) {
    val background = if (isDarkTheme) Color(0xFF271737) else Color(0xFFFAF4FD)
    val titleColor = if (isDarkTheme) Color(0xFFFFF3EB) else Color(0xFF281246)
    val bodyColor = if (isDarkTheme) Color(0xFFE2CDE8) else Color(0xFF665470)
    val brandColor = if (isDarkTheme) Color(0xFFE8CFFA) else Color(0xFF512395)
    val headerAlignment = if (isDarkTheme) Alignment.Start else Alignment.CenterHorizontally
    var openingHome by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        openingHome = false
        onPauseOrDispose { }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(background),
        contentAlignment = Alignment.TopCenter,
    ) {
        val screenHeight = maxHeight
        val sceneWidth = minOf(maxWidth, 480.dp)
        val sceneHeight = minOf(sceneWidth * (560f / 390f), maxOf(285.dp, screenHeight * .665f))
        Column(
            modifier = Modifier
                .width(sceneWidth)
                .verticalScroll(rememberScrollState())
                .heightIn(min = screenHeight),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .width(sceneWidth)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 20.dp),
                horizontalAlignment = headerAlignment,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.path_choice_lotus),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        colorFilter = if (isDarkTheme) ColorFilter.tint(brandColor) else null,
                    )
                    Text(
                        text = stringResource(R.string.path_choice_brand),
                        color = brandColor,
                        fontFamily = PathBodyFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 2.6.sp,
                    )
                }
                val titleSize = if (sceneWidth < 360.dp) 39.sp else if (isDarkTheme) 51.sp else 46.sp
                Text(
                    text = stringResource(R.string.path_choice_title),
                    modifier = Modifier.padding(top = 24.dp).semantics { heading() },
                    color = titleColor,
                    textAlign = if (isDarkTheme) TextAlign.Start else TextAlign.Center,
                    fontFamily = PathTitleFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = titleSize,
                    lineHeight = titleSize * 1.07f,
                    letterSpacing = (-1.8).sp,
                )
                Text(
                    text = stringResource(R.string.path_choice_hint),
                    modifier = Modifier.padding(top = 10.dp),
                    color = bodyColor,
                    fontFamily = PathBodyFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    textAlign = if (isDarkTheme) TextAlign.Start else TextAlign.Center,
                )
            }

            Box(
                modifier = Modifier.width(sceneWidth).height(sceneHeight),
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                Image(
                    painter = painterResource(
                        if (isDarkTheme) R.drawable.path_choice_evening_scene else R.drawable.path_choice_lilac_scene,
                    ),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.FillBounds,
                )
                PathSignGround(isDarkTheme, Modifier.matchParentSize())
                PathChoiceAtmosphere(isDarkTheme, modifier = Modifier.matchParentSize())
                val signWidth = sceneWidth * (142f / 390f)
                val fontScale = LocalDensity.current.fontScale
                val signHeight = maxOf(42.dp, sceneHeight * (52f / 560f), 34.dp * fontScale)
                val touchHeight = maxOf(48.dp, signHeight)

                for (path in HomePath.entries) {
                    val left = path == HomePath.PRODUCTIVE
                    // Anchors are the center of each board in the 390 × 560 landscape.
                    val centerX = if (left) 98.5f else 292.5f
                    val centerY = when {
                        left -> 225f
                        isDarkTheme -> 239f
                        else -> 236f
                    }
                    PathSign(
                        path = path,
                        artwork = when {
                            isDarkTheme && left -> R.drawable.path_choice_evening_left
                            isDarkTheme -> R.drawable.path_choice_evening_right
                            left -> R.drawable.path_choice_lilac_left
                            else -> R.drawable.path_choice_lilac_right
                        },
                        modifier = Modifier.absoluteOffset(
                            x = sceneWidth * (centerX / 390f) - signWidth / 2,
                            y = sceneHeight * (centerY / 560f) - touchHeight / 2,
                        ).width(signWidth).height(touchHeight),
                        boardHeight = signHeight,
                        enabled = !openingHome,
                        onClick = {
                            if (!openingHome) {
                                openingHome = true
                                if (!onPathChosen(path)) openingHome = false
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PathSignGround(isDarkTheme: Boolean, modifier: Modifier) {
    val earth = if (isDarkTheme) Color(0xFF95645E) else Color(0xFFBD9473)
    val shade = if (isDarkTheme) Color(0xFF573747) else Color(0xFF77536B)
    val grass = if (isDarkTheme) Color(0xFF82788A) else Color(0xFF939978)
    Canvas(modifier) {
        // The landscape and its two painted posts use this reference coordinate space.
        scale(size.width / 1170f, size.height / 1680f, pivot = Offset.Zero) {
            drawPostFoot(Offset(349f, 902f), earth, shade, grass)
            drawPostFoot(Offset(822f, if (isDarkTheme) 962f else 953f), earth, shade, grass)
        }
    }
}

private fun DrawScope.drawPostFoot(base: Offset, earth: Color, shade: Color, grass: Color) {
    val (x, y) = base
    drawOval(shade, topLeft = Offset(x - 26f, y - 9f), size = Size(52f, 19f), alpha = .65f)
    // The front lip of the soil overlaps the wood, giving the pole a buried edge.
    drawPath(
        path = Path().apply {
            moveTo(x - 30f, y + 6f)
            quadraticTo(x - 22f, y + 5f, x - 18f, y - 1f)
            quadraticTo(x - 8f, y - 8f, x + 1f, y - 3f)
            quadraticTo(x + 11f, y - 5f, x + 16f, y)
            quadraticTo(x + 22f, y + 5f, x + 31f, y + 6f)
            quadraticTo(x + 10f, y + 16f, x - 30f, y + 6f)
            close()
        },
        color = earth,
    )
    drawPath(
        path = Path().apply {
            moveTo(x - 25f, y + 5f)
            quadraticTo(x - 34f, y - 1f, x - 34f, y - 10f)
            quadraticTo(x - 24f, y - 7f, x - 22f, y + 3f)
            quadraticTo(x - 23f, y - 6f, x - 18f, y - 11f)
            quadraticTo(x - 15f, y - 4f, x - 20f, y + 6f)
            close()
        },
        color = grass,
    )
}

@Composable
private fun PathSign(
    path: HomePath,
    @DrawableRes artwork: Int,
    modifier: Modifier,
    boardHeight: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val left = path == HomePath.PRODUCTIVE
    val label = stringResource(path.label)

    Box(
        modifier = modifier
            .then(
                if (focused) Modifier.border(2.dp, Color(0xFFFFF4DE), RoundedCornerShape(12.dp))
                else Modifier
            )
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (enabled) {
                    onClick(action = {
                        onClick()
                        true
                    })
                } else {
                    disabled()
                }
            }
            .clickable(
                interactionSource = interactions,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(boardHeight)
                .graphicsLayer {
                val direction = if (left) -1f else 1f
                transformOrigin = TransformOrigin(if (left) .58f else .42f, .66f)
                rotationZ = direction * 2.25f
                alpha = if (pressed && enabled) .85f else 1f
            },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(artwork),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds,
            )
            Text(
                text = label,
                modifier = Modifier.absolutePadding(
                    left = if (left) 22.dp else 8.dp,
                    right = if (left) 8.dp else 22.dp,
                ),
                color = Color(0xFFFFF4DE),
                fontFamily = PathBodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
