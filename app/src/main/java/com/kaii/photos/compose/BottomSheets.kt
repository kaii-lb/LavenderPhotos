package com.kaii.photos.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.kaii.photos.R
import com.kaii.photos.compose.dialogs.getDefaultShapeSpacerForPosition
import com.kaii.photos.helpers.AnimationConstants
import com.kaii.photos.helpers.RowPosition
import com.kaii.photos.helpers.editing.CroppingAspectRatio
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CroppingRatioBottomSheet(
    show: MutableState<Boolean>,
    ratio: CroppingAspectRatio,
    sourceSize: IntSize,
    onSetCroppingRatio: (ratio: CroppingAspectRatio) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    LaunchedEffect(show.value) {
        if (show.value) sheetState.expand()
        else sheetState.hide()
    }

    if (show.value) {
        var showCustomDialog by remember { mutableStateOf(false) }

        fun select(selection: CroppingAspectRatio) {
            onSetCroppingRatio(selection)
            coroutineScope.launch {
                delay(AnimationConstants.DURATION.milliseconds)
                sheetState.hide()
                show.value = false
            }
        }

        if (showCustomDialog) {
            CustomRatioDialog(
                ratio = ratio,
                sourceSize = sourceSize,
                onDismiss = { showCustomDialog = false },
                onApply = {
                    showCustomDialog = false
                    select(it)
                }
            )
        }

        ModalBottomSheet(
            onDismissRequest = {
                show.value = false
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = { WindowInsets.navigationBars },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.Start
            ) {
                CroppingAspectRatio.entries.forEachIndexed { index, entry ->
                    ClickableRow(
                        title = stringResource(id = entry.title),
                        position = if (index == 0) RowPosition.Top else RowPosition.Middle,
                        selected = ratio.preset == entry.preset
                    ) {
                        entry.resolve(sourceSize)?.let { select(it) }
                    }
                }

                ClickableRow(
                    title = stringResource(id = R.string.bottom_sheets_custom),
                    position = RowPosition.Bottom,
                    selected = ratio.preset == CroppingAspectRatio.Preset.Custom
                ) {
                    showCustomDialog = true
                }
            }
        }
    }
}

@Composable
private fun CustomRatioDialog(
    ratio: CroppingAspectRatio,
    sourceSize: IntSize,
    onDismiss: () -> Unit,
    onApply: (CroppingAspectRatio) -> Unit
) {
    var width by remember { mutableStateOf(ratio.width?.toString().orEmpty()) }
    var height by remember { mutableStateOf(ratio.height?.toString().orEmpty()) }
    val custom = CroppingAspectRatio.custom(width, height, sourceSize)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.bottom_sheets_custom_ratio)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = width,
                    onValueChange = { width = it },
                    label = { Text(stringResource(id = R.string.bottom_sheets_ratio_width)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it },
                    label = { Text(stringResource(id = R.string.bottom_sheets_ratio_height)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = custom != null,
                onClick = { custom?.let(onApply) }
            ) {
                Text(stringResource(id = R.string.apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.media_cancel))
            }
        }
    )
}

@Composable
fun ClickableRow(
    title: String,
    position: RowPosition,
    selected: Boolean,
    action: () -> Unit
) {
    val (shape, spacerHeight) = getDefaultShapeSpacerForPosition(position, 32.dp)

    Box(
        modifier = Modifier
            .height(64.dp)
            .fillMaxWidth(1f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable {
                action()
            }
            .padding(16.dp, 8.dp)
    ) {
        Text(
            text = title,
            fontSize = TextUnit(18f, TextUnitType.Sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .wrapContentSize()
                .align(Alignment.CenterStart)
        )

        if (selected) {
            Icon(
                painter = painterResource(id = R.drawable.checkmark_thin),
                contentDescription = stringResource(id = R.string.bottom_sheets_ratio_selected),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.CenterEnd)
            )
        }
    }

    Spacer(
        modifier = Modifier
            .height(spacerHeight)
            .background(MaterialTheme.colorScheme.background)
    )
}
