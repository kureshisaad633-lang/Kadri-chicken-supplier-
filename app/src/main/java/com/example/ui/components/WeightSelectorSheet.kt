package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.model.CutStyles
import com.example.data.model.Formatters
import com.example.data.model.ImagePresets
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductWeightSelectorSheet(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onConfirm: (weightGrams: Int, cutStyle: String, instructions: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val quickWeights = listOf(250, 500, 750, 1000, 1500, 2000, 3000, 5000)
        .filter { it >= product.minWeightGrams || it == 500 || it == 1000 }
    var useKgUnit by remember { mutableStateOf(false) }
    var weightGrams by remember { mutableIntStateOf(product.minWeightGrams.coerceAtLeast(500)) }
    var customWeightText by remember { mutableStateOf(weightGrams.toString()) }
    var selectedCut by remember { mutableStateOf(product.defaultCut) }
    var instructions by remember { mutableStateOf("") }

    val linePrice = Formatters.calculateItemPrice(product.ratePerKg, weightGrams)

    fun syncWeight(newGrams: Int) {
        val clamped = newGrams.coerceIn(100, 50000)
        weightGrams = clamped
        customWeightText = if (useKgUnit) {
            String.format("%.2f", clamped / 1000.0).trimEnd('0').trimEnd('.')
        } else {
            clamped.toString()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Product Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = ImagePresets.drawableFor(product.imageKey)),
                    contentDescription = product.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Today's Rate: ₹${product.ratePerKg} / kg",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = product.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }

            // Quick weight chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Weight",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickWeights.forEach { grams ->
                        val selected = weightGrams == grams
                        FilterChip(
                            selected = selected,
                            onClick = { syncWeight(grams) },
                            label = {
                                Text(
                                    text = Formatters.formatWeight(grams),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Custom exact weight entry (Grams / Kg)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Scale,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Custom Exact Weight",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = !useKgUnit,
                                onClick = {
                                    useKgUnit = false
                                    customWeightText = weightGrams.toString()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("g", style = MaterialTheme.typography.labelMedium)
                            }
                            SegmentedButton(
                                selected = useKgUnit,
                                onClick = {
                                    useKgUnit = true
                                    customWeightText = String.format("%.2f", weightGrams / 1000.0)
                                        .trimEnd('0').trimEnd('.')
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("kg", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { syncWeight(weightGrams - if (useKgUnit) 250 else 50) },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                                .testTag("weight_minus_button")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease weight")
                        }
                        OutlinedTextField(
                            value = customWeightText,
                            onValueChange = { raw ->
                                customWeightText = raw
                                val parsed = raw.toDoubleOrNull()
                                if (parsed != null && parsed > 0) {
                                    val grams = if (useKgUnit) (parsed * 1000.0).roundToInt() else parsed.roundToInt()
                                    if (grams in 100..50000) {
                                        weightGrams = grams
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_weight_input"),
                            singleLine = true,
                            label = { Text(if (useKgUnit) "Weight (kg)" else "Weight (grams)") },
                            suffix = { Text(if (useKgUnit) "kg" else "g") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (useKgUnit) KeyboardType.Decimal else KeyboardType.Number
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        IconButton(
                            onClick = { syncWeight(weightGrams + if (useKgUnit) 250 else 50) },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                                .testTag("weight_plus_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase weight")
                        }
                    }
                    Text(
                        text = "Minimum ${product.minWeightGrams}g • Bulk orders up to 50 kg supported",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Cut Style Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Cut Preference",
                    style = MaterialTheme.typography.titleMedium
                )
                val cutList = remember(product.defaultCut) {
                    (listOf(product.defaultCut) + CutStyles.defaultOptions).distinct()
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cutList.forEach { cut ->
                        val selected = selectedCut == cut
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCut = cut },
                            label = { Text(cut, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("Cutting / Cleaning Notes (Optional)") },
                placeholder = { Text("e.g., Remove extra fat, pack separately in 2 bags") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                maxLines = 2
            )

            // CTA Button
            Button(
                onClick = {
                    onConfirm(weightGrams.coerceAtLeast(100), selectedCut, instructions)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_add_to_cart_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Add ${Formatters.formatWeight(weightGrams)} • ${Formatters.formatRupees(linePrice)}",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomOrderRequestSheet(
    defaultRatePerKg: Int,
    onDismiss: () -> Unit,
    onConfirm: (name: String, weightGrams: Int, estRatePerKg: Int, cutStyle: String, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var itemName by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("1000") }
    var cutStyle by remember { mutableStateOf("Custom Cut") }
    var estRateText by remember { mutableStateOf(defaultRatePerKg.toString()) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedWeight = weightText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val parsedRate = estRateText.toIntOrNull()?.coerceAtLeast(0) ?: defaultRatePerKg
    val estimatedTotal = Formatters.calculateItemPrice(parsedRate, parsedWeight)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Custom Chicken Order",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Specify any custom cut, exact grams, or bulk party requirement. Shop confirms exact rate on call.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = itemName,
                onValueChange = {
                    itemName = it
                    errorMsg = null
                },
                label = { Text("Custom Product / Cut Name *") },
                placeholder = { Text("e.g., Boneless Thigh Strips, Party Tandoori 4-piece") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_order_name_input"),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = {
                        weightText = it.filter { ch -> ch.isDigit() }
                        errorMsg = null
                    },
                    label = { Text("Weight (grams) *") },
                    suffix = { Text("g") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = estRateText,
                    onValueChange = { estRateText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Est. Rate / kg") },
                    prefix = { Text("₹") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Custom Cut", "Marination Ready", "Bulk Party Pack", "Bone-In Large", "Extra Lean").forEach { style ->
                    FilterChip(
                        selected = cutStyle == style,
                        onClick = { cutStyle = style },
                        label = { Text(style, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Special Instructions") },
                placeholder = { Text("e.g., Skin on, cut into 8 pieces per bird, pack in 500g bags") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp)
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    when {
                        itemName.trim().length < 3 -> errorMsg = "Enter a product or cut name."
                        parsedWeight < 100 -> errorMsg = "Minimum custom weight is 100g."
                        else -> onConfirm(itemName, parsedWeight, parsedRate.coerceAtLeast(1), cutStyle, notes)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("custom_order_add_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Add Custom Order • Est. ${Formatters.formatRupees(estimatedTotal)}",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
